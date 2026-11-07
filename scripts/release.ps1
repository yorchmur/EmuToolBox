<#
.SYNOPSIS
    Builds the signed release APK and publishes it as a GitHub release.

.DESCRIPTION
    Releases the version currently in app/build.gradle.kts (versionName) as tag v<versionName>, on the
    commit at HEAD. Bump and commit the version first; this script never commits or pushes.

    Before building it checks that:
      - there are no uncommitted changes to tracked files,
      - HEAD is on main and already pushed to origin,
      - the tag v<versionName> does not exist yet, locally or on GitHub,
      - the GitHub CLI is signed in,
      - release signing is configured (release.* keys in local.properties, or RELEASE_* variables).

    It then runs :app:assembleRelease, verifies the APK signature, and creates the release with
    EmuToolBox-<versionName>.apk attached and its SHA-256 appended to the notes.

.PARAMETER NotesFile
    Markdown file with the release notes. Without it, GitHub generates notes from the commits.

.PARAMETER Prerelease
    Mark the GitHub release as a pre-release.

.PARAMETER Draft
    Create the release as a draft instead of publishing it.

.PARAMETER DryRun
    Run the checks and the build, then stop before creating the release.

.EXAMPLE
    ./scripts/release.ps1 -NotesFile notes.md
.EXAMPLE
    ./scripts/release.ps1 -DryRun
#>
[CmdletBinding()]
param(
    [string]$NotesFile,
    [switch]$Prerelease,
    [switch]$Draft,
    [switch]$DryRun
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

function Fail([string]$message) {
    Write-Host "release: $message" -ForegroundColor Red
    exit 1
}

function Step([string]$message) {
    Write-Host "==> $message" -ForegroundColor Cyan
}

# Runs a native command and fails with its output when it exits non-zero.
function Invoke-Checked([string]$what, [scriptblock]$command) {
    $output = & $command 2>&1
    if ($LASTEXITCODE -ne 0) {
        $output | ForEach-Object { Write-Host $_ }
        Fail "$what failed (exit $LASTEXITCODE)"
    }
    return $output
}

# --- Tools ------------------------------------------------------------------------------------------

if (-not $env:JAVA_HOME) {
    $studioJbr = 'C:\Program Files\Android\Android Studio\jbr'
    if (Test-Path $studioJbr) { $env:JAVA_HOME = $studioJbr } else { Fail 'JAVA_HOME is not set and Android Studio''s JBR was not found' }
}
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"

$gh = (Get-Command gh -ErrorAction SilentlyContinue).Source
if (-not $gh) {
    $gh = 'C:\Program Files\GitHub CLI\gh.exe'
    if (-not (Test-Path $gh)) { Fail 'GitHub CLI not found; install it with: winget install GitHub.cli' }
}

# --- Version ----------------------------------------------------------------------------------------

$gradleFile = Join-Path $root 'app/build.gradle.kts'
$match = Select-String -Path $gradleFile -Pattern 'versionName\s*=\s*"([^"]+)"' | Select-Object -First 1
if (-not $match) { Fail "versionName not found in $gradleFile" }
$version = $match.Matches[0].Groups[1].Value
$tag = "v$version"
Step "Releasing $tag"

# --- Checks -----------------------------------------------------------------------------------------

Step 'Checking the repository'
$dirty = Invoke-Checked 'git status' { git status --porcelain --untracked-files=no }
if ($dirty) { Fail "uncommitted changes to tracked files:`n$($dirty -join "`n")" }

$branch = (Invoke-Checked 'git branch' { git rev-parse --abbrev-ref HEAD }).Trim()
if ($branch -ne 'main') { Fail "HEAD is on '$branch', not main" }

$sha = (Invoke-Checked 'git rev-parse' { git rev-parse HEAD }).Trim()
Invoke-Checked 'git fetch' { git fetch --quiet --tags origin } | Out-Null
$remoteSha = (Invoke-Checked 'git rev-parse origin/main' { git rev-parse origin/main }).Trim()
if ($sha -ne $remoteSha) { Fail "HEAD ($($sha.Substring(0, 7))) is not what origin/main points at ($($remoteSha.Substring(0, 7))); push first" }

if (git tag --list $tag) { Fail "tag $tag already exists; bump versionName in app/build.gradle.kts and commit" }

& $gh auth status *> $null
if ($LASTEXITCODE -ne 0) { Fail "the GitHub CLI is not signed in; run: gh auth login" }
& $gh release view $tag *> $null
if ($LASTEXITCODE -eq 0) { Fail "a GitHub release named $tag already exists" }

$localProps = Join-Path $root 'local.properties'
$hasLocalSigning = (Test-Path $localProps) -and (Select-String -Path $localProps -Pattern '^release\.storeFile=' -Quiet)
if (-not $hasLocalSigning -and -not $env:RELEASE_STORE_FILE) {
    Fail 'release signing is not configured (release.* keys in local.properties or RELEASE_* variables)'
}

if ($NotesFile -and -not (Test-Path $NotesFile)) { Fail "notes file not found: $NotesFile" }

# --- Build ------------------------------------------------------------------------------------------

Step 'Building the release APK'
& (Join-Path $root 'gradlew.bat') ':app:assembleRelease' --console=plain
if ($LASTEXITCODE -ne 0) { Fail "Gradle build failed (exit $LASTEXITCODE)" }

$built = Join-Path $root 'app/build/outputs/apk/release/app-release.apk'
if (-not (Test-Path $built)) { Fail "no signed APK at $built; is release signing set up?" }

Step 'Verifying the signature'
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$buildTools = Get-ChildItem (Join-Path $sdk 'build-tools') -Directory |
    Sort-Object { [version]($_.Name -replace '[^0-9.].*$', '') } | Select-Object -Last 1
if (-not $buildTools) { Fail "no Android build-tools found under $sdk" }
Invoke-Checked 'apksigner verify' { & (Join-Path $buildTools.FullName 'apksigner.bat') verify $built } | Out-Null
Write-Host "    signed ($($buildTools.Name) apksigner)"

$apk = Join-Path (Split-Path $built) "EmuToolBox-$version.apk"
Copy-Item $built $apk -Force
$hash = (Get-FileHash $apk -Algorithm SHA256).Hash.ToLowerInvariant()
$sizeMb = [math]::Round((Get-Item $apk).Length / 1MB, 1)
Write-Host "    $apk ($sizeMb MB)"
Write-Host "    SHA-256 $hash"

if ($DryRun) {
    Step "Dry run: stopping before creating release $tag"
    exit 0
}

# --- Publish ----------------------------------------------------------------------------------------

Step "Creating GitHub release $tag"
$notes = if ($NotesFile) { Get-Content $NotesFile -Raw } else { '' }
$notes = ($notes.TrimEnd() + "`n`nSHA-256 of ``EmuToolBox-$version.apk``: ``$hash```n").TrimStart()
$notesTemp = New-TemporaryFile
try {
    Set-Content -Path $notesTemp -Value $notes -Encoding utf8NoBOM
    $ghArgs = @('release', 'create', $tag, $apk, '--target', $sha, '--title', "EmuToolBox $version", '--notes-file', $notesTemp)
    if (-not $NotesFile) { $ghArgs += '--generate-notes' }
    if ($Prerelease) { $ghArgs += '--prerelease' }
    if ($Draft) { $ghArgs += '--draft' }
    $url = Invoke-Checked 'gh release create' { & $gh @ghArgs }
} finally {
    Remove-Item $notesTemp -ErrorAction SilentlyContinue
}

Invoke-Checked 'git fetch' { git fetch --quiet --tags origin } | Out-Null
Step "Published: $($url | Select-Object -Last 1)"

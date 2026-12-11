---
name: release
description: >-
  Build the signed release APK and publish it as a GitHub release using
  scripts/release.ps1. Use when the user invokes "release" or "/release", or
  asks to cut, dry-run, draft, or publish a GitHub APK release.
---

# Release

Build the signed release APK and publish it on GitHub as release `v<versionName>`, using
`scripts/release.ps1`. The script handles the checks, the build, the signature verification, and
the upload; this skill gets the repository ready and writes the release notes.

**Input**: Optional flags: `draft`, `prerelease`, `dry-run`. Anything else passed by the user is
treated as extra points to include in the release notes.

## Steps

1. **Check the starting state**
   - Run `git status --short --untracked-files=no`. If tracked files have uncommitted changes, show them and ask whether to commit them as part of this release or stop. Never commit unrelated work without the user's explicit confirmation.
   - Read `versionName` and `versionCode` from `app/build.gradle.kts`.
   - Find the last release tag: `git describe --tags --abbrev=0` (none means this is the first release).
   - If the last tag already equals `v<versionName>`, the version has not moved since that release. Bump `versionCode` by 1 and the third number of `versionName` by 1, as `CLAUDE.md` / `GEMINI.md` requires for every commit, and commit that bump as `Release <new versionName>`.
   - If any commit was made (or `main` is ahead of `origin/main`), push `main` to `origin` (the user asked for a release, which includes publishing the commits it is built from). Note that `git push` requires network access (`BypassSandbox: true` if blocked in the sandbox).

2. **Write the release notes**
   - List the commits since the last tag: `git log --oneline <last-tag>..HEAD` (or all commits if there is no tag).
   - Write short, user-facing notes in Markdown: a "What's new in `<version>`" list of the visible changes, grouped and in plain words, omitting version-bump or archive-only commits. Add an "Install" line: download `EmuToolBox-<version>.apk` and open it on an Android 10+ device. Include any extra points the user passed.
   - Save the notes to a file in the conversation's artifact `scratch/` directory (not inside the repository). The release script appends the APK's SHA-256 itself.

3. **Run the script**
   - From the repository root, in PowerShell:
     ```powershell
     ./scripts/release.ps1 -NotesFile "<notes file>"
     ```
     Add `-Draft`, `-Prerelease`, or `-DryRun` for the matching flags.
   - `scripts/release.ps1` runs `git fetch`, checks `gh auth status` / `gh release view`, builds `:app:assembleRelease`, verifies the signature, and publishes via `gh release create`, so it needs network access (retry with `BypassSandbox: true` if blocked in the sandbox) and can run for several minutes (allow a 10-minute timeout via `NotificationTimeoutSeconds`).
   - If it fails, show the `release:` line it printed and fix the cause when it is in reach (for example, push when it says `HEAD` is not on `origin/main`). Ask before anything that changes signing, deletes a tag, or replaces an existing release. If it says the GitHub CLI is not signed in, ask the user to run `gh auth login` in their terminal.

4. **Report**
   - Give the release URL (or dry-run status), the APK name and size, and the SHA-256 the script printed.
   - Remind the user once that the release keystore (the `release.storeFile` path in `local.properties`) and `local.properties` itself must stay backed up: every update must be signed with the same key.

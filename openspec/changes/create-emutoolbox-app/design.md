# Design

## Context

The repository holds only tooling (OpenSpec, Claude Code config); there is no Android project, no code and no existing spec. Everything below is new. Requirements live in `specs/app-shell`, `specs/source-management`, `specs/update-checking` and `specs/release-details`; motivation is in `proposal.md`.

External constraints that shape the approach:
- GitHub REST API, unauthenticated: 60 requests/hour per IP, requires a `User-Agent` header, signals rate limiting with `403` + `X-RateLimit-Remaining: 0` or `429`, and reports the reset time in `X-RateLimit-Reset`.
- `GET /repos/{owner}/{repo}/releases/latest` returns the newest non-draft, non-prerelease release, or `404` both when the repo is missing and when it has no releases.
- Android 17 is API 37. Writing to the public Downloads folder without a storage permission needs API 29+ (scoped storage) when done through `DownloadManager`.

## Goals / Non-Goals

**Goals:**
- A conventional single-module MAD app that later changes can extend without restructuring (more forges, background checks, editing).
- Pure, unit-testable logic for the parts most likely to be wrong: URL parsing/normalisation, update detection, APK selection, file-name sanitising, error classification.
- One refresh costs at most one API call per source in the common case, to stay within the anonymous rate limit.

**Non-Goals:**
- Multi-module architecture, baseline profiles, release signing/publishing setup.
- Localisation beyond English strings in `strings.xml` (strings are externalised so it can be added later).
- Any background work (WorkManager), notifications of our own, or installing packages.

## Decisions

### Project setup
- Single `:app` module, Gradle Kotlin DSL, version catalog (`gradle/libs.versions.toml`), Gradle wrapper committed. Latest stable AGP/Kotlin/Compose BOM at implementation time; Compose compiler via the Kotlin Compose plugin; KSP for Room and Hilt.
- `compileSdk = 37`, `targetSdk = 37`, `minSdk = 29`, `versionCode = 1`, `versionName = "0.0.1"`. *Alternative:* minSdk 26 for reach — rejected because API 26–28 would need `WRITE_EXTERNAL_STORAGE` and a permission flow just to save to Downloads.
- Application ID `com.emutoolbox` (see Open Questions).
- Hilt for DI, with dispatchers injected so ViewModels and repositories are testable with `runTest`.

### Architecture
UI (Compose screens) → ViewModel (`StateFlow<UiState>`, events as functions) → repositories → data sources (Room DAOs, GitHub API client, Android `DownloadManager` wrapper). Packages by feature: `shell`, `sources`, `updates`, `details`, plus `data` (db, network) and `domain` (pure logic).

### Navigation
Navigation Compose with type-safe `@Serializable` routes: `Apps` (start), `Settings`, `AddSource`, `Details(sourceId: Long)`. A `ModalNavigationDrawer` wraps the two top-level routes and is gesture-enabled only on them; `AddSource` and `Details` show a back arrow instead. Selecting a drawer item navigates with `launchSingleTop` and `popUpTo(Apps)` so back from Settings returns to Apps rather than stacking.

### Data model (Room)
- `source`: `id` PK, `name`, `owner`, `repo`, `url` (normalised), `repoKey` (`lowercase(owner/repo)`, **unique index** → duplicate check enforced by the DB as well as the form), `createdAt` (list order).
- `panel`: `sourceId` PK + FK → `source` **ON DELETE CASCADE**; `latestTag?`, `releaseUrl?`, `previousTag?`, `checkedAt?`, `errorKind?`, `errorDetail?`, `rateLimitResetAt?`, `pendingDownloadId?`, `pendingTag?`.
- `release_asset`: `sourceId` FK cascade, `name`, `downloadUrl`; replaced wholesale on each successful check; only `.apk` assets stored.

A panel row exists only once a refresh has run for that source. This gives the literal prompt behaviour — new sources get a panel on Refresh — while the cascade removes a deleted source's panel and release state immediately. Refresh additionally deletes any panel without a source (defensive; the cascade should leave none). *Alternative:* derive panels directly from `source` — rejected because new sources would appear before any check, contradicting the "Refresh adds new panels" requirement.

The Apps screen observes a joined `Flow<List<PanelWithSource>>`; update state and the counter are computed from it (`isUpdate = latestTag != null && latestTag != previousTag`), never stored, so they cannot drift.

### Source URL parsing
A pure `parseGitHubSource(input): Result<GitHubRepo>`: trim; parse as URI; scheme must be `https`, host `github.com` (case-insensitive, no port, no user-info, no query/fragment); path exactly `/<owner>/<repo>` with optional trailing `/` and optional `.git` suffix on repo; each segment matches `[A-Za-z0-9._-]+` and is not `.`/`..`. Output is `https://github.com/<owner>/<repo>` with the user's casing preserved. Validation runs on Accept (inline error on the Source field), not on every keystroke, so users are not shown errors while typing. The Accept-enabled rule only checks non-blank trimmed fields.

### GitHub client
Retrofit + OkHttp + kotlinx.serialization converter (*alternative:* Ktor — equivalent; Retrofit chosen for familiarity and MockWebServer-friendly tests). Base URL fixed to `https://api.github.com/`; owner/repo passed as `@Path` parameters, which are URL-encoded, after validation. Headers: `Accept: application/vnd.github+json`, `X-GitHub-Api-Version`, `User-Agent: EmuToolBox/0.0.1`. Timeouts ~15 s.

Error classification (pure function over status/headers/exception):
- `IOException` → `NO_NETWORK`
- `403` with `X-RateLimit-Remaining: 0`, or `429` → `RATE_LIMITED` (+ reset time)
- `404` on `releases/latest` → one follow-up `GET /repos/{owner}/{repo}`: `200` → `NO_RELEASES`, `404` → `NOT_FOUND`
- anything else → `UNKNOWN` with the status code

On failure the panel keeps `latestTag`/`releaseUrl`/assets and only error fields change; on success error fields are cleared.

### Refresh
`RefreshUseCase`: guarded by a `Mutex` (`tryLock` → second taps are no-ops); delete orphan panels; for every source run the check concurrently with `limitedParallelism(4)`, writing each result to Room as it arrives (panels update one by one, slow sources do not block others). If a `RATE_LIMITED` result comes back, remaining unchecked sources are marked rate-limited without calling the API, to avoid burning requests that will fail.

### Download
`DownloadManager.Request` with `setDestinationInExternalPublicDir(DIRECTORY_DOWNLOADS, fileName)`, `VISIBILITY_VISIBLE_NOTIFY_COMPLETED`, MIME `application/vnd.android.package-archive`. Before enqueueing: asset URL must be `https`; file name = asset name with everything outside `[A-Za-z0-9._-]` replaced, leading dots stripped, `.apk` enforced; if the name exists in Downloads, append ` (n)`.

APK selection (pure): first preference is an asset name containing `Build.SUPPORTED_ABIS[0]` (also matching common aliases: `arm64`/`aarch64` for arm64-v8a, `armv7`/`armeabi` for armeabi-v7a, `x86_64`, `x86`); then a name containing `universal`; then the first APK.

Completion tracking: enqueue stores `pendingDownloadId` + `pendingTag` on the panel. A `DownloadReconciler` queries `DownloadManager` for each pending id: `STATUS_SUCCESSFUL` → `previousTag = pendingTag`, clear pending; `STATUS_FAILED` or missing (cancelled) → clear pending and emit a one-shot "download did not complete" message. It runs on app start/resume and when an `ACTION_DOWNLOAD_COMPLETE` receiver (registered at runtime while the app is in the foreground) fires. *Alternative:* manifest receiver only — rejected because delivery to a non-exported manifest receiver from the download provider is not something to rely on, and the query is needed anyway for downloads that finish while the app is dead. **Note:** this records the previous version on *completed* download rather than on start, so a failed download never hides an update.

### Web
`Intent(ACTION_VIEW, uri)` built only from `releaseUrl` or source `url`, both checked to be `https`; `ActivityNotFoundException` → snackbar "No browser available". No package-visibility `<queries>` needed since we do not pre-query.

### Security baseline
`network_security_config.xml` with `cleartextTrafficPermitted="false"`; `android:allowBackup="false"` (nothing worth restoring and avoids leaking the source list); only `INTERNET` permission; no `REQUEST_INSTALL_PACKAGES`; no secrets in `BuildConfig`. R8 rules for kotlinx.serialization models in release builds.

### UI notes
- Settings list: header row + `LazyColumn` rows with two weighted columns and a trailing delete `IconButton` (accessible label "Delete <name>") opening an `AlertDialog`. A visible icon is chosen over swipe/long-press for discoverability and accessibility.
- Panel sign: icon + text ("Update available" / "Up to date" / "Check failed: <reason>"); the counter is a `Badge`-style number in the top app bar actions.
- Form state in the ViewModel via `SavedStateHandle` so input survives rotation and process death.

## Risks / Trade-offs

- [Anonymous rate limit: users with many sources or frequent refreshes hit 60/h] → one call per source in the common case, stop early once limited, show the reset time. A personal token is a later change.
- [Tag text inequality flags "updates" when a maintainer re-tags or the latest release is older than the previously downloaded one] → accepted for 0.0.1, as decided; it errs toward showing an update.
- [APK selection by name heuristics can pick the wrong build for repos with unusual naming] → falls back predictably; Web lets the user pick manually. Logic is pure and tested so heuristics can be tuned.
- [Downloaded APKs are unverified third-party binaries] → the app never installs; the user installs through the system installer, which enforces signature-update rules.
- [`latest` excludes pre-releases, so repos that only publish pre-releases/nightlies show "No releases"] → explicit reason on the panel; pre-release support is out of scope.
- [Android 17 behaviour changes not yet exercised] → instrumented smoke test on an API 37 emulator is part of the tasks.

## Migration Plan

Greenfield; nothing to migrate. Room starts at schema version 1 with `exportSchema = true` (schemas committed under `app/schemas/`) so future changes can add migrations.

## Open Questions

- Final application ID. `com.emutoolbox` is used as a placeholder; it must be settled before any public release because it cannot change afterwards, but it does not affect specs or tasks.
- App icon and colour scheme: default Material 3 dynamic colour with a placeholder adaptive icon until assets exist.

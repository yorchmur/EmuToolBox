# Tasks

## 1. Project scaffold

- [x] 1.1 Create the Gradle Kotlin DSL project at the repo root (`settings.gradle.kts`, root and `:app` `build.gradle.kts`, `gradle/libs.versions.toml`, Gradle wrapper, `.gitignore` for build outputs and `local.properties`) and verify `./gradlew help` succeeds
- [x] 1.2 Configure `:app` with application ID `com.emutoolbox`, `compileSdk`/`targetSdk` 37, `minSdk` 29, `versionCode` 1, `versionName` "0.0.1", Java/Kotlin toolchain, Compose, KSP, Hilt, Room (schema export to `app/schemas/`), Retrofit/OkHttp/kotlinx.serialization, Navigation Compose, Lifecycle, and test dependencies (JUnit, Turbine, coroutines-test, MockWebServer, Room testing, Compose UI test); verify `./gradlew :app:assembleDebug` succeeds
- [x] 1.3 Add `AndroidManifest.xml` (label "EmuToolBox", `INTERNET` permission only, `allowBackup="false"`, `networkSecurityConfig` with cleartext disabled), `Application` class annotated for Hilt, placeholder adaptive icon, Material 3 theme with dynamic colour; verify `aapt2 dump badging` (or `apkanalyzer manifest print`) on the debug APK shows label EmuToolBox, versionName 0.0.1, targetSdk 37 and only the INTERNET permission

## 2. App shell and navigation

- [x] 2.1 Implement `MainActivity` with edge-to-edge Compose content, type-safe routes `Apps`, `Settings`, `AddSource`, `Details(sourceId)`, start destination `Apps`, and placeholder screens; verify the app launches on Apps on an emulator
- [x] 2.2 Implement the `ModalNavigationDrawer` with "Apps" and "Settings" entries (current entry highlighted, closes on select, gestures enabled only on top-level routes, `launchSingleTop` + `popUpTo(Apps)`), and back arrows on `AddSource`/`Details`; verify with a Compose UI test that opening the drawer and selecting Settings shows Settings and closes the drawer, and back from Settings returns to Apps

## 3. Source management

- [x] 3.1 Implement the pure GitHub source parser/normaliser per `specs/source-management` (https only, github.com case-insensitive, exactly owner/repo, optional trailing `/` or `.git`, allowed characters, reject `.`/`..`, no port/query/fragment/user-info) and verify with unit tests covering every scenario in the spec plus edge cases (`.git/`, uppercase host, empty segments, encoded slashes)
- [x] 3.2 Create the Room database v1 with `source` (unique `repoKey` index), `panel` (FK cascade) and `release_asset` (FK cascade) entities and DAOs; verify with Room in-memory tests that insert order is preserved, duplicate `repoKey` is rejected, and deleting a source cascades to its panel and assets; commit the exported schema JSON
- [x] 3.3 Implement `SourceRepository` (observe list, add with validation + duplicate check returning typed errors, delete) and verify with unit tests for success, invalid URL, and duplicate (case-insensitive, `.git` variant)
- [x] 3.4 Build the Settings screen: Add button, Name/Source header row, two weighted single-line columns with ellipsis, trailing delete icon with accessible label, confirmation dialog naming the source, empty-list message; verify with a Compose UI test that confirming delete removes the row and dismissing keeps it
- [x] 3.5 Build the "Add a new source" screen and ViewModel (form state in `SavedStateHandle`, Accept enabled only when both trimmed fields are non-blank, validation on Accept with inline Source error, Cancel/back close without saving, Accept saves and returns); verify with ViewModel unit tests and a Compose UI test covering disabled/enabled Accept, whitespace-only, invalid URL error, duplicate error, Cancel, successful add appearing last, and input surviving recreation (`ActivityScenario.recreate()`)

## 4. Update checking

- [x] 4.1 Implement the GitHub API client (fixed base URL, `releases/latest` and `repos/{owner}/{repo}` endpoints, required headers, timeouts, serialisable models with R8 keep rules) and the pure error classifier (no network, rate limited with reset time, not found vs. no releases via follow-up call, unknown); verify with MockWebServer tests for 200, 404+200, 404+404, 403 with `X-RateLimit-Remaining: 0`, 429, and a dropped connection
- [x] 4.2 Implement the pure update-detection rule (`latestTag != null && latestTag != previousTag`) and update counter; verify with unit tests for newer, same, never-downloaded, and never-checked cases
- [x] 4.3 Implement `RefreshUseCase` (mutex guard, orphan-panel cleanup, create panels for sources without one, concurrent checks with parallelism 4, per-source writes as results arrive, keep last known version on failure, short-circuit remaining sources after a rate limit, store only `.apk` assets); verify with unit tests using a fake API: new source gets a panel, deleted source's panel stays gone, one failing source does not affect others, offline keeps previous content, second concurrent refresh is a no-op, rate limit stops further calls
- [x] 4.4 Build the Apps screen and ViewModel: top app bar with Refresh button (progress while running) and update counter at top right, panel list (name, Details button, icon + text sign for update available / up to date / check failed with reason and rate-limit reset time), empty state pointing to Settings, content loaded from Room before any refresh; verify with a Compose UI test against a fake repository covering counter values (including 0), each sign, and the empty state, and manually verify panels persist across app restart

## 5. Release details and download

- [x] 5.1 Implement the pure APK selector (device primary ABI with aliases, then `universal`, then first APK, ignore non-APK) and file-name sanitiser (unsafe characters, path traversal, leading dots, enforce `.apk`, ` (n)` suffix when the name exists); verify with unit tests for every scenario in `specs/release-details` including `../../evil.apk`
- [x] 5.2 Implement the download wrapper and `DownloadReconciler` (https-only enqueue to public Downloads with notification and APK MIME type, store `pendingDownloadId`/`pendingTag`, reconcile on start/resume and on a runtime-registered `ACTION_DOWNLOAD_COMPLETE` receiver: success sets `previousTag`, failure/missing clears pending and emits a message); verify with unit tests over a fake download-status source for success, failure, cancelled (missing id), and completion while the app was closed
- [x] 5.3 Build the Details screen and ViewModel: title "Details of [Name]", previous version ("None" when absent), new version ("Unknown" when absent), Web button (https-only, release URL else repo URL, "No browser available" on `ActivityNotFoundException`), Download button (disabled with reason when no release or no APK, confirmation that the download started, failure message); verify with a Compose UI test against fakes covering each state, and an instrumented test that tapping Web fires an `ACTION_VIEW` intent for the expected https URL (Espresso-Intents)

## 6. Integration checks

- [x] 6.1 Run `./gradlew :app:lintDebug :app:testDebugUnitTest :app:connectedDebugAndroidTest` on an API 37 (Android 17) emulator and an API 29 emulator and verify all pass with no lint errors
- [x] 6.2 Manual end-to-end on an Android 17 emulator: add a real repository with APK releases (e.g. `https://github.com/hrydgard/ppsspp` or another with `.apk` assets), Refresh, confirm update sign and counter, open Details, tap Web, tap Download, confirm the APK lands in Downloads, the panel turns up to date and the counter drops; delete the source and confirm the panel disappears; record the outcome in the change folder as `verification.md`

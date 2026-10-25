# Verification

## Manual end-to-end (task 6.2)

- **Date:** 2026-10-25
- **Device:** Android Emulator `Medium_Phone_API_37.0` (Android 17, API 37, x86_64, Google Play image)
- **Build:** `app-debug.apk`, versionName 0.0.1, targetSdk 37
- **Network:** real GitHub REST API, unauthenticated

The UI was driven through `adb` (input events plus `uiautomator dump` to read the screen).

| Step | Expected | Observed | Result |
|---|---|---|---|
| Cold start from the launcher | Apps screen, empty state, counter 0 | "No apps yet. Add a source in Settings, then tap Refresh.", counter "0 updates available" | Pass |
| Settings → Add: `Lemuroid` / `https://github.com/Swordfish90/Lemuroid` | Saved, listed | Row "Lemuroid · https://github.com/Swordfish90/Lemuroid" | Pass |
| Add: `PPSSPP` / `https://github.com/hrydgard/ppsspp.git` | Saved without `.git`, listed last | Row "PPSSPP · https://github.com/hrydgard/ppsspp" below Lemuroid | Pass |
| Apps → Refresh | Panel per source, update sign, counter 2 | Lemuroid "New version: 1.17.0 · Update available", PPSSPP "New version: v1.20.4 · Update available", counter 2 | Pass |
| Force-stop and relaunch | Same panels, signs and counter without refreshing | Identical content, counter 2 | Pass |
| Details of PPSSPP (latest release has no APK) | Previous "None", new "v1.20.4", Download disabled with a reason | "None", "v1.20.4", "The latest release has no APK.", Download button `enabled=false`, Web enabled | Pass |
| Tap Web | Browser opens the https release page | `ACTION_VIEW` + `BROWSABLE` for `https://github.com/...` dispatched to Chrome (Chrome showed its first-run screen) | Pass |
| Details of Lemuroid → Download | Download starts, on-screen confirmation | "Download started: lemuroid-app-free-dynamic-release.apk. Progress is shown in the notification." | Pass |
| Download completes | APK in Downloads; previous version updated | `/sdcard/Download/lemuroid-app-free-dynamic-release.apk`, 11,985,230 bytes (matches the asset); previous version "1.17.0" | Pass |
| Download again | New file name, existing file untouched | `lemuroid-app-free-dynamic-release (1).apk` created; original kept with its earlier timestamp | Pass |
| Back to Apps | Lemuroid up to date, counter drops | Lemuroid "Up to date", counter "1 update available" | Pass |
| Settings → delete Lemuroid → confirm | Dialog names the source; row removed | "Lemuroid will be removed together with its release information."; row gone | Pass |
| Back to Apps, then Refresh | Lemuroid panel gone and not restored | Only PPSSPP shown before and after Refresh, counter 1 | Pass |

No crashes were recorded in `logcat -b crash` during the run.

## Automated checks (task 6.1)

`./gradlew :app:lintDebug :app:testDebugUnitTest :app:connectedDebugAndroidTest` was run with two emulators connected at once:

| Device | Android | Instrumented tests |
|---|---|---|
| `Medium_Phone_API_37.0` (Google Play, x86_64) | 17 (API 37) | 43 / 43 passed |
| `EmuToolBox_API_29` (Google APIs, x86_64, Pixel 5 profile) | 10 (API 29) | 43 / 43 passed |

- Lint: "No issues found."
- JVM unit tests: 91 / 91 passed.
- The debug APK's `aapt2 dump badging` shows label EmuToolBox, versionName 0.0.1, targetSdk 37 and `android.permission.INTERNET` as the only permission.
- `:app:assembleRelease` (R8 with resource shrinking) builds successfully.

## Android 10 smoke test

On the API 29 emulator, against the real GitHub API: cold start on Apps, add Lemuroid, Refresh ("Update available", counter 1), Details, Download. The APK was saved to `/sdcard/Download/` (11,985,230 bytes) without any storage permission.

During that download the emulator's system DownloadManager hit an SSL `BAD_DECRYPT` read error and parked the download as "waiting to retry". The app kept the download pending, so the previous version stayed "None" and the update sign stayed on. After DownloadManager's retry finished successfully, the app recorded previous version "1.17.0" and the counter dropped to 0. This is the required behaviour: a download that has not completed never hides an update.

## Android 16 compatibility check

Added after the change's tasks were complete, to confirm Android 16 (API 36) in the middle of the supported range.

- **Device:** `EmuToolBox_API_36` (Android 16, API 36, Google APIs x86_64, image revision 7, Pixel 5 profile); it was the only device connected.
- `./gradlew :app:lintDebug :app:testDebugUnitTest :app:connectedDebugAndroidTest --rerun-tasks`: lint "No issues found", 91 / 91 unit tests and 43 / 43 instrumented tests passed.

Smoke test against the real GitHub API:

| Step | Observed | Result |
|---|---|---|
| Cold start | Apps screen, empty state, counter 0 | Pass |
| Source with a mistyped repository (`.../Swordfish90/Lemidur`, garbled by the emulator keyboard during scripted input) → Refresh | Panel "Check failed: repository not found"; Details shows "Unknown" and Download disabled with "No release is known yet" | Pass (correct not-found handling) |
| Tap Web on that source | `ACTION_VIEW` + `BROWSABLE` for an `https://github.com/...` address sent to Chrome | Pass |
| Delete that source | Its panel disappeared from Apps immediately | Pass |
| Add `Lemuroid` / `https://github.com/Swordfish90/Lemuroid` → Refresh | "New version: 1.17.0 · Update available", counter 1 | Pass |
| Details → Download | "Download started: lemuroid-app-free-dynamic-release.apk…"; file saved in `/sdcard/Download/` at 11,985,230 bytes; DownloadManager reported SUCCESS | Pass |
| Completion while the app is in the foreground | Previous version became "1.17.0" without leaving the screen (runtime download-complete receiver) | Pass |
| Back to Apps | Lemuroid "Up to date", counter 0 | Pass |

No crashes were recorded in `logcat -b crash`.

## Follow-ups from `/opsx:verify` (2026-10-25)

- **Unexpected check errors are isolated.** `RefreshUseCase` now turns any non-cancellation exception from one source's check into a "check failed: unexpected error" on that panel only, instead of cancelling the other checks and crashing. Covered by `unexpected error fails only that source`.
- **Secondary rate limit.** `403` with a `Retry-After` header is now classified as rate limited (reset time from `Retry-After`), not as an unknown 403. Covered by new classifier and MockWebServer tests.
- **Name clashes in Downloads.** A temporary instrumented probe (not kept) used the real `SystemDownloadService` on `EmuToolBox_API_29` (Android 10) and `EmuToolBox_API_36` (Android 16):
  - `exists()` returned true both for a file the app had downloaded and for a file created by `adb shell`, so the ` (n)` suffix logic sees existing files on both versions.
  - Enqueuing a second download under an already used name made DownloadManager save it as `<name>-1.apk`; the system download service never overwrites either.
  - `COLUMN_LOCAL_URI` is null right after enqueueing, so the requested name is the only one available for the "Download started" message.
  - No code change was needed.
- JVM unit tests after these changes: 94 / 94 passed; lint: no issues.

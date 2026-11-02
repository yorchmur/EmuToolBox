# Design

## Context

See proposal.md for why. The download path today is APK-only at every step:

- `updates/RefreshUseCase.kt` filters the release's assets with `isApk` before writing them to `release_asset`, so other assets never reach the device's database.
- `details/DetailsViewModel.kt` runs `selectApk` over the stored assets and exposes one `DownloadAvailability.Available(asset)`, or `NoRelease` / `NoApk`.
- `domain/FileNames.kt` forces every saved name to end in `.apk`, and `uniqueFileName` strips and re-adds `.apk` when it numbers a duplicate.
- `details/SystemDownloadService.kt` sets the APK MIME type on every request.

`PanelWithSource` already carries the source's `tags` column into the Details ViewModel, so the drivers check needs no new query. Tag matching that ignores case already exists as `hasTag` in `domain/Tags.kt`.

## Goals / Non-Goals

**Goals:**
- Drivers sources can download a ZIP or APK, choosing from a list when there is more than one.
- Everything else about a download is shared with APKs: pending-download tracking, reconciliation, previous version, update signs.

**Non-Goals:**
- Other archive types (`.7z`, `.tar.gz`, …) and GitHub's generated source archives, which are not release assets.
- Opening, extracting or installing anything from a ZIP.
- A file list for sources that are not drivers sources; they keep automatic APK selection.
- Remembering which file the user chose last time.

## Decisions

### Store APK and ZIP assets for every source at Refresh
`RefreshUseCase.record` keeps assets that are APKs or ZIPs, whatever the source's tags. Whether a source may download ZIPs is decided later, when Details is shown.

- *Alternative: store ZIPs only for drivers sources.* Adding the tag would then need a Refresh before Download works, and a refresh racing with a tag edit could store the wrong set. Rejected.
- *Alternative: store every asset.* Releases often carry checksums, signatures and logs. Storing them costs rows for nothing and widens what the Details screen has to filter. Rejected.

No schema change: `release_asset` already holds a name and URL per asset. Existing rows hold only APKs until the source's next successful Refresh, which the spec states.

### Drivers check in the domain, applied in the Details ViewModel
`domain/Tags.kt` gains `const val DRIVERS_TAG = "Drivers"` and `isDriversSource(tags)` built on `hasTag`. `domain/ApkSelector.kt` gains `isZip(name)` and a `downloadCandidates(assets, isDrivers, supportedAbis)` that returns:
- not drivers: `listOfNotNull(selectApk(assets, supportedAbis))`, which is today's behavior;
- drivers: every asset that is an APK or ZIP, in stored order (stored order follows GitHub's list, `ORDER BY id`).

Keeping this as a pure function lets the unit tests cover both paths without the ViewModel.

### Download state carries the candidates
`DownloadAvailability` becomes:
- `Available(asset)` for exactly one candidate;
- `Choose(assets)` for two or more;
- `NoRelease`;
- `NoFile(isDrivers)`, replacing `NoApk`, so the screen picks the "no APK" or "no APK or ZIP" note.

The Download button is enabled for `Available` and `Choose`.

### The list is a dialog whose open flag lives in SavedStateHandle
Tapping Download with `Choose` sets a `pickerOpen` flag in `SavedStateHandle` instead of downloading. The screen shows an `AlertDialog` listing the asset names; choosing one calls `download(asset)` and clears the flag, dismissing clears it. The list itself is not saved: it is derived from the database again after rotation, so it cannot go stale. If a Refresh changes the release while the dialog is open and leaves fewer than two candidates, the flag is cleared and the dialog closes.

- *Alternative: a separate navigation destination.* More code, and a whole screen for one choice. Rejected.
- *Alternative: a dropdown menu anchored to the button.* It does not survive rotation as naturally and is harder to reach with a screen reader. Rejected.

### Downloads only accept a current candidate
`download(asset)` only goes ahead when the asset is in the current state's candidates, compared by name and URL. A stale click from a dialog drawn before a Refresh is ignored, and no URL other than a stored release asset can reach the download service. The existing HTTPS check and the single-download guard stay as they are.

### File names keep their own extension
`sanitizeApkFileName` becomes `sanitizeFileName(assetName, extension)`, where the extension is `.apk` or `.zip` from the asset type. It applies the same rules as today: keep the last path segment, replace unsafe characters, trim leading dots, cap the length, and use `download` as a fallback base. `uniqueFileName` numbers before whichever extension the name ends with (`name (1).zip`). The callers that pass APKs see no change in output.

### MIME type from the file name
`SystemDownloadService.enqueue` sets `application/zip` for names ending in `.zip` and the APK type otherwise, through a small `mimeTypeFor(fileName)` helper. The `Downloader` interface does not change, so the test fake in `DetailsViewModelTest` stays as is.

### Tags hint
`add_source_tags_hint` changes to say tags are separated by commas and that "Drivers" allows ZIP downloads. Add and Edit share the string, so both pick it up.

## Risks / Trade-offs

- [Existing installs have no stored ZIPs until a Refresh] → The spec states it, and the no-APK-or-ZIP note already points the user at a reason. A Refresh fixes it.
- ["Drivers" is a magic word the user has to know] → The Tags hint says it. Matching ignores case, so "drivers" works too.
- [The user picks the wrong driver from a list of similar names] → The list shows the exact asset names from GitHub. The app does nothing with the file beyond saving it.
- [A ZIP download replaces an APK as the "previous version"] → This is intended. Previous version tracks the release tag, not the file type.
- [A drivers release with many assets makes a long list] → The dialog scrolls. Only APKs and ZIPs are listed.

## Migration Plan

No database migration. Ship as a normal update. Rollback is safe: an older version reads the same `release_asset` rows and ignores ZIPs through its own `isApk` filter.

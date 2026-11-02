# Tasks

## 1. Domain rules

- [x] 1.1 Add `DRIVERS_TAG` and `isDriversSource(tags)` to `domain/Tags.kt` and verify with `TagsTest` cases for "Drivers", "drivers" and a source without the tag
- [x] 1.2 Add `isZip(name)` and `downloadCandidates(assets, isDrivers, supportedAbis)` to `domain/ApkSelector.kt` and verify with `ApkSelectorTest` cases: non-drivers returns only the selected APK and ignores ZIPs; drivers returns every APK and ZIP in order; drivers ignores ".7z" and ".sha256"; ".ZIP" counts as a ZIP
- [x] 1.3 Generalise `sanitizeApkFileName` into `sanitizeFileName(assetName, extension)` and make `uniqueFileName` number before `.apk` or `.zip`, and verify with `FileNamesTest`: the existing APK cases still pass, "../drivers/turnip v24.zip" becomes "turnip_v24.zip", and a taken "turnip-v24.zip" becomes "turnip-v24 (1).zip"
- [x] 1.4 Add `mimeTypeFor(fileName)` returning `application/zip` for ".zip" and the APK type otherwise, and verify with a unit test

## 2. Refresh keeps ZIPs

- [x] 2.1 Change `RefreshUseCase.record` to store APK and ZIP assets for every source, and verify with a `RefreshUseCaseTest` case where a release with "app.apk", "driver.zip" and "notes.txt" stores only the first two, in order

## 3. Details download flow

- [x] 3.1 Replace `DownloadAvailability.NoApk` with `NoFile(isDrivers)` and add `Choose(assets)`; compute availability in `DetailsViewModel` from `isDriversSource(row.tags)` and `downloadCandidates`, and verify with `DetailsViewModelTest`: untagged source with APK and ZIP gives `Available(apk)`; drivers source with one ZIP gives `Available(zip)`; with two candidates gives `Choose`; with only ".7z" gives `NoFile(true)`; untagged with only ZIPs gives `NoFile(false)`
- [x] 3.2 Add the `pickerOpen` flag in `SavedStateHandle`: `download()` with `Choose` opens it instead of downloading, `download(asset)` and `dismissPicker()` clear it, and it clears itself when candidates drop below two; verify with `DetailsViewModelTest` cases for open, choose, dismiss, a ViewModel rebuilt from the same `SavedStateHandle`, and a refresh that leaves one candidate
- [x] 3.3 Make `download(asset)` refuse an asset that is not among the current candidates, and verify with a `DetailsViewModelTest` case that nothing is enqueued for a foreign asset
- [x] 3.4 Use `sanitizeFileName` with the asset's extension in `startDownload`, and verify with a `DetailsViewModelTest` case that a chosen ZIP is enqueued as "….zip", recorded as pending, and a taken name gets " (1).zip"
- [x] 3.5 Set the request's MIME type with `mimeTypeFor` in `SystemDownloadService.enqueue`, and verify by downloading a ZIP on a device and checking the notification and the file in Downloads
- [x] 3.6 Add the file-list `AlertDialog` to `DetailsScreen` (asset names in order, scrollable, dismiss on back or outside tap, existing dialog theme) and the "no APK or ZIP" note string, and verify with `DetailsScreenTest`: the dialog lists both files, choosing one shows the download-started note, dismissing starts nothing, and the drivers note text is shown when there is no file
- [x] 3.7 Check that a completed ZIP download records the tag as previous version through the unchanged `DownloadReconciler`, with a `DownloadReconcilerTest` case for a pending ZIP download

## 4. Tags hint

- [x] 4.1 Update `add_source_tags_hint` to mention that "Drivers" allows ZIP downloads, and verify in `AddSourceTest` and `EditSourceTest` that the Tags field shows the new supporting text

## 5. Integration

- [x] 5.1 Run `./gradlew testDebugUnitTest` and `./gradlew connectedDebugAndroidTest` and verify both pass
- [x] 5.2 On a device, add a source with the "Drivers" tag whose latest release has several ZIPs, tap Refresh, then Download, pick one, and verify the file lands in Downloads with a ".zip" name and the panel shows up to date after it completes

## Workflow follow-up

- Archive the change once implemented and verified.

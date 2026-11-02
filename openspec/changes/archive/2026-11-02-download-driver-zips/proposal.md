# Proposal

## Why

Some watched repositories publish GPU drivers rather than apps, and their releases ship ZIP files with no APK. Today Download only ever fetches an APK, so for those sources the Details screen says "The latest release has no APK" and the user has to go through the browser. Tagging such a source "Drivers" should let EmuToolBox download its ZIPs too.

## What Changes

- A source whose tags include "Drivers" (any letter case) is a drivers source. Its Download accepts release assets ending in `.zip` as well as `.apk`.
- When a drivers source's latest release has exactly one APK or ZIP, Download fetches it straight away, as today.
- When it has more than one, Download opens a list of those files by name, in the order GitHub lists them, and downloads the one the user picks. Dismissing the list downloads nothing. The open list survives rotation.
- Sources without the "Drivers" tag are unchanged: APK only, picked automatically by CPU architecture, then "universal", then the first APK. No list.
- Whether a source is a drivers source is decided from its current tags each time Details is shown, so adding or removing the tag takes effect without a Refresh.
- Refresh now stores both APK and ZIP assets of the latest release for every source. Release assets of other types are still ignored. Installs that already have release information only see ZIPs after their next Refresh.
- A downloaded ZIP is saved under a sanitised name that keeps the `.zip` extension, never overwrites an existing file (`name (1).zip`), and is announced to the system as a ZIP. The app never opens or extracts it.
- For a drivers source with neither APK nor ZIP, the disabled Download note says the release has no APK or ZIP.
- A completed ZIP download records its release as the previous version, exactly like an APK, so update signs and the counter behave the same.
- The Tags field's hint on the Add and Edit source screens mentions that the "Drivers" tag allows ZIP downloads.

The prompt this change was made from is kept in `prompts/1-ZipsForDrivers.txt` in this change folder.

## Capabilities

### New Capabilities

_None._

### Modified Capabilities

- `release-details`: Download, asset selection, the unavailable note and safe file handling cover ZIPs for drivers sources. Adds the drivers-source rule, the file list for several candidates, and the stored-asset rule after Refresh.
- `source-management`: the Tags field hint mentions "Drivers". "Release information" now means the release's downloadable assets (APKs and ZIPs) rather than its APK assets.

## Impact

- **Domain**: `domain/ApkSelector.kt` (an `isZip` check and a way to list a drivers source's candidates), `domain/FileNames.kt` (sanitising and de-duplicating names keep `.apk` or `.zip`), `domain/Tags.kt` (the reserved "Drivers" tag).
- **Refresh**: `updates/RefreshUseCase.kt` stores APK and ZIP assets instead of APKs only. No schema change, no migration.
- **Details**: `details/DetailsViewModel.kt` (candidates for drivers sources, picker state in `SavedStateHandle`, download of a chosen asset), `details/DetailsScreen.kt` (file list dialog, the new unavailable note), `details/SystemDownloadService.kt` and `details/Downloads.kt` (MIME type per file type).
- **Sources**: `sources/AddSourceScreen.kt` uses the extended Tags hint string.
- **Resources**: new and changed strings in `res/values/strings.xml`.
- **Tests**: unit tests for the selector, file names, refresh asset storage and the Details ViewModel. Instrumented tests for the file list on the Details screen.
- **Network and permissions**: none. Downloads stay HTTPS-only through the system download service, with no storage or install permission.

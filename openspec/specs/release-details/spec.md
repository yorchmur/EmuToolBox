# release-details Specification

## Purpose

Gives the user a per-application view of the version they last downloaded and the latest release, with ways to open the release page in a browser and to download the release APK to the device.

## Requirements

### Requirement: Details screen
Tapping "Details" on a panel SHALL open a screen titled "Details of [Name]", where [Name] is the source's Name, showing the previous version, the new version, a "Web" button and a "Download" button. Back SHALL return to the Apps screen.

#### Scenario: Open details
- **WHEN** the user taps "Details" on the "PPSSPP" panel
- **THEN** a screen titled "Details of PPSSPP" opens with previous version, new version, "Web" and "Download"

### Requirement: Version fields
The previous version SHALL be the release tag last downloaded successfully through EmuToolBox for this source, or "None" if there is none. The new version SHALL be the latest release tag found by the last successful check, or "Unknown" if no check has succeeded.

#### Scenario: Never downloaded
- **WHEN** the user opens details for a source with latest release "v1.19" and no completed download
- **THEN** previous version shows "None" and new version shows "v1.19"

#### Scenario: Never checked successfully
- **WHEN** every check for the source has failed
- **THEN** new version shows "Unknown"

### Requirement: Web opens the release page
"Web" SHALL open the device's default browser at the latest release's page, or at the repository page when no release is known. Only `https` addresses SHALL be opened; if no browser can handle the address, the app SHALL show a message instead of crashing.

#### Scenario: Open release page
- **WHEN** the user taps "Web" for a source whose latest release is known
- **THEN** the default browser opens that release's GitHub page

#### Scenario: No browser
- **WHEN** no installed app can open web links and the user taps "Web"
- **THEN** a message says no browser is available

### Requirement: Download the release APK
"Download" SHALL download one file attached to the latest release into the device's public Downloads folder using the system download service, which shows its progress notification. For a source that is not a drivers source the file SHALL be an APK; for a drivers source it SHALL be an APK or a ZIP. The app SHALL confirm on screen that the download started. Download SHALL require no storage permission.

#### Scenario: Start download
- **WHEN** the user taps "Download" for a release with an APK asset
- **THEN** the APK begins downloading to Downloads, a system notification shows its progress, and the screen confirms the download started

#### Scenario: Drivers source with one ZIP
- **WHEN** the source is tagged "Drivers" and its latest release has one asset "turnip-v24.zip" and no APK, and the user taps "Download"
- **THEN** "turnip-v24.zip" begins downloading to Downloads with a progress notification, and the screen confirms the download started

### Requirement: APK selection
For a source that is not a drivers source, when the release has several APK assets, the app SHALL choose the one whose name matches the device's preferred CPU architecture, otherwise one marked "universal", otherwise the first APK. Assets that are not APK files SHALL be ignored for such a source.

#### Scenario: ABI-specific asset
- **WHEN** the device prefers arm64-v8a and the release has "app-arm64-v8a.apk", "app-armeabi-v7a.apk" and "app-universal.apk"
- **THEN** "app-arm64-v8a.apk" is downloaded

#### Scenario: Universal fallback
- **WHEN** no asset name matches the device's architecture and one contains "universal"
- **THEN** the universal APK is downloaded

#### Scenario: ZIP ignored without the Drivers tag
- **WHEN** a source without the "Drivers" tag has a latest release with "app.apk" and "extras.zip"
- **THEN** "Download" fetches "app.apk" directly and no file list is shown

### Requirement: Download unavailable
"Download" SHALL be disabled, with a visible reason, when no release is known or the latest release has no asset the source may download. For a source that is not a drivers source the reason SHALL say the release has no APK; for a drivers source it SHALL say the release has no APK or ZIP. "Web" SHALL remain available.

#### Scenario: Release without APK
- **WHEN** the latest release only has source archives
- **THEN** "Download" is disabled with a note that the release has no APK, and "Web" still works

#### Scenario: Drivers release without APK or ZIP
- **WHEN** the source is tagged "Drivers" and its latest release only has a ".7z" asset
- **THEN** "Download" is disabled with a note that the release has no APK or ZIP, and "Web" still works

### Requirement: Previous version updates on completed download
When a download completes successfully, the app SHALL record that release tag as the source's previous version, which clears its update-available sign and lowers the update counter. A failed or cancelled download SHALL leave the previous version unchanged and SHALL be reported to the user.

#### Scenario: Download completes
- **WHEN** the download of "v1.19" finishes successfully
- **THEN** previous version becomes "v1.19" and the panel shows up to date

#### Scenario: Download fails
- **WHEN** the download fails or is cancelled
- **THEN** previous version is unchanged, the panel still shows update available, and the user is told the download did not complete

#### Scenario: App closed during download
- **WHEN** the app is closed before a download finishes and reopened after it completed
- **THEN** previous version reflects the completed download

### Requirement: Safe file handling
The saved file name SHALL be derived from the asset name with path separators and other unsafe characters removed, SHALL end in ".apk" for an APK and ".zip" for a ZIP, and SHALL NOT overwrite an existing file. Only assets served over HTTPS SHALL be downloaded. The app SHALL NOT install APKs, open or extract ZIPs, or request permission to install packages.

#### Scenario: Unsafe asset name
- **WHEN** an asset is named "../../evil.apk"
- **THEN** the file is saved directly in Downloads under a sanitised name such as "evil.apk"

#### Scenario: Unsafe ZIP name
- **WHEN** a drivers source's asset is named "../drivers/turnip v24.zip"
- **THEN** the file is saved directly in Downloads under a sanitised name ending in ".zip", such as "turnip_v24.zip"

#### Scenario: File already exists
- **WHEN** a file with the chosen name already exists in Downloads
- **THEN** the new download is saved under a different name and the existing file is untouched

#### Scenario: ZIP already exists
- **WHEN** "turnip-v24.zip" already exists in Downloads and the user downloads an asset of that name
- **THEN** the new file is saved as "turnip-v24 (1).zip" and the existing file is untouched

#### Scenario: No install
- **WHEN** a download completes
- **THEN** the app does not open an installer; the user installs from the notification or Downloads themselves

#### Scenario: ZIP not opened
- **WHEN** a ZIP download completes
- **THEN** the app does not open or extract it

### Requirement: Drivers sources
A source SHALL be a drivers source when one of its tags is "Drivers", ignoring letter case. This SHALL be decided from the source's current tags whenever its Details screen is shown, without needing a Refresh. A ZIP asset SHALL be one whose name ends in ".zip", ignoring letter case.

#### Scenario: Tag in another case
- **WHEN** a source has the tag "drivers"
- **THEN** its Details screen treats it as a drivers source

#### Scenario: Tag added after Refresh
- **WHEN** a refreshed source's latest release has only "turnip-v24.zip", and the user adds the tag "Drivers" in Settings and opens its Details
- **THEN** "Download" is enabled without a new Refresh

#### Scenario: Tag removed
- **WHEN** the user removes the "Drivers" tag from a source whose latest release has only ZIP assets
- **THEN** its Details screen shows "Download" disabled with the no-APK note

### Requirement: Choose among several files
When a drivers source's latest release has more than one APK or ZIP asset, tapping "Download" SHALL open a list of those assets by name, in the order GitHub lists them, and SHALL NOT start a download. Choosing an entry SHALL close the list and download that asset. Dismissing the list SHALL download nothing. With exactly one such asset, "Download" SHALL download it without showing the list.

#### Scenario: Several ZIPs
- **WHEN** a drivers source's release has "turnip-a7xx.zip" and "turnip-a6xx.zip" and the user taps "Download"
- **THEN** a list shows "turnip-a7xx.zip" then "turnip-a6xx.zip", and nothing is downloaded yet

#### Scenario: Pick a file
- **WHEN** the list is open and the user chooses "turnip-a6xx.zip"
- **THEN** the list closes, "turnip-a6xx.zip" begins downloading, and the screen confirms the download started

#### Scenario: APK and ZIP together
- **WHEN** a drivers source's release has "tool.apk" and "driver.zip" and the user taps "Download"
- **THEN** the list shows both files

#### Scenario: Dismiss the list
- **WHEN** the list is open and the user dismisses it with back or by tapping outside it
- **THEN** the list closes, nothing is downloaded, and the previous version is unchanged

#### Scenario: Rotate with the list open
- **WHEN** the list is open and the user rotates the device
- **THEN** the list is still open with the same files

### Requirement: Downloadable assets kept after Refresh
On a successful check, the app SHALL keep the latest release's APK and ZIP assets for every source, whether or not it is a drivers source, and SHALL ignore assets of other types. A source checked before this version SHALL offer its ZIPs only after its next successful Refresh.

#### Scenario: ZIPs kept for an untagged source
- **WHEN** a source without the "Drivers" tag is refreshed and its release has "app.apk" and "driver.zip", and the user then adds the "Drivers" tag
- **THEN** its Details "Download" offers both "app.apk" and "driver.zip"

#### Scenario: Upgrade before Refresh
- **WHEN** a drivers source was last refreshed by a version that kept only APKs and its release has only ZIPs
- **THEN** its Details show "Download" disabled with the no-APK-or-ZIP note until the user taps "Refresh"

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
"Download" SHALL download one APK attached to the latest release into the device's public Downloads folder using the system download service, which shows its progress notification. The app SHALL confirm on screen that the download started. Download SHALL require no storage permission.

#### Scenario: Start download
- **WHEN** the user taps "Download" for a release with an APK asset
- **THEN** the APK begins downloading to Downloads, a system notification shows its progress, and the screen confirms the download started

### Requirement: APK selection
When the release has several APK assets, the app SHALL choose the one whose name matches the device's preferred CPU architecture, otherwise one marked "universal", otherwise the first APK. Assets that are not APK files SHALL be ignored.

#### Scenario: ABI-specific asset
- **WHEN** the device prefers arm64-v8a and the release has "app-arm64-v8a.apk", "app-armeabi-v7a.apk" and "app-universal.apk"
- **THEN** "app-arm64-v8a.apk" is downloaded

#### Scenario: Universal fallback
- **WHEN** no asset name matches the device's architecture and one contains "universal"
- **THEN** the universal APK is downloaded

### Requirement: Download unavailable
"Download" SHALL be disabled, with a visible reason, when no release is known or the latest release has no APK asset. "Web" SHALL remain available.

#### Scenario: Release without APK
- **WHEN** the latest release only has source archives
- **THEN** "Download" is disabled with a note that the release has no APK, and "Web" still works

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
The saved file name SHALL be derived from the asset name with path separators and other unsafe characters removed, SHALL end in ".apk", and SHALL NOT overwrite an existing file. Only assets served over HTTPS SHALL be downloaded. The app SHALL NOT install APKs or request permission to install packages.

#### Scenario: Unsafe asset name
- **WHEN** an asset is named "../../evil.apk"
- **THEN** the file is saved directly in Downloads under a sanitised name such as "evil.apk"

#### Scenario: File already exists
- **WHEN** a file with the chosen name already exists in Downloads
- **THEN** the new download is saved under a different name and the existing file is untouched

#### Scenario: No install
- **WHEN** a download completes
- **THEN** the app does not open an installer; the user installs from the notification or Downloads themselves

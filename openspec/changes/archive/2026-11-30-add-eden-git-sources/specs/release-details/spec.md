# Spec Delta

## MODIFIED Requirements

### Requirement: Web opens the release page
"Web" SHALL open the device's default browser at the latest release's page on the source's own host, or at the repository page when no release is known. Only `https` addresses SHALL be opened; if no browser can handle the address, the app SHALL show a message instead of crashing.

#### Scenario: Open release page
- **WHEN** the user taps "Web" for a GitHub source whose latest release is known
- **THEN** the default browser opens that release's GitHub page

#### Scenario: Open Eden release page
- **WHEN** the user taps "Web" for the "https://git.eden-emu.dev/eden-emu/eden" source whose latest release is "v0.2.1"
- **THEN** the default browser opens "https://git.eden-emu.dev/eden-emu/eden/releases/tag/v0.2.1"

#### Scenario: Eden source never checked
- **WHEN** the user taps "Web" for a git.eden-emu.dev source with no known release
- **THEN** the default browser opens the repository page "https://git.eden-emu.dev/<owner>/<repo>"

#### Scenario: No browser
- **WHEN** no installed app can open web links and the user taps "Web"
- **THEN** a message says no browser is available

### Requirement: APK selection
For a source that is not a drivers source, the app SHALL choose the APK whose name matches the device's preferred CPU architecture, otherwise one marked "universal". When neither exists and the release has more than one APK, tapping "Download" SHALL open the file list of those APKs, which behaves as in "Choose among several files", instead of picking one. Assets that are not APK files SHALL be ignored for such a source.

#### Scenario: ABI-specific asset
- **WHEN** the device prefers arm64-v8a and the release has "app-arm64-v8a.apk", "app-armeabi-v7a.apk" and "app-universal.apk"
- **THEN** "app-arm64-v8a.apk" is downloaded

#### Scenario: Universal fallback
- **WHEN** no asset name matches the device's architecture and one contains "universal"
- **THEN** the universal APK is downloaded

#### Scenario: ZIP ignored without the Drivers tag
- **WHEN** a source without the "Drivers" tag has a latest release with "app.apk" and "extras.zip"
- **THEN** "Download" fetches "app.apk" directly and no file list is shown

#### Scenario: Several APKs, none fits
- **WHEN** the device prefers arm64-v8a and the "https://git.eden-emu.dev/eden-emu/eden" release "v0.2.1" has "Eden-Android-v0.2.1-chromeos.apk", "Eden-Android-v0.2.1-legacy.apk", "Eden-Android-v0.2.1-optimized.apk" and "Eden-Android-v0.2.1-standard.apk", and the user taps "Download"
- **THEN** a list shows those four files in that order and nothing is downloaded yet

#### Scenario: Pick from several APKs
- **WHEN** that list is open and the user chooses "Eden-Android-v0.2.1-standard.apk"
- **THEN** the list closes, that APK begins downloading, and the screen confirms the download started

#### Scenario: Several APKs on GitHub
- **WHEN** a GitHub source without the "Drivers" tag has a release with "app-full.apk" and "app-lite.apk" and neither matches the device's architecture nor says "universal"
- **THEN** tapping "Download" shows both files to choose from

#### Scenario: Dismiss the APK list
- **WHEN** the APK list is open and the user dismisses it
- **THEN** nothing is downloaded and the previous version is unchanged

## ADDED Requirements

### Requirement: Eden sources download like GitHub sources
For a git.eden-emu.dev source, "Download" SHALL follow the same rules as for a GitHub source. This covers the APK selection, the drivers and ZIP rules, the file list, safe file handling, HTTPS only, no install, and recording the previous version on completion. Files MAY be served from another `eden-emu.dev` host, such as `stable.eden-emu.dev`.

#### Scenario: Eden APK download
- **WHEN** the user chooses "Eden-Android-v0.2.1-standard.apk", served from "https://stable.eden-emu.dev/v0.2.1/Eden-Android-v0.2.1-standard.apk", from the "v0.2.1" file list
- **THEN** it begins downloading to Downloads with a progress notification, and when it completes the previous version becomes "v0.2.1"

#### Scenario: Non-https asset refused
- **WHEN** an Eden release lists an asset whose download address is not https
- **THEN** that asset is not downloaded, and "Download" is disabled when no other downloadable asset is left

### Requirement: APK links from Eden release notes
For a git.eden-emu.dev source whose latest release has no attached APK or ZIP, the app SHALL take the APKs offered by the release notes. These are links that use https, whose host is `eden-emu.dev` or ends in `.eden-emu.dev`, whose path ends in `.apk` ignoring case, and that have no query or fragment. The links SHALL be kept in note order without duplicates, and each file is named after the last path segment. ZIPs SHALL NOT be taken from notes. GitHub sources SHALL NOT read notes.

#### Scenario: Nightly release
- **WHEN** the "https://git.eden-emu.dev/eden-ci/nightly" release "v1795995219.ef22d01ad2" has no attached files and its notes link "https://nightly.eden-emu.dev/v1795995219.ef22d01ad2/Eden-Android-ef22d01ad2-standard.apk", "-optimized.apk" and "-legacy.apk", and the user taps "Download" after a Refresh
- **THEN** a list shows "Eden-Android-ef22d01ad2-standard.apk", "Eden-Android-ef22d01ad2-optimized.apk" and "Eden-Android-ef22d01ad2-legacy.apk" in that order

#### Scenario: Attached files win
- **WHEN** an Eden release has attached APKs and its notes also link APKs
- **THEN** only the attached APKs are offered

#### Scenario: Windows ZIPs in notes ignored
- **WHEN** a nightly's notes link "https://nightly.eden-emu.dev/v1/Eden-Windows-x-amd64-msvc-standard.zip" and the source is tagged "Drivers"
- **THEN** that ZIP is not offered

#### Scenario: Notes without APK links
- **WHEN** an Eden release has no attached files and its notes link no APK
- **THEN** "Download" is disabled with the no-APK note and "Web" still works

### Requirement: Release-notes links are untrusted
Only the first 64 KiB of a release's notes SHALL be scanned for links, and at most 20 APK links SHALL be kept. A link that does not meet every condition in "APK links from Eden release notes" SHALL be ignored, and ignoring it SHALL NOT fail the check.

#### Scenario: Hostile links ignored
- **WHEN** an Eden release's notes link "http://nightly.eden-emu.dev/a.apk", "https://evil.com/a.apk", "https://eden-emu.dev.attacker.net/a.apk", "https://nightly.eden-emu.dev/a.apk?x=1", "javascript:alert(1)" and "https://nightly.eden-emu.dev/b.apk"
- **THEN** only "b.apk" is offered

#### Scenario: Too many links
- **WHEN** an Eden release's notes link 25 different APKs on nightly.eden-emu.dev
- **THEN** only the first 20 are offered

#### Scenario: Huge notes
- **WHEN** an Eden release's notes are 5 MiB long with an APK link only after the first 64 KiB
- **THEN** no APK is offered from the notes and the check still succeeds

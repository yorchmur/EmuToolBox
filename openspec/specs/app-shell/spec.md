# app-shell Specification

## Purpose

Defines the EmuToolBox application's identity, version, supported platform, the drawer navigation that connects its Apps, Settings and About screens, and the About and open-source Licences screens.

## Requirements

### Requirement: Application identity and version
The application SHALL be named "EmuToolBox". Its reported version name SHALL be the version name declared by the build it was installed from, and every place in the app that shows the version SHALL show that same value.

#### Scenario: Launcher label
- **WHEN** the app is installed on a device
- **THEN** the launcher shows it as "EmuToolBox"

#### Scenario: Reported version
- **WHEN** the installed package's version is inspected
- **THEN** its version name is the one declared by the build it was installed from

### Requirement: Android 17 compatibility
The application SHALL install and run on devices running Android 17 and SHALL target the Android 17 API level. It SHALL also run on every Android version from Android 10 upward.

#### Scenario: Runs on Android 17
- **WHEN** the app is launched on an Android 17 device
- **THEN** it opens on the Apps screen without crashing or compatibility warnings

#### Scenario: Runs on the oldest supported version
- **WHEN** the app is launched on an Android 10 device
- **THEN** every screen and action described in these specs works

### Requirement: Drawer navigation
The application SHALL provide a navigation drawer with exactly four entries, in this order: "Apps", "RetroAchievements", "Settings", "About". Selecting an entry SHALL show that screen and close the drawer. The drawer SHALL be reachable from all four screens.

#### Scenario: Open the drawer
- **WHEN** the user taps the navigation icon or swipes from the start edge on the Apps, RetroAchievements, Settings or About screen
- **THEN** the drawer opens showing "Apps", "RetroAchievements", "Settings" and "About" in that order, with the current screen's entry highlighted

#### Scenario: Navigate to RetroAchievements
- **WHEN** the user selects "RetroAchievements" in the drawer
- **THEN** the drawer closes and the RetroAchievements screen is shown

#### Scenario: Navigate to Settings
- **WHEN** the user selects "Settings" in the drawer
- **THEN** the drawer closes and the Settings screen is shown

#### Scenario: Navigate to About
- **WHEN** the user selects "About" in the drawer
- **THEN** the drawer closes and the About screen is shown

### Requirement: Start destination
The application SHALL open on the Apps screen when launched.

#### Scenario: Cold start
- **WHEN** the user launches the app from the launcher
- **THEN** the Apps screen is shown

### Requirement: State survives configuration changes
Screen content and in-progress form input SHALL be preserved across configuration changes such as rotation or theme change.

#### Scenario: Rotate during input
- **WHEN** the user has typed into the "Add a new source" fields and rotates the device
- **THEN** the typed values are still present

### Requirement: Back from About returns to Apps
Pressing Back on the About screen SHALL return to the Apps screen, whichever screen About was opened from.

#### Scenario: About opened from Settings
- **WHEN** the user goes Apps → Settings → About through the drawer and presses Back
- **THEN** the Apps screen is shown

### Requirement: Back from RetroAchievements returns to Apps
Pressing Back on the top-level RetroAchievements screen SHALL return to the Apps screen, whichever screen RetroAchievements was opened from.

#### Scenario: RetroAchievements opened from Settings
- **WHEN** the user goes Apps → Settings → RetroAchievements through the drawer and presses Back
- **THEN** the Apps screen is shown

### Requirement: About section order
The About screen SHALL scroll vertically and SHALL show its sections in this order: application name, version and year of last update; build details with the Copy control; project links; technologies; licence notice with the open-source licences entry; privacy summary; disclaimer.

#### Scenario: Scrolling through About
- **WHEN** the user opens About and scrolls to the bottom
- **THEN** the sections appear in the listed order, ending with the disclaimer

### Requirement: About shows the application name and version
The About screen SHALL show the application name "EmuToolBox" and the version name of the installed build. The shown version SHALL equal the installed package's version name.

#### Scenario: Version matches the package
- **WHEN** the user opens the About screen
- **THEN** it shows "EmuToolBox" and a version equal to the installed package's version name

### Requirement: About shows the year of last update
The About screen SHALL show a "last updated" year: the calendar year of the newest source revision the installed build was made from. Two builds made from the same revision SHALL show the same year. If the build could not determine that revision's date, the year SHALL be the year the build was made.

#### Scenario: Year of the newest revision
- **WHEN** the installed build was made from a revision dated in 2026 and the user opens About
- **THEN** the screen shows 2026 as the year of last update

#### Scenario: Rebuilt later from the same revision
- **WHEN** a revision dated in 2026 is rebuilt in 2027 and the user opens About in that build
- **THEN** the screen still shows 2026

### Requirement: About shows build details
The About screen SHALL show the installed build's version code, the first seven characters of the source revision identifier it was built from, and whether it is a debug or release build. If the build could not determine the revision, the revision SHALL be shown as "unknown".

#### Scenario: Release build
- **WHEN** the user opens About in a release build with version code 26 made from revision "abc1234…"
- **THEN** the build details show version code 26, revision "abc1234" and "release"

#### Scenario: Revision unavailable
- **WHEN** the build was made where the source revision could not be read
- **THEN** the revision is shown as "unknown"

### Requirement: Copy build details
The About screen SHALL offer a Copy control that places one line of plain text on the clipboard. The line SHALL hold the app name, version name, version code, short revision, build type, Android version with its API level, and device manufacturer and model. On Android 12L and lower the app SHALL confirm the copy with a "Copied" message. On Android 13 and higher it SHALL rely on the system's own clipboard confirmation.

#### Scenario: Copy on a Pixel
- **WHEN** the user taps Copy in release build 0.2.4 (26) from revision "abc1234" on a Google Pixel 8a running Android 15
- **THEN** the clipboard holds "EmuToolBox 0.2.4 (26) · abc1234 · release · Android 15 (API 35) · Google Pixel 8a"

#### Scenario: Copy on Android 12
- **WHEN** the user taps Copy on an Android 12 device
- **THEN** a "Copied" message is shown

### Requirement: About project links
The About screen SHALL offer three links, each opening in the device browser when tapped:
- "Source code": https://github.com/yorchmur/EmuToolBox
- "Report an issue": https://github.com/yorchmur/EmuToolBox/issues
- "Releases": https://github.com/yorchmur/EmuToolBox/releases

If no browser can open a link, the app SHALL show the same "no browser" message the Details screen uses and stay on About.

#### Scenario: Open the issue tracker
- **WHEN** the user taps "Report an issue"
- **THEN** the browser opens https://github.com/yorchmur/EmuToolBox/issues

#### Scenario: No browser installed
- **WHEN** the user taps "Releases" and no app can open https links
- **THEN** the "no browser" message is shown and the About screen stays open

### Requirement: About lists the technologies used
The About screen SHALL list, by name only and without version numbers, the technologies the application is built with: Kotlin, Jetpack Compose, Material 3, Jetpack Navigation, Hilt, Room, Retrofit, OkHttp, Coil, kotlinx.serialization and Kotlin Coroutines.

#### Scenario: Technologies listed
- **WHEN** the user opens the About screen
- **THEN** each of the eleven technology names is shown, with no version numbers

### Requirement: About shows the application's licence
The About screen SHALL show the application's licence notice:
- "Copyright © 2026 yorchmur"
- that EmuToolBox is free software, licensed under the GNU General Public License version 3
- that it comes with no warranty, to the extent permitted by law
- that the full licence text can be read through the "Open-source licences" entry

#### Scenario: Licence notice shown
- **WHEN** the user scrolls to the licence section of About
- **THEN** the copyright line, the GPL-3.0 statement, the no-warranty statement and the "Open-source licences" entry are shown

### Requirement: Open-source licences screen
The About screen SHALL offer an "Open-source licences" entry that opens a Licences screen. After EmuToolBox's own entry, the Licences screen SHALL list every third-party library bundled in the installed build, each with its name and licence name. It SHALL show an entry's full licence text when the user selects it. The list and texts SHALL come from the build itself and SHALL NOT be fetched over the network.

#### Scenario: Apache-licensed library listed
- **WHEN** the user opens the Licences screen
- **THEN** OkHttp is listed with the Apache License 2.0

#### Scenario: Read a library licence
- **WHEN** the user selects a third-party library on the Licences screen
- **THEN** that library's full licence text is shown

### Requirement: EmuToolBox's own licence comes first
The first entry on the Licences screen SHALL be EmuToolBox, with the GNU General Public License v3.0. Its licence text SHALL be identical to the `LICENSE` file in the source revision the build was made from.

#### Scenario: EmuToolBox listed first
- **WHEN** the user opens the Licences screen
- **THEN** the first entry is EmuToolBox with the GNU General Public License v3.0

#### Scenario: Read the GPL text
- **WHEN** the user selects the EmuToolBox entry
- **THEN** the full GPL-3.0 text from the repository's `LICENSE` file is shown

### Requirement: Licences screen navigation
The Licences screen SHALL have a back arrow in its top bar, and Back or the arrow SHALL return to the About screen. The navigation drawer SHALL NOT open from the Licences screen.

#### Scenario: Back to About
- **WHEN** the user opens Licences from About and presses Back
- **THEN** the About screen is shown

#### Scenario: No drawer swipe
- **WHEN** the user swipes from the start edge on the Licences screen
- **THEN** the drawer does not open

### Requirement: About privacy summary
The About screen SHALL show a privacy summary that states:
- update checks, sign-in and RetroAchievements lookups contact only GitHub, Eden's git server and RetroAchievements
- downloads come from wherever each release's file is hosted
- the GitHub token and RetroAchievements Web API key are stored encrypted with keys held in the Android Keystore and are not included in backups
- the source list never leaves the device unless the user exports it

#### Scenario: Privacy summary shown
- **WHEN** the user scrolls to the privacy section of About
- **THEN** all four statements are shown

### Requirement: About disclaimer
The About screen SHALL state that EmuToolBox is not affiliated with or endorsed by Nintendo, RetroAchievements, or any emulator project, and that product names belong to their owners.

#### Scenario: Disclaimer shown
- **WHEN** the user scrolls to the end of About
- **THEN** the disclaimer is shown

### Requirement: About is read-only and offline
The About and Licences screens SHALL have no editable fields, and opening either SHALL make no network request. Links SHALL reach the network only through the browser, and only after the user taps them.

#### Scenario: Opened with no connection
- **WHEN** the device has no network connection and the user opens About and then Licences
- **THEN** both screens show all their content and no error message

### Requirement: About shows no account or credential data
The About screen, the Licences screen and the copied build details SHALL NOT include the GitHub OAuth client ID, any access token, the signed-in GitHub account's name, the RetroAchievements username, the RetroAchievements Web API key, or any other account or credential detail.

#### Scenario: Signed in
- **WHEN** the user is signed in to GitHub and RetroAchievements, opens About and taps Copy
- **THEN** no account name, username, token, Web API key or client ID appears on the screen or in the copied text

### Requirement: About content survives configuration changes
The About and Licences screens SHALL keep the same content across configuration changes such as rotation, and the screen being shown SHALL stay the current screen.

#### Scenario: Rotate on About
- **WHEN** the user is on the About screen and rotates the device
- **THEN** the About screen is still shown with the same version, year, build details and technologies

#### Scenario: Rotate on Licences
- **WHEN** the user is on the Licences screen and rotates the device
- **THEN** the Licences screen is still shown, and Back still returns to About

### Requirement: Settings hub options
The Settings screen SHALL be a first-level hub titled "Settings" showing exactly two options in this order: "Credentials" and "Sources". Each option SHALL be a clickable card with its title, a short static subtitle, and a trailing chevron icon. The first-level Settings screen SHALL NOT display account sign-in controls, source rows, or a top-bar overflow menu.

#### Scenario: First-level Settings shows Credentials and Sources
- **WHEN** the user opens Settings from the navigation drawer
- **THEN** the top bar shows "Settings" with the drawer icon and no overflow menu, and the screen shows a "Credentials" card above a "Sources" card, each with a static subtitle and trailing chevron

#### Scenario: Open Credentials from Settings
- **WHEN** the user taps the "Credentials" option on the Settings screen
- **THEN** the Credentials screen is shown

#### Scenario: Open Sources from Settings
- **WHEN** the user taps the "Sources" option on the Settings screen
- **THEN** the Sources screen is shown

### Requirement: Settings sub-screen navigation
The Credentials and Sources screens SHALL each show a back arrow in their top app bar, and pressing Back or tapping the back arrow SHALL return to the first-level Settings screen. The navigation drawer SHALL NOT open from either sub-screen. Pressing Back on the first-level Settings screen SHALL return to the Apps screen.

#### Scenario: Back from Credentials returns to Settings
- **WHEN** the user opens Credentials from Settings and presses Back or taps the top-bar back arrow
- **THEN** the first-level Settings screen is shown

#### Scenario: Back from Sources returns to Settings
- **WHEN** the user opens Sources from Settings and presses Back or taps the top-bar back arrow
- **THEN** the first-level Settings screen is shown

#### Scenario: No drawer swipe on Settings sub-screens
- **WHEN** the user swipes from the start edge on the Credentials screen or on the Sources screen
- **THEN** the navigation drawer does not open

#### Scenario: Back from Settings returns to Apps
- **WHEN** the user opens Settings from the drawer and presses Back
- **THEN** the Apps screen is shown

### Requirement: Settings screens survive configuration changes
The Settings hub, Credentials, and Sources screens SHALL remain the current screen across configuration changes such as rotation, and Back navigation SHALL keep returning through Settings to Apps.

#### Scenario: Rotate on Credentials
- **WHEN** the user is on the Credentials screen and rotates the device
- **THEN** the Credentials screen is still shown, and pressing Back still returns to the Settings screen

#### Scenario: Rotate on Sources
- **WHEN** the user is on the Sources screen and rotates the device
- **THEN** the Sources screen is still shown, and pressing Back still returns to the Settings screen

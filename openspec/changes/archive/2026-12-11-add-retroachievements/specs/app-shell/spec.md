# Spec Delta

## ADDED Requirements

### Requirement: Back from RetroAchievements returns to Apps
Pressing Back on the top-level RetroAchievements screen SHALL return to the Apps screen, whichever screen RetroAchievements was opened from.

#### Scenario: RetroAchievements opened from Settings
- **WHEN** the user goes Apps → Settings → RetroAchievements through the drawer and presses Back
- **THEN** the Apps screen is shown

## MODIFIED Requirements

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

### Requirement: About lists the technologies used
The About screen SHALL list, by name only and without version numbers, the technologies the application is built with: Kotlin, Jetpack Compose, Material 3, Jetpack Navigation, Hilt, Room, Retrofit, OkHttp, Coil, kotlinx.serialization and Kotlin Coroutines.

#### Scenario: Technologies listed
- **WHEN** the user opens the About screen
- **THEN** each of the eleven technology names is shown, with no version numbers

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

### Requirement: About shows no account or credential data
The About screen, the Licences screen and the copied build details SHALL NOT include the GitHub OAuth client ID, any access token, the signed-in GitHub account's name, the RetroAchievements username, the RetroAchievements Web API key, or any other account or credential detail.

#### Scenario: Signed in
- **WHEN** the user is signed in to GitHub and RetroAchievements, opens About and taps Copy
- **THEN** no account name, username, token, Web API key or client ID appears on the screen or in the copied text

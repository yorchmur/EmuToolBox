# Spec Delta

## ADDED Requirements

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

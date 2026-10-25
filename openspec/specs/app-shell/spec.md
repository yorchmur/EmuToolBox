# app-shell Specification

## Purpose

Defines the EmuToolBox application's identity, version, supported platform, and the drawer navigation that connects its Apps and Settings screens.

## Requirements

### Requirement: Application identity and version
The application SHALL be named "EmuToolBox" and SHALL report version name "0.0.1" for this initial release.

#### Scenario: Launcher label
- **WHEN** the app is installed on a device
- **THEN** the launcher shows it as "EmuToolBox"

#### Scenario: Reported version
- **WHEN** the installed package's version is inspected
- **THEN** its version name is "0.0.1"

### Requirement: Android 17 compatibility
The application SHALL install and run on devices running Android 17 and SHALL target the Android 17 API level. It SHALL also run on every Android version from Android 10 upward.

#### Scenario: Runs on Android 17
- **WHEN** the app is launched on an Android 17 device
- **THEN** it opens on the Apps screen without crashing or compatibility warnings

#### Scenario: Runs on the oldest supported version
- **WHEN** the app is launched on an Android 10 device
- **THEN** every screen and action described in these specs works

### Requirement: Drawer navigation
The application SHALL provide a navigation drawer with exactly two entries, "Apps" and "Settings". Selecting an entry SHALL show that screen and close the drawer. The drawer SHALL be reachable from both screens.

#### Scenario: Open the drawer
- **WHEN** the user taps the navigation icon or swipes from the start edge on the Apps or Settings screen
- **THEN** the drawer opens showing "Apps" and "Settings", with the current screen's entry highlighted

#### Scenario: Navigate to Settings
- **WHEN** the user selects "Settings" in the drawer
- **THEN** the drawer closes and the Settings screen is shown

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

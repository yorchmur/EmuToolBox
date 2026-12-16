# retroachievements-account Specification

## Purpose

Lets the user sign in to RetroAchievements from Settings using their username and Web API key so EmuToolBox can query retroachievements.org on their behalf while keeping the API key encrypted and isolated on the device.

## Requirements

### Requirement: RetroAchievements account section on Settings
The Credentials screen under Settings SHALL show a "RetroAchievements account" section below the "GitHub account" section. Signed out, it SHALL say the user is not signed in and show a "Sign in" button. Signed in, it SHALL show "Signed in as <username>" and a "Sign out" button.

#### Scenario: Signed out
- **WHEN** the user opens Settings → Credentials without having saved RetroAchievements credentials
- **THEN** the RetroAchievements account section says the user is not signed in and shows a "Sign in" button

#### Scenario: Signed in
- **WHEN** the user opens Settings → Credentials after signing in as "RetroPlayer"
- **THEN** the section shows "Signed in as RetroPlayer" and a "Sign out" button

### Requirement: Sign in with username and Web API key
Tapping "Sign in" in the RetroAchievements account section SHALL open a dialog with a "Username" field, a "Web API key" field, a "Sign in" button and a "Cancel" button. The "Web API key" field SHALL mask entered characters by default with an option to show or hide them. The dialog SHALL note that the key can be found in the user's RetroAchievements account settings.

#### Scenario: Open the sign-in dialog
- **WHEN** the user taps "Sign in" in the RetroAchievements account section
- **THEN** a dialog opens showing empty "Username" and masked "Web API key" fields, a hint on where to find the Web API key, a disabled "Sign in" button and an enabled "Cancel" button

#### Scenario: Both fields required
- **WHEN** only "Username" or only "Web API key" contains non-whitespace text
- **THEN** the dialog's "Sign in" button remains disabled

#### Scenario: Cancel closes without saving
- **WHEN** the user enters credentials in the dialog and taps "Cancel"
- **THEN** the dialog closes without verifying or saving credentials, and the user stays signed out

### Requirement: Credentials are validated before saving
Submitting the RetroAchievements sign-in dialog SHALL trim leading and trailing whitespace from both fields and validate them against `retroachievements.org` before saving. While validation is running, the dialog SHALL show progress and disable repeated submission. When accepted, the dialog SHALL close and Settings SHALL show "Signed in as <username>".

#### Scenario: Valid credentials accepted
- **WHEN** the user enters a valid RetroAchievements username and Web API key and submits the dialog
- **THEN** the app verifies them against `retroachievements.org`, saves them, closes the dialog, and shows "Signed in as <username>" on Settings

#### Scenario: Invalid credentials rejected
- **WHEN** the user submits a username or Web API key rejected by `retroachievements.org` with HTTP 401 or 403, or for an unknown user
- **THEN** nothing is saved, the dialog stays open with the typed values intact, and an error says the username or Web API key is invalid

#### Scenario: Validation while offline
- **WHEN** the user submits credentials with no network connection
- **THEN** nothing is saved, the dialog stays open, and an error says there is no network connection

#### Scenario: Device cannot store credentials securely
- **WHEN** validation succeeds but the device fails to encrypt and persist the Web API key
- **THEN** the dialog stays open, the user stays signed out, and an error explains the credentials could not be stored securely

### Requirement: Sign out
Tapping "Sign out" in the RetroAchievements account section SHALL immediately delete the stored username and Web API key from the device and show the signed-out state.

#### Scenario: Sign out forgets credentials
- **WHEN** a signed-in user taps "Sign out" in the RetroAchievements account section
- **THEN** the stored username and Web API key are deleted and the section shows the signed-out state

### Requirement: Rejected API key signs the user out
When `retroachievements.org` rejects an authenticated API request with HTTP 401, the app SHALL forget the stored RetroAchievements credentials, transition to the signed-out state, and inform the user that their RetroAchievements credentials are no longer valid.

#### Scenario: Key regenerated on RetroAchievements
- **WHEN** the user regenerated their Web API key on `retroachievements.org` and then triggers a RetroAchievements request in EmuToolBox
- **THEN** the stored credentials are cleared, the app treats the user as signed out, and prompts them to sign in again in Settings

### Requirement: RetroAchievements API key kept private
The RetroAchievements Web API key SHALL be stored encrypted with a key held in the Android Keystore, SHALL NOT be included in backups, and SHALL survive app restarts. If the stored key cannot be decrypted, the app SHALL delete it and show the user as signed out.

#### Scenario: Restart preserves sign-in
- **WHEN** a signed-in user closes and reopens EmuToolBox
- **THEN** the user is still signed in to RetroAchievements

#### Scenario: Unreadable key is discarded
- **WHEN** the stored Web API key cannot be decrypted on load
- **THEN** the stored RetroAchievements credentials are deleted and Settings shows the user as signed out

### Requirement: RetroAchievements credentials host isolation and cache safety
The RetroAchievements username and Web API key SHALL be sent only over HTTPS to `retroachievements.org`, and NEVER to `api.github.com`, `git.eden-emu.dev`, `media.retroachievements.org`, or any other host. Requests carrying the Web API key SHALL NOT be written to an on-disk HTTP cache, and error messages shown to the user SHALL NEVER contain the Web API key.

#### Scenario: Credentials never leave retroachievements.org
- **WHEN** the user is signed in to both GitHub and RetroAchievements and performs a RetroAchievements lookup and an Apps refresh
- **THEN** the RetroAchievements API key is sent only to `retroachievements.org`, and the GitHub token is sent only to `api.github.com`

#### Scenario: API key is never written to HTTP cache
- **WHEN** the app sends an authenticated request to `retroachievements.org`
- **THEN** no HTTP cache file on disk records the request URL or Web API key

#### Scenario: Error hides API key
- **WHEN** a RetroAchievements request fails with a network or HTTP error
- **THEN** no message shown on screen includes the Web API key

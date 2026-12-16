# github-account Specification

## Purpose

Lets the user optionally sign in to GitHub from Settings with a device code, so update checks use their account's higher rate limit, while keeping the token private on the device and falling back to anonymous checks when signed out.

## Requirements

### Requirement: GitHub account section on Settings
The Credentials screen under Settings SHALL show a "GitHub account" section above the "RetroAchievements account" section. Signed out, it SHALL say the user is not signed in and that GitHub allows 60 checks an hour, and show a "Sign in" button. Signed in, it SHALL show "Signed in as <login>", or "Signed in to GitHub" when the login is unknown, and a "Sign out" button. When the build has no GitHub client ID, it SHALL say sign-in is not set up in this build and show no button.

#### Scenario: Signed out
- **WHEN** the user opens Settings → Credentials without having signed in
- **THEN** the GitHub account section says the user is not signed in and shows a "Sign in" button

#### Scenario: Signed in
- **WHEN** the user opens Settings → Credentials after signing in as "octocat"
- **THEN** the section shows "Signed in as octocat" and a "Sign out" button

#### Scenario: Sign-in not set up
- **WHEN** the app was built without a GitHub client ID and the user opens Settings → Credentials
- **THEN** the section says sign-in is not set up in this build and shows neither button

### Requirement: Sign in with a device code
Tapping "Sign in" SHALL request a device code from GitHub and open a dialog showing the code and a button that copies the code and opens GitHub's verification page in the browser. While the dialog is open the app SHALL wait for the user to approve the code on GitHub, following GitHub's polling interval. When GitHub issues a token, the dialog SHALL close and the section SHALL show the user as signed in. The token SHALL be requested with no scopes. The app SHALL never ask for a GitHub password.

#### Scenario: Show the code
- **WHEN** the user taps "Sign in" and GitHub returns the code "WDJB-MJHT"
- **THEN** a dialog shows "WDJB-MJHT", a "Copy code and open GitHub" button and a "Cancel" button

#### Scenario: Copy and open
- **WHEN** the user taps "Copy code and open GitHub"
- **THEN** the code is copied to the clipboard and the verification page opens in the browser

#### Scenario: Approved
- **WHEN** the user approves the code on GitHub
- **THEN** the dialog closes and the section shows "Signed in as <login>"

#### Scenario: Slow down
- **WHEN** GitHub answers a poll with "slow_down"
- **THEN** the app waits longer between later polls, using the interval GitHub gives

### Requirement: Sign-in failures
The dialog SHALL show a reason and offer "Try again" and "Close" when sign-in fails. Reasons SHALL distinguish at least: the code expired, the user cancelled on GitHub, no network, and sign-in turned off for this app. "Cancel" SHALL stop waiting and close the dialog without signing in. A short network drop while waiting for approval SHALL NOT end the sign-in.

#### Scenario: Code expired
- **WHEN** the user does not approve the code before it expires
- **THEN** the dialog says the code expired and offers "Try again" and "Close"

#### Scenario: Denied on GitHub
- **WHEN** the user cancels the authorization on GitHub
- **THEN** the dialog says sign-in was cancelled on GitHub

#### Scenario: Offline
- **WHEN** the user taps "Sign in" with no network
- **THEN** the dialog says there is no network connection

#### Scenario: Cancel
- **WHEN** the user taps "Cancel" while the code is shown
- **THEN** the dialog closes, the app stops polling GitHub, and the user stays signed out

### Requirement: Signed-in checks use the account
While signed in, every GitHub API request made by Refresh SHALL carry the user's token, so GitHub's authenticated limit applies. The token SHALL be sent only to the GitHub API host, and never to git.eden-emu.dev or any other host. Signed out, requests SHALL carry no token. Requests to git.eden-emu.dev SHALL carry no credentials at all, whether the user is signed in to GitHub or not.

#### Scenario: Authenticated refresh
- **WHEN** the user is signed in and taps "Refresh"
- **THEN** each GitHub release lookup is sent to `api.github.com` with the user's token

#### Scenario: Anonymous refresh
- **WHEN** the user is signed out and taps "Refresh"
- **THEN** the release lookups are sent without a token

#### Scenario: Eden lookups never carry the token
- **WHEN** the user is signed in to GitHub and taps "Refresh" with a git.eden-emu.dev source saved
- **THEN** the lookup sent to git.eden-emu.dev has no `Authorization` header

#### Scenario: Sign-in state does not affect Eden checks
- **WHEN** the user signs in or out of GitHub and then taps "Refresh"
- **THEN** git.eden-emu.dev sources are checked the same way and show the same results

### Requirement: Sign out
Tapping "Sign out" SHALL forget the token and login on the device immediately, and later checks SHALL be anonymous.

#### Scenario: Sign out
- **WHEN** a signed-in user taps "Sign out"
- **THEN** the section shows the signed-out state and the next Refresh sends no token

### Requirement: Rejected token signs the user out
When GitHub rejects the token with `401`, the app SHALL forget it, show the user as signed out, and retry that request once without a token.

#### Scenario: Token revoked on GitHub
- **WHEN** the user revoked EmuToolBox's access on GitHub and taps "Refresh"
- **THEN** the checks complete anonymously and Settings shows the user as signed out

### Requirement: Token kept private
The token SHALL be stored encrypted with a key held in the Android Keystore, SHALL NOT be included in backups, and SHALL survive app restarts. If it cannot be decrypted, the app SHALL discard it and show the user as signed out.

#### Scenario: Restart
- **WHEN** a signed-in user closes and reopens the app
- **THEN** the user is still signed in

#### Scenario: Unreadable token
- **WHEN** the stored token cannot be decrypted
- **THEN** it is deleted and Settings shows the user as signed out

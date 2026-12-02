# Spec Delta

## MODIFIED Requirements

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

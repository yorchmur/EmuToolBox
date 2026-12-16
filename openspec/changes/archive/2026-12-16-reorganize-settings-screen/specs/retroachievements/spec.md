# Spec Delta

## MODIFIED Requirements

### Requirement: RetroAchievements screen requires sign-in
When opened while signed out, the RetroAchievements screen SHALL explain that sign-in with a username and Web API key in Settings is required, offer an "Open Settings" button, and make no network request. Tapping "Open Settings" from the signed-out screen or an invalid-credentials error SHALL open Settings → Credentials with Settings beneath it on the back stack.

#### Scenario: Signed out empty state
- **WHEN** the user opens RetroAchievements without saved RetroAchievements credentials
- **THEN** the screen explains that sign-in is required, shows an "Open Settings" button, and makes no network request

#### Scenario: Open Settings from empty state
- **WHEN** the user taps "Open Settings" on the signed-out RetroAchievements screen
- **THEN** the Credentials screen under Settings is shown, pressing Back opens the first-level Settings screen, and pressing Back again returns to Apps

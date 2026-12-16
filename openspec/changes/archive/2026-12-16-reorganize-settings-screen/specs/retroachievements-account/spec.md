# Spec Delta

## MODIFIED Requirements

### Requirement: RetroAchievements account section on Settings
The Credentials screen under Settings SHALL show a "RetroAchievements account" section below the "GitHub account" section. Signed out, it SHALL say the user is not signed in and show a "Sign in" button. Signed in, it SHALL show "Signed in as <username>" and a "Sign out" button.

#### Scenario: Signed out
- **WHEN** the user opens Settings → Credentials without having saved RetroAchievements credentials
- **THEN** the RetroAchievements account section says the user is not signed in and shows a "Sign in" button

#### Scenario: Signed in
- **WHEN** the user opens Settings → Credentials after signing in as "RetroPlayer"
- **THEN** the section shows "Signed in as RetroPlayer" and a "Sign out" button

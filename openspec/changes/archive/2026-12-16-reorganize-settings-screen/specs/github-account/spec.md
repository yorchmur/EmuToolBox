# Spec Delta

## MODIFIED Requirements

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

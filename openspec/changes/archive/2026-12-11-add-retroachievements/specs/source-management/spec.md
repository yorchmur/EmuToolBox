# Spec Delta

## MODIFIED Requirements

### Requirement: Settings overflow menu
The Settings top app bar SHALL show an overflow menu button labelled for accessibility as "More options". Opening it SHALL show two items, "Export sources" and "Import sources". The GitHub account section, the RetroAchievements account section, the "Add" button and the source list SHALL stay unchanged.

#### Scenario: Open the menu
- **WHEN** the user taps the overflow menu button on Settings
- **THEN** a menu opens with "Export sources" and "Import sources"

#### Scenario: Dismiss the menu
- **WHEN** the menu is open and the user taps outside it or presses back
- **THEN** the menu closes and nothing else changes

### Requirement: Export holds only source settings
The exported file SHALL hold only the fields named in the sources file format. It SHALL NOT include release information (latest release, previous version, assets, failure reason, pending download), the sources' internal ids or creation times, anything from the GitHub account (access token or signed-in login), or anything from the RetroAchievements account or local RetroAchievements data (username, Web API key, favorites or cached game lists).

#### Scenario: Signed-in export
- **WHEN** the user is signed in to GitHub and RetroAchievements and exports a source that has a completed download
- **THEN** the file contains no GitHub token, no GitHub login, no RetroAchievements username or Web API key, no previous version and no release tag

# Spec Delta

## MODIFIED Requirements

### Requirement: Empty state
When there are no panels, the Apps screen SHALL show a message telling the user to add a source in Settings and an "Open Settings" button. Tapping "Open Settings" SHALL open the Settings → Sources screen with the first-level Settings screen beneath it on the back stack, so pressing Back returns to Settings and pressing Back again returns to Apps.

#### Scenario: No sources
- **WHEN** the Apps screen has no panels
- **THEN** it shows a message directing the user to Settings to add a source and an "Open Settings" button

#### Scenario: Open Settings from empty state jumps to Sources
- **WHEN** the user taps "Open Settings" on the empty Apps screen
- **THEN** the Sources screen under Settings is shown, pressing Back opens the first-level Settings screen, and pressing Back again returns to Apps

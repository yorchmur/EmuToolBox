# Spec Delta

## MODIFIED Requirements

### Requirement: Apps screen layout
The Apps screen SHALL show, at the top, a filter button, then a "Refresh" button to its right, then an update counter at the top right, and one panel per tracked repository below them. A gap of at least 8dp SHALL separate the Refresh button from the update counter, whether the updates filter is on or off.

#### Scenario: Screen elements
- **WHEN** the user opens the Apps screen with three tracked repositories
- **THEN** the filter button, the Refresh button and the counter are at the top in that order from left to right, and three panels are listed below

#### Scenario: Gap before the counter
- **WHEN** the user opens the Apps screen with the updates filter off
- **THEN** the counter's left edge is at least 8dp right of the Refresh button's right edge

#### Scenario: Gap before the active counter
- **WHEN** the updates filter is on and the counter shows its active style
- **THEN** the counter's left edge, including its ring, is at least 8dp right of the Refresh button's right edge

#### Scenario: Title fits at narrow width
- **WHEN** the Apps screen is shown at 320dp width, with the updates filter off or on
- **THEN** the "Apps" title stays on one line

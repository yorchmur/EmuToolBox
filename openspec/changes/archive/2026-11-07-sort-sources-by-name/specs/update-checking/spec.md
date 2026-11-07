# Spec Delta

## ADDED Requirements

### Requirement: Panels sorted by name
The Apps screen SHALL list its panels alphabetically by their source's Name, ignoring letter case. Panels whose Names are equal ignoring case SHALL be listed in the order their sources were added. This order is the panels' usual order, which the tag filter and the updates filter keep. A panel SHALL move to its new place when its source is renamed.

#### Scenario: Sorted by Name
- **WHEN** sources named "PPSSPP", "Azahar" and "Dolphin" were added in that order and have panels
- **THEN** the Apps screen lists the panels "Azahar", "Dolphin" and "PPSSPP", in that order

#### Scenario: Letter case ignored
- **WHEN** panels exist for sources named "dolphin", "Citra" and "Eden"
- **THEN** the panels are listed as "Citra", "dolphin" and "Eden"

#### Scenario: Equal names keep add order
- **WHEN** panels exist for two sources named "Turnip" and "turnip", added in that order
- **THEN** the "Turnip" panel is listed directly above the "turnip" panel

#### Scenario: Filters keep the order
- **WHEN** panels "Azahar", "Dolphin" and "PPSSPP" are tagged "Nintendo", "Nintendo" and "Sony", and the user chooses "Nintendo"
- **THEN** the panels "Azahar" and "Dolphin" are listed, in that order

#### Scenario: Renamed source moves its panel
- **WHEN** panels "Azahar", "Dolphin" and "PPSSPP" exist and the user renames "Azahar" to "RetroArch" in Settings, then returns to Apps
- **THEN** the panels are listed as "Dolphin", "PPSSPP" and "RetroArch", without tapping "Refresh"

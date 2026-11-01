# Spec Delta

## ADDED Requirements

### Requirement: Updates-only filter
Tapping the update counter SHALL turn on the updates filter, which shows only the panels marked "update available", in their usual order. Tapping the counter again SHALL turn the filter off and show the panels again. The counter SHALL be tappable at any count, including 0.

#### Scenario: Turn on
- **WHEN** four panels exist, two marked update available, and the user taps the counter
- **THEN** only those two panels are listed

#### Scenario: Turn off
- **WHEN** the updates filter is on and the user taps the counter
- **THEN** every panel allowed by the tag filter is listed again

#### Scenario: Not-checked and up-to-date panels hidden
- **WHEN** the updates filter is on
- **THEN** panels showing "up to date" or "not checked" are not listed

### Requirement: Updates filter is independent of the tag filter
The updates filter and the tag filter SHALL keep separate state. When both are on, only panels that have the selected tag and are marked "update available" SHALL be shown. Choosing a tag or "All" SHALL NOT change the updates filter, and toggling the updates filter SHALL NOT change the selected tag.

#### Scenario: Both filters on
- **WHEN** "Sony" is selected, the updates filter is on, and of three "Sony" panels one has an update
- **THEN** only that one panel is listed

#### Scenario: All keeps the updates filter
- **WHEN** the updates filter is on and the user chooses "All" in the tag menu
- **THEN** every panel with an update is listed and the counter still shows its active style

#### Scenario: Counter keeps the tag
- **WHEN** "Sony" is selected and the user turns the updates filter off
- **THEN** "Sony" is still selected and only "Sony" panels are listed

### Requirement: Updates filter at zero
When the updates filter is on and no shown panel has an update, the filter SHALL stay on and the Apps screen SHALL show the no-match message until the user turns the filter off.

#### Scenario: Last update downloaded
- **WHEN** the updates filter is on, one panel has an update, and its download completes
- **THEN** the counter shows 0 in its active style and the screen shows the no-match message

### Requirement: Updates filter lifetime
The updates filter SHALL be kept across configuration changes such as rotation or theme change. A fresh launch of the app SHALL start with the updates filter off.

#### Scenario: Rotate with the filter on
- **WHEN** the updates filter is on and the user rotates the device
- **THEN** the filter is still on and the same panels are listed

#### Scenario: Relaunch
- **WHEN** the updates filter is on, the user closes the app and launches it again from the launcher
- **THEN** the Apps screen shows every panel and the counter is not in its active style

### Requirement: Counter announced as a toggle
The counter SHALL be exposed to accessibility services as a toggle whose state is on while the updates filter is on. Its description SHALL still state the number of updates available.

#### Scenario: Screen reader
- **WHEN** a screen reader focuses the counter showing 2 with the filter off
- **THEN** it announces "2 updates available" and that the toggle is off

#### Scenario: State after tap
- **WHEN** the user taps the counter
- **THEN** the counter's toggle state is reported as on

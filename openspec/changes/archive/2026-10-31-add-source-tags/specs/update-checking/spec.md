# Spec Delta

## ADDED Requirements

### Requirement: Tag filter menu
Tapping the filter button SHALL open a drop-down. Its first entry SHALL be "All", followed by every distinct tag of the panels on the Apps screen, listed once ignoring letter case and sorted alphabetically ignoring case. The current choice SHALL be marked in the drop-down. With no tags on any panel, the drop-down SHALL show only "All".

#### Scenario: Tags listed
- **WHEN** the panels' sources have tags "Sony", "psp" and "Nintendo, sony"
- **THEN** the drop-down shows "All", "Nintendo", "psp" and "Sony", with "All" marked when no tag is selected

#### Scenario: No tags anywhere
- **WHEN** no panel's source has tags and the user taps the filter button
- **THEN** the drop-down shows only "All"

#### Scenario: Source without a panel
- **WHEN** a source with tag "Sega" was added in Settings but Refresh has not created its panel yet
- **THEN** "Sega" is not listed in the drop-down

### Requirement: Filter by a tag
Choosing a tag SHALL close the drop-down and show only the panels whose source has that tag, matching ignoring letter case, in their usual order. Choosing "All" SHALL remove the tag filter and show every panel.

#### Scenario: Choose a tag
- **WHEN** three panels exist, two tagged "Sony", and the user chooses "Sony"
- **THEN** only the two "Sony" panels are listed

#### Scenario: Choose All
- **WHEN** a tag is selected and the user chooses "All"
- **THEN** every panel is listed again

### Requirement: Active tag filter is visible
While a tag is selected, the filter button SHALL show its active style and a line above the panels SHALL name the selected tag. The filter button's accessibility label SHALL say which tag is applied. With "All" chosen, neither SHALL appear.

#### Scenario: Tag selected
- **WHEN** the user chooses "Sony"
- **THEN** the filter button shows its active style, the line "Tag: Sony" is shown above the panels, and the button is announced as filtered by "Sony"

### Requirement: Selected tag disappears
If the selected tag no longer belongs to any panel, the filter SHALL fall back to "All".

#### Scenario: Last tagged source deleted
- **WHEN** "Sega" is selected and the user deletes the only source tagged "Sega"
- **THEN** the Apps screen shows every remaining panel with no tag selected

#### Scenario: Tag edited away
- **WHEN** "Sega" is selected and the user removes "Sega" from the only source that had it
- **THEN** the Apps screen shows every panel with no tag selected

### Requirement: No matching apps
When panels exist but none passes the active filter, the Apps screen SHALL show a message saying no apps match the filter, instead of the message directing the user to Settings.

#### Scenario: Filter hides everything
- **WHEN** panels exist and the active filter leaves none of them shown
- **THEN** the screen shows the no-match message and no "Open Settings" button

### Requirement: Tag filter lifetime
The selected tag SHALL be kept across configuration changes such as rotation or theme change. A fresh launch of the app SHALL start with "All".

#### Scenario: Rotate with a tag selected
- **WHEN** "Sony" is selected and the user rotates the device
- **THEN** "Sony" is still selected and the same panels are listed

#### Scenario: Relaunch
- **WHEN** "Sony" is selected, the user closes the app and launches it again from the launcher
- **THEN** the Apps screen shows every panel with "All" chosen

## MODIFIED Requirements

### Requirement: Apps screen layout
The Apps screen SHALL show, at the top, a filter button, then a "Refresh" button to its right, then an update counter at the top right, and one panel per tracked repository below them.

#### Scenario: Screen elements
- **WHEN** the user opens the Apps screen with three tracked repositories
- **THEN** the filter button, the Refresh button and the counter are at the top in that order from left to right, and three panels are listed below

### Requirement: Update counter
The counter SHALL show how many of the panels currently shown are marked "update available", including 0, and SHALL update whenever a panel's state or the tag filter changes. With "All" chosen, it counts every panel.

#### Scenario: Count after refresh
- **WHEN** a refresh finishes with two of four panels marked update available
- **THEN** the counter shows 2

#### Scenario: Count drops after download
- **WHEN** the user downloads the new version for one of those two panels
- **THEN** the counter shows 1

#### Scenario: Count follows the tag filter
- **WHEN** two panels have updates, only one of them is tagged "Sony", and the user chooses "Sony"
- **THEN** the counter shows 1

# Spec Delta

## MODIFIED Requirements

### Requirement: Settings source list
The Settings screen SHALL show an "Add" button and a list of all saved sources in two columns, "Name" and "Source", sorted alphabetically by Name ignoring letter case. Sources whose Names are equal ignoring case SHALL be listed in the order they were added. Values too long for their column SHALL be truncated with an ellipsis rather than wrapping or overflowing.

#### Scenario: List shows saved sources
- **WHEN** the user opens Settings with two saved sources
- **THEN** both appear as rows under the "Name" and "Source" column headers

#### Scenario: Sorted by Name
- **WHEN** sources named "PPSSPP", "Azahar" and "Dolphin" were added in that order and the user opens Settings
- **THEN** the rows are "Azahar", "Dolphin" and "PPSSPP", in that order

#### Scenario: Letter case ignored
- **WHEN** sources named "dolphin", "Citra" and "Eden" are saved
- **THEN** the rows are "Citra", "dolphin" and "Eden", in that order

#### Scenario: Equal names keep add order
- **WHEN** a source named "Turnip" for one repository is added, then a source named "turnip" for another repository
- **THEN** the first-added "Turnip" is listed directly above "turnip"

#### Scenario: New source takes its alphabetical place
- **WHEN** Settings lists "Azahar" and "PPSSPP" and the user adds a source named "Dolphin"
- **THEN** "Dolphin" is listed between "Azahar" and "PPSSPP"

#### Scenario: Long source URL
- **WHEN** a source URL is wider than its column
- **THEN** it is shown on one line ending in an ellipsis

#### Scenario: No sources yet
- **WHEN** the user opens Settings with no saved sources
- **THEN** the column headers and the "Add" button are shown with an empty-list message

### Requirement: Accept saves the edit in place
When the input is valid, "Accept" SHALL save the trimmed Name, normalised Source, normalised Tags and the "Include pre-releases" setting to the edited source, close the edit screen, and show the updated row in Settings at its alphabetical position for the saved Name.

#### Scenario: Edited row keeps its position
- **WHEN** "Azahar", "Dolphin" and "PPSSPP" are saved and the user edits "Dolphin"'s Source and Tags without changing its Name, then taps "Accept"
- **THEN** Settings still shows "Dolphin" in the second row

#### Scenario: Renamed row moves
- **WHEN** "Azahar", "Dolphin" and "PPSSPP" are saved and the user renames "Azahar" to "RetroArch" and taps "Accept"
- **THEN** Settings lists "Dolphin", "PPSSPP" and "RetroArch", in that order

#### Scenario: Name shown elsewhere
- **WHEN** the user renames "PPSSPP" to "PPSSPP Gold"
- **THEN** its Apps panel and its Details screen title show "PPSSPP Gold"

#### Scenario: Clear all tags
- **WHEN** the user empties the Tags field of a source with tags and taps "Accept"
- **THEN** the source is saved with no tags and its Settings row shows no tags line

#### Scenario: Turn pre-releases on
- **WHEN** the user turns on "Include pre-releases" for a saved source and taps "Accept"
- **THEN** the source is saved with pre-releases included

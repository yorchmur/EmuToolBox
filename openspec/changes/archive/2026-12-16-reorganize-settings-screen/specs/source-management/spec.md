# Spec Delta

## MODIFIED Requirements

### Requirement: Settings source list
The Sources screen under Settings SHALL show an "Add" button and a list of all saved sources in two columns, "Name" and "Source", sorted alphabetically by Name ignoring letter case. Sources whose Names are equal ignoring case SHALL be listed in the order they were added. Values too long for their column SHALL be truncated with an ellipsis rather than wrapping or overflowing.

#### Scenario: List shows saved sources
- **WHEN** the user opens Settings → Sources with two saved sources
- **THEN** both appear as rows under the "Name" and "Source" column headers

#### Scenario: Sorted by Name
- **WHEN** sources named "PPSSPP", "Azahar" and "Dolphin" were added in that order and the user opens Settings → Sources
- **THEN** the rows are "Azahar", "Dolphin" and "PPSSPP", in that order

#### Scenario: Letter case ignored
- **WHEN** sources named "dolphin", "Citra" and "Eden" are saved
- **THEN** the rows are "Citra", "dolphin" and "Eden", in that order

#### Scenario: Equal names keep add order
- **WHEN** a source named "Turnip" for one repository is added, then a source named "turnip" for another repository
- **THEN** the first-added "Turnip" is listed directly above "turnip"

#### Scenario: New source takes its alphabetical place
- **WHEN** Settings → Sources lists "Azahar" and "PPSSPP" and the user adds a source named "Dolphin"
- **THEN** "Dolphin" is listed between "Azahar" and "PPSSPP"

#### Scenario: Long source URL
- **WHEN** a source URL is wider than its column
- **THEN** it is shown on one line ending in an ellipsis

#### Scenario: No sources yet
- **WHEN** the user opens Settings → Sources with no saved sources
- **THEN** the column headers and the "Add" button are shown with an empty-list message

### Requirement: Cancel closes without saving
"Cancel" SHALL close the add screen and return to the Sources screen without changing the source list. System back SHALL behave the same way.

#### Scenario: Cancel after typing
- **WHEN** the user fills both fields and taps "Cancel"
- **THEN** the Sources screen is shown and the list is unchanged

### Requirement: Accept saves and closes
When the input is valid, "Accept" SHALL save the trimmed Name, normalised Source, normalised Tags and the "Include pre-releases" setting, close the add screen, and show the new row in the Sources screen list.

#### Scenario: Successful add
- **WHEN** the user enters a valid, new source and taps "Accept"
- **THEN** the Sources screen is shown with the new row listed

#### Scenario: Add with pre-releases on
- **WHEN** the user turns on "Include pre-releases", enters a valid, new source and taps "Accept"
- **THEN** the source is saved with pre-releases included, and the switch is shown on when the source is opened for editing

### Requirement: Cancel closes the edit screen without saving
"Cancel" and system back on the edit screen SHALL close it and return to the Sources screen without changing the source.

#### Scenario: Cancel after editing
- **WHEN** the user changes both fields on the edit screen and taps "Cancel"
- **THEN** the Sources screen is shown and the source keeps its saved Name and Source

### Requirement: Accept saves the edit in place
When the input is valid, "Accept" SHALL save the trimmed Name, normalised Source, normalised Tags and the "Include pre-releases" setting to the edited source, close the edit screen, and show the updated row on the Sources screen at its alphabetical position for the saved Name.

#### Scenario: Edited row keeps its position
- **WHEN** "Azahar", "Dolphin" and "PPSSPP" are saved and the user edits "Dolphin"'s Source and Tags without changing its Name, then taps "Accept"
- **THEN** the Sources screen still shows "Dolphin" in the second row

#### Scenario: Renamed row moves
- **WHEN** "Azahar", "Dolphin" and "PPSSPP" are saved and the user renames "Azahar" to "RetroArch" and taps "Accept"
- **THEN** the Sources screen lists "Dolphin", "PPSSPP" and "RetroArch", in that order

#### Scenario: Name shown elsewhere
- **WHEN** the user renames "PPSSPP" to "PPSSPP Gold"
- **THEN** its Apps panel and its Details screen title show "PPSSPP Gold"

#### Scenario: Clear all tags
- **WHEN** the user empties the Tags field of a source with tags and taps "Accept"
- **THEN** the source is saved with no tags and its Sources row shows no tags line

#### Scenario: Turn pre-releases on
- **WHEN** the user turns on "Include pre-releases" for a saved source and taps "Accept"
- **THEN** the source is saved with pre-releases included

### Requirement: Edited source no longer exists
If the source being edited has been deleted, the edit screen SHALL close without saving anything and return to the Sources screen.

#### Scenario: Source deleted before save
- **WHEN** the source being edited no longer exists and the user taps "Accept"
- **THEN** the edit screen closes, no source is created, and the Sources screen is shown

### Requirement: Settings overflow menu
The Sources screen top app bar SHALL show an overflow menu button labelled for accessibility as "More options". Opening it SHALL show two items, "Export sources" and "Import sources". The "Add" button and the source list SHALL stay unchanged, and the first-level Settings top app bar SHALL NOT show this overflow menu.

#### Scenario: Open the menu
- **WHEN** the user taps the overflow menu button on the Sources screen
- **THEN** a menu opens with "Export sources" and "Import sources"

#### Scenario: Dismiss the menu
- **WHEN** the menu is open and the user taps outside it or presses back
- **THEN** the menu closes and nothing else changes

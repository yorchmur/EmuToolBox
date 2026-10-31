# Spec Delta

## ADDED Requirements

### Requirement: Optional tags field
The add and edit screens SHALL show an optional "Tags" text field below "Source". It SHALL explain that tags are separated by commas. An empty Tags field SHALL be allowed, and the Tags value SHALL NOT affect whether "Accept" is enabled.

#### Scenario: Save without tags
- **WHEN** the user fills Name and Source with valid values, leaves Tags empty, and taps "Accept"
- **THEN** the source is saved with no tags

#### Scenario: Tags alone do not enable Accept
- **WHEN** Tags has text and Name is empty
- **THEN** "Accept" is disabled

### Requirement: Tag normalisation
On save, the Tags value SHALL be split on commas. Each tag SHALL be trimmed, empty entries SHALL be dropped, and later duplicates SHALL be dropped, ignoring letter case, keeping the first spelling. Tags SHALL keep the order the user typed.

#### Scenario: Messy input
- **WHEN** the user saves Tags " Sony , ,PSP,sony, Handheld "
- **THEN** the source's tags are "Sony", "PSP" and "Handheld", in that order

#### Scenario: Only commas and spaces
- **WHEN** the user saves Tags " , , "
- **THEN** the source is saved with no tags

### Requirement: Tag limits
A source SHALL have at most 20 tags, each at most 30 characters long after trimming. When the normalised input exceeds either limit, "Accept" SHALL save nothing, the screen SHALL stay open, and the Tags field SHALL show an inline error stating the limits.

#### Scenario: Too many tags
- **WHEN** the user enters 21 distinct tags and taps "Accept"
- **THEN** nothing is saved and the Tags field shows the limits error

#### Scenario: Tag too long
- **WHEN** one tag is 31 characters long and the user taps "Accept"
- **THEN** nothing is saved and the Tags field shows the limits error

#### Scenario: Error clears on typing
- **WHEN** the Tags field shows the limits error and the user changes the Tags text
- **THEN** the error is removed

### Requirement: Tags shown in the Settings list
Each Settings row with tags SHALL show them on one line under the Name, separated by ", ", in a smaller style than the Name, truncated with an ellipsis when too long. A row without tags SHALL show no tags line. The list SHALL keep its two columns, "Name" and "Source".

#### Scenario: Row with tags
- **WHEN** the "PPSSPP" source has tags "Sony" and "PSP"
- **THEN** its row shows "PPSSPP" with "Sony, PSP" on a second line beneath it

#### Scenario: Long tag list
- **WHEN** a row's tags are wider than the Name column
- **THEN** the tags line stays on one line ending in an ellipsis

### Requirement: Sources survive the upgrade
Updating the app from a version without tags SHALL keep every saved source, its order and all its release information. Each existing source SHALL start with no tags.

#### Scenario: Upgrade with saved sources
- **WHEN** a device with three saved sources, one with a completed download, installs the version with tags
- **THEN** Settings lists the same three sources in the same order with no tags, and the Apps panels show the same versions and signs as before

## MODIFIED Requirements

### Requirement: Add a new source screen
Tapping "Add" SHALL open a screen titled "Add a new source" with three text fields, "Name", "Source" and "Tags", and two buttons, "Accept" and "Cancel".

#### Scenario: Open the add screen
- **WHEN** the user taps "Add" on Settings
- **THEN** a screen titled "Add a new source" opens with empty "Name", "Source" and "Tags" fields and "Accept" and "Cancel" buttons

### Requirement: Accept saves and closes
When the input is valid, "Accept" SHALL save the trimmed Name, normalised Source and normalised Tags, close the add screen, and show the new row at the end of the Settings list.

#### Scenario: Successful add
- **WHEN** the user enters a valid, new source and taps "Accept"
- **THEN** Settings is shown with the new row last

### Requirement: Edit source screen
Tapping a row's edit button SHALL open a screen titled "Edit source". The screen SHALL have the same "Name", "Source" and "Tags" fields and "Accept" and "Cancel" buttons as the add screen, with the fields filled in with the source's saved Name, Source and Tags. Saved tags SHALL be shown separated by ", ".

#### Scenario: Open the edit screen
- **WHEN** the user taps the edit button on the "PPSSPP" row saved as "https://github.com/hrydgard/ppsspp" with tags "Sony" and "PSP"
- **THEN** a screen titled "Edit source" opens with Name "PPSSPP", Source "https://github.com/hrydgard/ppsspp" and Tags "Sony, PSP"

#### Scenario: Input survives rotation
- **WHEN** the user changes the Name or Tags on the edit screen and rotates the device
- **THEN** the changed values are still shown, not the saved ones

### Requirement: Accept saves the edit in place
When the input is valid, "Accept" SHALL save the trimmed Name, normalised Source and normalised Tags to the edited source, close the edit screen, and show the updated row in its original position in the Settings list.

#### Scenario: Edited row keeps its position
- **WHEN** three sources are saved and the user edits the second one's Name and taps "Accept"
- **THEN** Settings shows the new Name in the second row

#### Scenario: Name shown elsewhere
- **WHEN** the user renames "PPSSPP" to "PPSSPP Gold"
- **THEN** its Apps panel and its Details screen title show "PPSSPP Gold"

#### Scenario: Clear all tags
- **WHEN** the user empties the Tags field of a source with tags and taps "Accept"
- **THEN** the source is saved with no tags and its Settings row shows no tags line

### Requirement: Same repository keeps release information
An edit that leaves the source pointing at the same repository SHALL keep its release information unchanged. This covers a Name change, a Tags change, and a Source change of letter case, trailing `/` or `.git` only. Release information means the latest release, its APK assets, the failure reason, the previous version and any pending download.

#### Scenario: Rename keeps versions
- **WHEN** a source with previous version "v1.18" and new version "v1.19" is renamed
- **THEN** its panel still shows previous version "v1.18", new version "v1.19" and the update-available sign

#### Scenario: Tag edit keeps versions
- **WHEN** a source with previous version "v1.18" and new version "v1.19" has its tags changed
- **THEN** its panel still shows previous version "v1.18", new version "v1.19" and the update-available sign

#### Scenario: Case-only source change
- **WHEN** the Source "https://github.com/hrydgard/ppsspp" is edited to "https://github.com/HRYDGARD/PPSSPP.git"
- **THEN** the source is saved as "https://github.com/HRYDGARD/PPSSPP" and its release information is unchanged

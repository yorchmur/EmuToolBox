# source-management Specification

## Purpose

Lets the user maintain the list of GitHub repositories EmuToolBox watches for new releases, through the Settings screen: viewing, adding and deleting sources.

## Requirements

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

### Requirement: Sources persist
Saved sources SHALL persist across app restarts and device reboots until the user deletes them.

#### Scenario: Restart keeps sources
- **WHEN** the user adds a source, closes the app and reopens it
- **THEN** the source is still listed in Settings

### Requirement: Add a new source screen
Tapping "Add" SHALL open a screen titled "Add a new source" with three text fields, "Name", "Source" and "Tags", an "Include pre-releases" switch, and two buttons, "Accept" and "Cancel".

#### Scenario: Open the add screen
- **WHEN** the user taps "Add" on Settings
- **THEN** a screen titled "Add a new source" opens with empty "Name", "Source" and "Tags" fields, the "Include pre-releases" switch off, and "Accept" and "Cancel" buttons

### Requirement: Accept enabled only when both fields are filled
"Accept" SHALL be enabled only while both fields contain at least one non-whitespace character. Leading and trailing whitespace SHALL be ignored for this check and removed from the saved values.

#### Scenario: One field empty
- **WHEN** "Name" has text and "Source" is empty
- **THEN** "Accept" is disabled

#### Scenario: Whitespace only
- **WHEN** "Name" contains only spaces and "Source" has text
- **THEN** "Accept" is disabled

#### Scenario: Both filled
- **WHEN** both fields contain non-whitespace text
- **THEN** "Accept" is enabled

### Requirement: Cancel closes without saving
"Cancel" SHALL close the add screen and return to Settings without changing the source list. System back SHALL behave the same way.

#### Scenario: Cancel after typing
- **WHEN** the user fills both fields and taps "Cancel"
- **THEN** Settings is shown and the list is unchanged

### Requirement: Source must be a GitHub repository URL
The "Source" value SHALL be accepted in the form `https://github.com/<owner>/<repo>`, optionally followed by a trailing `/` or `.git`, or by one of the GitHub page suffixes `/releases`, `/releases/latest`, `/releases/tag/<tag>` or `/tree/<ref>` with an optional trailing `/`. Everything after `<repo>` SHALL be removed before saving. Owner and repo SHALL contain only letters, digits, `-`, `_` and `.`, and SHALL NOT be `.` or `..`. Matching of the host SHALL ignore letter case.

#### Scenario: Valid URL
- **WHEN** the user enters Name "PPSSPP" and Source "https://github.com/hrydgard/ppsspp/" and taps "Accept"
- **THEN** the source is saved as "https://github.com/hrydgard/ppsspp"

#### Scenario: Releases page URL
- **WHEN** the user enters Source "https://github.com/sassiestrhihno/boxshelf-beta/releases" and taps "Accept"
- **THEN** the source is saved as "https://github.com/sassiestrhihno/boxshelf-beta"

#### Scenario: Release tag URL
- **WHEN** the user enters Source "https://github.com/sassiestrhihno/boxshelf-beta/releases/tag/v1.82.0-beta.8" and taps "Accept"
- **THEN** the source is saved as "https://github.com/sassiestrhihno/boxshelf-beta"

#### Scenario: Latest release and branch URLs
- **WHEN** the Source is "https://github.com/hrydgard/ppsspp/releases/latest/" or "https://github.com/hrydgard/ppsspp/tree/master"
- **THEN** the source is saved as "https://github.com/hrydgard/ppsspp"

#### Scenario: Not https
- **WHEN** the Source is "http://github.com/hrydgard/ppsspp" and the user taps "Accept"
- **THEN** nothing is saved, the screen stays open, and the Source field shows an error explaining that an https GitHub repository URL is required

#### Scenario: Other host or extra path
- **WHEN** the Source is "https://gitlab.com/a/b", "https://github.com/a/b/issues", "https://github.com/a/b/releases/tag" or "https://github.com/a/b/tree"
- **THEN** nothing is saved and the Source field shows the same error

#### Scenario: Query or fragment
- **WHEN** the Source is "https://github.com/a/b/releases?page=2" or "https://github.com/a/b#readme"
- **THEN** nothing is saved and the Source field shows the same error

### Requirement: No duplicate sources
A source whose owner and repo match an already saved source, ignoring letter case, SHALL be rejected with an inline error on the Source field.

#### Scenario: Duplicate rejected
- **WHEN** "https://github.com/hrydgard/ppsspp" is saved and the user tries to add "https://github.com/HRYDGARD/PPSSPP.git"
- **THEN** nothing is saved and the Source field says the repository is already in the list

### Requirement: Accept saves and closes
When the input is valid, "Accept" SHALL save the trimmed Name, normalised Source, normalised Tags and the "Include pre-releases" setting, close the add screen, and show the new row at the end of the Settings list.

#### Scenario: Successful add
- **WHEN** the user enters a valid, new source and taps "Accept"
- **THEN** Settings is shown with the new row last

#### Scenario: Add with pre-releases on
- **WHEN** the user turns on "Include pre-releases", enters a valid, new source and taps "Accept"
- **THEN** the source is saved with pre-releases included, and the switch is shown on when the source is opened for editing

### Requirement: Delete a source
The user SHALL be able to delete a saved source from the Settings list. Deletion SHALL require confirmation in a dialog naming the source. Confirming SHALL remove the source and all release information stored for it; dismissing SHALL leave it unchanged.

#### Scenario: Confirm delete
- **WHEN** the user starts deleting the "PPSSPP" row and confirms the dialog
- **THEN** the row disappears from Settings and stays gone after restart

#### Scenario: Dismiss delete
- **WHEN** the user starts deleting a row and dismisses the dialog
- **THEN** the row is still listed

### Requirement: Edit control on each source row
Each row in the Settings source list SHALL show an edit button before its delete button. The edit button SHALL be labelled for accessibility as "Edit [Name]", where [Name] is the row's Name. The Name and Source columns SHALL keep truncating with an ellipsis.

#### Scenario: Row shows edit and delete
- **WHEN** the user opens Settings with a saved source named "PPSSPP"
- **THEN** its row shows an edit button labelled "Edit PPSSPP" followed by the delete button

### Requirement: Edit source screen
Tapping a row's edit button SHALL open a screen titled "Edit source". The screen SHALL have the same "Name", "Source" and "Tags" fields, "Include pre-releases" switch and "Accept" and "Cancel" buttons as the add screen, filled in with the source's saved Name, Source, Tags and pre-release setting. Saved tags SHALL be shown separated by ", ".

#### Scenario: Open the edit screen
- **WHEN** the user taps the edit button on the "PPSSPP" row saved as "https://github.com/hrydgard/ppsspp" with tags "Sony" and "PSP" and pre-releases not included
- **THEN** a screen titled "Edit source" opens with Name "PPSSPP", Source "https://github.com/hrydgard/ppsspp", Tags "Sony, PSP" and the "Include pre-releases" switch off

#### Scenario: Input survives rotation
- **WHEN** the user changes the Name, Tags or "Include pre-releases" switch on the edit screen and rotates the device
- **THEN** the changed values are still shown, not the saved ones

### Requirement: Edits follow the add rules
On the edit screen, "Accept" SHALL be enabled under the same conditions as on the add screen. The Source SHALL be validated and normalised by the same rules as on the add screen, and SHALL show the same inline errors.

#### Scenario: Blank name while editing
- **WHEN** the user clears the Name field on the edit screen
- **THEN** "Accept" is disabled

#### Scenario: Invalid URL while editing
- **WHEN** the user changes the Source to "https://gitlab.com/a/b" and taps "Accept"
- **THEN** nothing is saved, the screen stays open, and the Source field shows the https GitHub URL error

### Requirement: Duplicate check excludes the edited source
While editing, a Source SHALL be rejected as a duplicate only when its owner and repo match, ignoring letter case, a different saved source.

#### Scenario: Keep own repository
- **WHEN** the user edits "PPSSPP" and changes only the Name, then taps "Accept"
- **THEN** the change is saved without a duplicate error

#### Scenario: Collide with another source
- **WHEN** "https://github.com/libretro/RetroArch" is saved as another source and the user changes the edited source's Source to "https://github.com/LIBRETRO/retroarch"
- **THEN** nothing is saved and the Source field says the repository is already in the list

### Requirement: Cancel closes the edit screen without saving
"Cancel" and system back on the edit screen SHALL close it and return to Settings without changing the source.

#### Scenario: Cancel after editing
- **WHEN** the user changes both fields on the edit screen and taps "Cancel"
- **THEN** Settings is shown and the source keeps its saved Name and Source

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

### Requirement: Same repository keeps release information
An edit that leaves the source pointing at the same repository SHALL keep its release information unchanged. This covers a Name change, a Tags change, an "Include pre-releases" change, and a Source change of letter case, trailing `/`, `.git` or an accepted GitHub page suffix only. Release information means the latest release, its APK and ZIP assets, the failure reason, the previous version and any pending download.

#### Scenario: Rename keeps versions
- **WHEN** a source with previous version "v1.18" and new version "v1.19" is renamed
- **THEN** its panel still shows previous version "v1.18", new version "v1.19" and the update-available sign

#### Scenario: Tag edit keeps versions
- **WHEN** a source with previous version "v1.18" and new version "v1.19" has its tags changed
- **THEN** its panel still shows previous version "v1.18", new version "v1.19" and the update-available sign

#### Scenario: Pre-release switch keeps versions until Refresh
- **WHEN** a source with previous version "v1.18" and new version "v1.19" has "Include pre-releases" turned on
- **THEN** its panel still shows previous version "v1.18", new version "v1.19" and the update-available sign until the next Refresh

#### Scenario: Case-only source change
- **WHEN** the Source "https://github.com/hrydgard/ppsspp" is edited to "https://github.com/HRYDGARD/PPSSPP.git"
- **THEN** the source is saved as "https://github.com/HRYDGARD/PPSSPP" and its release information is unchanged

#### Scenario: Suffix-only source change
- **WHEN** the Source "https://github.com/hrydgard/ppsspp" is edited to "https://github.com/hrydgard/ppsspp/releases"
- **THEN** the source is saved as "https://github.com/hrydgard/ppsspp" and its release information is unchanged

### Requirement: Repository change resets release information
When an edit points the source at a different repository, all release information stored for it SHALL be cleared in the same save. Its Apps panel SHALL remain and show the "not checked" state until the next Refresh. Its previous version SHALL become "None". A download already in progress for the old repository SHALL NOT be recorded as its previous version.

#### Scenario: Point at another repository
- **WHEN** a source with previous version "v1.18" and new version "v1.19" is edited to a different repository
- **THEN** its panel shows the not-checked state, it is not counted as an update, and its Details show previous version "None" and new version "Unknown"

#### Scenario: Refresh after repository change
- **WHEN** the user taps "Refresh" after changing a source's repository
- **THEN** the panel shows the new repository's latest release

#### Scenario: Pending download for the old repository
- **WHEN** a download of "v1.19" is in progress, the user changes the source's repository, and the download then completes
- **THEN** the source's previous version stays "None"

### Requirement: Edited source no longer exists
If the source being edited has been deleted, the edit screen SHALL close without saving anything.

#### Scenario: Source deleted before save
- **WHEN** the source being edited no longer exists and the user taps "Accept"
- **THEN** the edit screen closes, no source is created, and Settings is shown

### Requirement: Optional tags field
The add and edit screens SHALL show an optional "Tags" text field below "Source". It SHALL explain that tags are separated by commas and that the tag "Drivers" allows ZIP downloads. An empty Tags field SHALL be allowed, and the Tags value SHALL NOT affect whether "Accept" is enabled.

#### Scenario: Save without tags
- **WHEN** the user fills Name and Source with valid values, leaves Tags empty, and taps "Accept"
- **THEN** the source is saved with no tags

#### Scenario: Tags alone do not enable Accept
- **WHEN** Tags has text and Name is empty
- **THEN** "Accept" is disabled

#### Scenario: Drivers hint
- **WHEN** the user opens the add or edit screen
- **THEN** the Tags field's supporting text says tags are separated by commas and that "Drivers" allows ZIP downloads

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

### Requirement: Include pre-releases switch
The add and edit screens SHALL show an "Include pre-releases" switch below "Tags", with supporting text explaining that, when on, Refresh also considers pre-releases. The switch SHALL be off for a new source and SHALL NOT affect whether "Accept" is enabled.

#### Scenario: Default off
- **WHEN** the user opens the add screen
- **THEN** the "Include pre-releases" switch is off

#### Scenario: Switch alone does not enable Accept
- **WHEN** the user turns the switch on while Name is empty
- **THEN** "Accept" is disabled

#### Scenario: Accessible switch
- **WHEN** a screen reader focuses the switch
- **THEN** it announces "Include pre-releases" and whether the switch is on or off

### Requirement: Sources survive the pre-release upgrade
Updating the app from a version without the pre-release setting SHALL keep every saved source, its order, its tags and all its release information. Each existing source SHALL start with pre-releases not included.

#### Scenario: Upgrade with saved sources
- **WHEN** a device with three saved sources, one with tags and one with a completed download, installs the version with the pre-release setting
- **THEN** Settings lists the same three sources in the same order with the same tags, each has "Include pre-releases" off, and the Apps panels show the same versions and signs as before

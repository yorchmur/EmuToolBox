# Spec Delta

## ADDED Requirements

### Requirement: Edit control on each source row
Each row in the Settings source list SHALL show an edit button before its delete button. The edit button SHALL be labelled for accessibility as "Edit [Name]", where [Name] is the row's Name. The Name and Source columns SHALL keep truncating with an ellipsis.

#### Scenario: Row shows edit and delete
- **WHEN** the user opens Settings with a saved source named "PPSSPP"
- **THEN** its row shows an edit button labelled "Edit PPSSPP" followed by the delete button

### Requirement: Edit source screen
Tapping a row's edit button SHALL open a screen titled "Edit source". The screen SHALL have the same "Name" and "Source" fields and "Accept" and "Cancel" buttons as the add screen, with the fields filled in with the source's saved Name and Source.

#### Scenario: Open the edit screen
- **WHEN** the user taps the edit button on the "PPSSPP" row saved as "https://github.com/hrydgard/ppsspp"
- **THEN** a screen titled "Edit source" opens with Name "PPSSPP" and Source "https://github.com/hrydgard/ppsspp"

#### Scenario: Input survives rotation
- **WHEN** the user changes the Name on the edit screen and rotates the device
- **THEN** the changed Name is still shown, not the saved one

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
When the input is valid, "Accept" SHALL save the trimmed Name and normalised Source to the edited source, close the edit screen, and show the updated row in its original position in the Settings list.

#### Scenario: Edited row keeps its position
- **WHEN** three sources are saved and the user edits the second one's Name and taps "Accept"
- **THEN** Settings shows the new Name in the second row

#### Scenario: Name shown elsewhere
- **WHEN** the user renames "PPSSPP" to "PPSSPP Gold"
- **THEN** its Apps panel and its Details screen title show "PPSSPP Gold"

### Requirement: Same repository keeps release information
An edit that leaves the source pointing at the same repository SHALL keep its release information unchanged. This covers a Name change and a Source change of letter case, trailing `/` or `.git` only. Release information means the latest release, its APK assets, the failure reason, the previous version and any pending download.

#### Scenario: Rename keeps versions
- **WHEN** a source with previous version "v1.18" and new version "v1.19" is renamed
- **THEN** its panel still shows previous version "v1.18", new version "v1.19" and the update-available sign

#### Scenario: Case-only source change
- **WHEN** the Source "https://github.com/hrydgard/ppsspp" is edited to "https://github.com/HRYDGARD/PPSSPP.git"
- **THEN** the source is saved as "https://github.com/HRYDGARD/PPSSPP" and its release information is unchanged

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

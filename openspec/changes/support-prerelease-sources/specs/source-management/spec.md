# Spec Delta

## MODIFIED Requirements

### Requirement: Add a new source screen
Tapping "Add" SHALL open a screen titled "Add a new source" with three text fields, "Name", "Source" and "Tags", an "Include pre-releases" switch, and two buttons, "Accept" and "Cancel".

#### Scenario: Open the add screen
- **WHEN** the user taps "Add" on Settings
- **THEN** a screen titled "Add a new source" opens with empty "Name", "Source" and "Tags" fields, the "Include pre-releases" switch off, and "Accept" and "Cancel" buttons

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

### Requirement: Accept saves and closes
When the input is valid, "Accept" SHALL save the trimmed Name, normalised Source, normalised Tags and the "Include pre-releases" setting, close the add screen, and show the new row at the end of the Settings list.

#### Scenario: Successful add
- **WHEN** the user enters a valid, new source and taps "Accept"
- **THEN** Settings is shown with the new row last

#### Scenario: Add with pre-releases on
- **WHEN** the user turns on "Include pre-releases", enters a valid, new source and taps "Accept"
- **THEN** the source is saved with pre-releases included, and the switch is shown on when the source is opened for editing

### Requirement: Edit source screen
Tapping a row's edit button SHALL open a screen titled "Edit source". The screen SHALL have the same "Name", "Source" and "Tags" fields, "Include pre-releases" switch and "Accept" and "Cancel" buttons as the add screen, filled in with the source's saved Name, Source, Tags and pre-release setting. Saved tags SHALL be shown separated by ", ".

#### Scenario: Open the edit screen
- **WHEN** the user taps the edit button on the "PPSSPP" row saved as "https://github.com/hrydgard/ppsspp" with tags "Sony" and "PSP" and pre-releases not included
- **THEN** a screen titled "Edit source" opens with Name "PPSSPP", Source "https://github.com/hrydgard/ppsspp", Tags "Sony, PSP" and the "Include pre-releases" switch off

#### Scenario: Input survives rotation
- **WHEN** the user changes the Name, Tags or "Include pre-releases" switch on the edit screen and rotates the device
- **THEN** the changed values are still shown, not the saved ones

### Requirement: Accept saves the edit in place
When the input is valid, "Accept" SHALL save the trimmed Name, normalised Source, normalised Tags and the "Include pre-releases" setting to the edited source, close the edit screen, and show the updated row in its original position in the Settings list.

#### Scenario: Edited row keeps its position
- **WHEN** three sources are saved and the user edits the second one's Name and taps "Accept"
- **THEN** Settings shows the new Name in the second row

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

## ADDED Requirements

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

# source-management Specification

## Purpose

Lets the user maintain the list of GitHub repositories EmuToolBox watches for new releases, through the Settings screen: viewing, adding and deleting sources.

## Requirements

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
"Cancel" SHALL close the add screen and return to the Sources screen without changing the source list. System back SHALL behave the same way.

#### Scenario: Cancel after typing
- **WHEN** the user fills both fields and taps "Cancel"
- **THEN** the Sources screen is shown and the list is unchanged

### Requirement: Source must be a supported repository URL
The "Source" value SHALL be accepted in the form `https://<host>/<owner>/<repo>`, where `<host>` is `github.com` or `git.eden-emu.dev` and no other host, optionally followed by a trailing `/` or `.git`, or by one of that host's accepted page suffixes. Everything after `<repo>` SHALL be removed before saving. Owner and repo SHALL contain only letters, digits, `-`, `_` and `.`, and SHALL NOT be `.` or `..`. Matching of the host SHALL ignore letter case.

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

#### Scenario: Eden server URL
- **WHEN** the user enters Name "Eden" and Source "https://git.eden-emu.dev/eden-emu/eden/" and taps "Accept"
- **THEN** the source is saved as "https://git.eden-emu.dev/eden-emu/eden"

#### Scenario: Eden nightly URL
- **WHEN** the user enters Name "Eden Nightly" and Source "https://git.eden-emu.dev/eden-ci/nightly/releases" and taps "Accept"
- **THEN** the source is saved as "https://git.eden-emu.dev/eden-ci/nightly"

#### Scenario: Not https
- **WHEN** the Source is "http://github.com/hrydgard/ppsspp" or "http://git.eden-emu.dev/eden-emu/eden" and the user taps "Accept"
- **THEN** nothing is saved, the screen stays open, and the Source field shows an error explaining that an https repository URL on GitHub or git.eden-emu.dev is required

#### Scenario: Other host or extra path
- **WHEN** the Source is "https://gitlab.com/a/b", "https://codeberg.org/a/b", "https://eden-emu.dev/a/b", "https://github.com/a/b/issues", "https://github.com/a/b/releases/tag", "https://github.com/a/b/tree", "https://github.com/a/b/src/branch/main" or "https://git.eden-emu.dev/a/b/tree/main"
- **THEN** nothing is saved and the Source field shows the same error

#### Scenario: Port or user info
- **WHEN** the Source is "https://git.eden-emu.dev:8443/a/b" or "https://user@git.eden-emu.dev/a/b"
- **THEN** nothing is saved and the Source field shows the same error

#### Scenario: Query or fragment
- **WHEN** the Source is "https://github.com/a/b/releases?page=2" or "https://github.com/a/b#readme"
- **THEN** nothing is saved and the Source field shows the same error

### Requirement: No duplicate sources
A source whose host, owner and repo match an already saved source, ignoring letter case, SHALL be rejected with an inline error on the Source field. Sources with the same owner and repo on different hosts are different sources.

#### Scenario: Duplicate rejected
- **WHEN** "https://github.com/hrydgard/ppsspp" is saved and the user tries to add "https://github.com/HRYDGARD/PPSSPP.git"
- **THEN** nothing is saved and the Source field says the repository is already in the list

#### Scenario: Eden duplicate rejected
- **WHEN** "https://git.eden-emu.dev/eden-emu/eden" is saved and the user tries to add "https://git.eden-emu.dev/Eden-Emu/Eden/releases"
- **THEN** nothing is saved and the Source field says the repository is already in the list

#### Scenario: Same name on another host
- **WHEN** "https://github.com/eden-emu/eden" is saved and the user adds "https://git.eden-emu.dev/eden-emu/eden"
- **THEN** the new source is saved and both are listed

### Requirement: Accept saves and closes
When the input is valid, "Accept" SHALL save the trimmed Name, normalised Source, normalised Tags and the "Include pre-releases" setting, close the add screen, and show the new row in the Sources screen list.

#### Scenario: Successful add
- **WHEN** the user enters a valid, new source and taps "Accept"
- **THEN** the Sources screen is shown with the new row listed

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

### Requirement: Same repository keeps release information
An edit that leaves the source pointing at the same repository SHALL keep its release information unchanged. This covers a Name change, a Tags change, an "Include pre-releases" change, and a Source change of letter case, trailing `/`, `.git` or an accepted page suffix only, on the same host. Release information means the latest release, its APK and ZIP assets, the failure reason, the previous version and any pending download.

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

#### Scenario: Eden suffix-only change
- **WHEN** the Source "https://git.eden-emu.dev/eden-emu/eden" is edited to "https://git.eden-emu.dev/eden-emu/eden/src/branch/master"
- **THEN** the source is saved as "https://git.eden-emu.dev/eden-emu/eden" and its release information is unchanged

### Requirement: Repository change resets release information
When an edit points the source at a different repository, all release information stored for it SHALL be cleared in the same save. Moving a source to another host with the same owner and repo is a change of repository. Its Apps panel SHALL remain and show the "not checked" state until the next Refresh. Its previous version SHALL become "None". A download already in progress for the old repository SHALL NOT be recorded as its previous version.

#### Scenario: Point at another repository
- **WHEN** a source with previous version "v1.18" and new version "v1.19" is edited to a different repository
- **THEN** its panel shows the not-checked state, it is not counted as an update, and its Details show previous version "None" and new version "Unknown"

#### Scenario: Move to the other host
- **WHEN** a source for "https://github.com/eden-emu/eden" with previous version "v0.0.2" is edited to "https://git.eden-emu.dev/eden-emu/eden"
- **THEN** its panel shows the not-checked state and its Details show previous version "None" and new version "Unknown"

#### Scenario: Refresh after repository change
- **WHEN** the user taps "Refresh" after changing a source's repository
- **THEN** the panel shows the new repository's latest release

#### Scenario: Pending download for the old repository
- **WHEN** a download of "v1.19" is in progress, the user changes the source's repository, and the download then completes
- **THEN** the source's previous version stays "None"

### Requirement: Edited source no longer exists
If the source being edited has been deleted, the edit screen SHALL close without saving anything and return to the Sources screen.

#### Scenario: Source deleted before save
- **WHEN** the source being edited no longer exists and the user taps "Accept"
- **THEN** the edit screen closes, no source is created, and the Sources screen is shown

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

### Requirement: Settings overflow menu
The Sources screen top app bar SHALL show an overflow menu button labelled for accessibility as "More options". Opening it SHALL show two items, "Export sources" and "Import sources". The "Add" button and the source list SHALL stay unchanged, and the first-level Settings top app bar SHALL NOT show this overflow menu.

#### Scenario: Open the menu
- **WHEN** the user taps the overflow menu button on the Sources screen
- **THEN** a menu opens with "Export sources" and "Import sources"

#### Scenario: Dismiss the menu
- **WHEN** the menu is open and the user taps outside it or presses back
- **THEN** the menu closes and nothing else changes

### Requirement: Export disabled with no sources
"Export sources" SHALL be disabled while no sources are saved. "Import sources" SHALL always be enabled.

#### Scenario: Empty list
- **WHEN** no sources are saved and the user opens the overflow menu
- **THEN** "Export sources" is disabled and "Import sources" is enabled

#### Scenario: Saved sources
- **WHEN** at least one source is saved and the user opens the overflow menu
- **THEN** both items are enabled

### Requirement: Export the source list to a file
Choosing "Export sources" SHALL open the system file picker for creating a JSON document, with the suggested name `emutoolbox-sources-YYYY-MM-DD.json` for the current local date. Saving SHALL write every saved source to that file. Cancelling the picker SHALL write nothing and change nothing.

#### Scenario: Successful export
- **WHEN** three sources are saved and the user chooses "Export sources" on 29 November 2026 and saves the file
- **THEN** the picker suggested "emutoolbox-sources-2026-11-29.json", the file contains the three sources, and a message says 3 sources were exported

#### Scenario: Picker cancelled
- **WHEN** the user chooses "Export sources" and cancels the picker
- **THEN** no file is written and no message is shown

#### Scenario: Write fails
- **WHEN** the chosen location cannot be written
- **THEN** a message says the export failed and the source list is unchanged

### Requirement: Sources file format
The exported file SHALL be a UTF-8 JSON object with `format` set to `"emutoolbox-sources"`, `version` set to `1`, `exportedAt` as an ISO-8601 timestamp, and a `sources` array in Settings list order. Each entry SHALL have `name`, `source` (the saved, normalised repository URL), `tags` (an array of strings in saved order) and `includePrereleases` (a boolean).

#### Scenario: Entry content
- **WHEN** a source named "PPSSPP" for "https://github.com/hrydgard/ppsspp" with tags "Sony" and "PSP" and pre-releases included is exported
- **THEN** its entry is `{"name":"PPSSPP","source":"https://github.com/hrydgard/ppsspp","tags":["Sony","PSP"],"includePrereleases":true}`

#### Scenario: Source without tags
- **WHEN** a source with no tags is exported
- **THEN** its entry has `"tags":[]`

#### Scenario: List order kept
- **WHEN** sources "PPSSPP", "Azahar" and "Dolphin" are saved and exported
- **THEN** the `sources` array lists "Azahar", "Dolphin" and "PPSSPP", in that order

### Requirement: Export holds only source settings
The exported file SHALL hold only the fields named in the sources file format. It SHALL NOT include release information (latest release, previous version, assets, failure reason, pending download), the sources' internal ids or creation times, anything from the GitHub account (access token or signed-in login), or anything from the RetroAchievements account or local RetroAchievements data (username, Web API key, favorites or cached game lists).

#### Scenario: Signed-in export
- **WHEN** the user is signed in to GitHub and RetroAchievements and exports a source that has a completed download
- **THEN** the file contains no GitHub token, no GitHub login, no RetroAchievements username or Web API key, no previous version and no release tag

### Requirement: Import sources from a file
Choosing "Import sources" SHALL open the system file picker for opening a document. Picking a file SHALL merge its valid, new entries into the saved source list. Cancelling the picker SHALL change nothing.

#### Scenario: Import into an empty list
- **WHEN** no sources are saved and the user imports a valid file with two entries
- **THEN** Settings lists both sources in alphabetical order by Name

#### Scenario: Picker cancelled
- **WHEN** the user chooses "Import sources" and cancels the picker
- **THEN** the source list is unchanged and no message is shown

#### Scenario: Round trip
- **WHEN** the user exports their sources, deletes them all, and imports the exported file
- **THEN** Settings lists the same sources with the same Names, Sources, Tags and "Include pre-releases" settings

### Requirement: Imported entries follow the add rules
Each imported entry SHALL be validated and normalised by the same rules as the add screen. The Name is trimmed and must not be blank. The Source must be an accepted repository URL on GitHub or git.eden-emu.dev and is saved normalised. Tags are normalised and must be within the tag limits. An entry with a missing field or a field of the wrong type SHALL count as invalid. Invalid entries SHALL be skipped, not saved.

#### Scenario: Normalised on import
- **WHEN** an entry has name " PPSSPP ", source "https://github.com/hrydgard/ppsspp/releases" and tags [" Sony ", "sony", "PSP"]
- **THEN** it is saved as Name "PPSSPP", Source "https://github.com/hrydgard/ppsspp" and tags "Sony" and "PSP"

#### Scenario: Eden entry imported
- **WHEN** an entry has name "Eden" and source "https://git.eden-emu.dev/eden-emu/eden/releases"
- **THEN** it is saved with Source "https://git.eden-emu.dev/eden-emu/eden"

#### Scenario: Not a GitHub URL
- **WHEN** an entry's source is "http://github.com/a/b", "https://example.com/a/b" or "https://codeberg.org/a/b"
- **THEN** that entry is skipped and counted as invalid

#### Scenario: Blank name
- **WHEN** an entry's name is "   "
- **THEN** that entry is skipped and counted as invalid

#### Scenario: Tags over the limits
- **WHEN** an entry has 21 distinct tags, or one tag 31 characters long
- **THEN** that entry is skipped and counted as invalid

#### Scenario: Wrong field type
- **WHEN** an entry's `includePrereleases` is the string "yes" or its `tags` is missing
- **THEN** that entry is skipped and counted as invalid

#### Scenario: Valid entries still imported
- **WHEN** a file has three valid entries and one invalid entry
- **THEN** the three valid entries are saved

### Requirement: Import skips repositories already in the list
An imported entry whose host, owner and repo match, ignoring letter case, a saved source or an earlier entry in the same file SHALL be skipped. The saved source SHALL keep its Name, Tags, pre-release setting and release information unchanged.

#### Scenario: Already saved
- **WHEN** "https://github.com/hrydgard/ppsspp" is saved as "PPSSPP" and the file has an entry named "PSP emulator" for "https://github.com/HRYDGARD/PPSSPP.git"
- **THEN** that entry is skipped, counted as already saved, and the saved source is still named "PPSSPP" with its previous version unchanged

#### Scenario: Repeated within the file
- **WHEN** a file has two entries for the same repository
- **THEN** only the first is saved and the second is counted as already saved

#### Scenario: Same repository on another host
- **WHEN** "https://github.com/eden-emu/eden" is saved and the file has an entry for "https://git.eden-emu.dev/eden-emu/eden"
- **THEN** that entry is added, not counted as already saved

### Requirement: Imported sources start unchecked
Each source added by import SHALL start with no release information, exactly like a source added on the add screen. Its Apps panel SHALL appear on the next Refresh, as for any new source, and the source SHALL NOT be counted as an update before then. Its previous version SHALL be "None".

#### Scenario: After import
- **WHEN** the user imports a new source and opens the Apps screen without refreshing
- **THEN** no panel is shown for it yet and it is not counted as an update

#### Scenario: First Refresh after import
- **WHEN** the user then taps "Refresh"
- **THEN** a panel for the source appears, and its Details show previous version "None"

### Requirement: Imported entries keep file order for equal names
Sources added by one import SHALL be added in the order of their entries in the file. Sources whose Names are equal ignoring case SHALL therefore be listed in file order, after any saved source with an equal Name.

#### Scenario: Equal names
- **WHEN** a file lists "Turnip" for one repository and then "turnip" for another, and neither is saved
- **THEN** Settings lists "Turnip" directly above "turnip"

### Requirement: Import is all or nothing for the file
An import that ends with an error SHALL leave the saved source list unchanged. When it succeeds, all of its valid, new entries SHALL be saved together.

#### Scenario: Failure during save
- **WHEN** saving the imported entries fails partway
- **THEN** none of that file's entries are saved and a message says the import failed

### Requirement: Import summary
After an import that read the file, a message SHALL report how many sources were added, how many were already saved and how many were invalid. The added count SHALL always be shown; the already-saved and invalid counts SHALL be left out when they are zero.

#### Scenario: Mixed result
- **WHEN** a file has five entries, of which two are added, two are already saved and one is invalid
- **THEN** a message says 2 sources were added, 2 were already in the list and 1 was invalid

#### Scenario: Nothing new
- **WHEN** every entry in the file is already saved
- **THEN** a message says 0 sources were added and the list is unchanged

### Requirement: Unsupported files are rejected
A file SHALL be rejected whole, with nothing imported and a message saying it is not a valid EmuToolBox sources file, when any of these hold. It cannot be read. It is not valid JSON. Its top level is not an object. Its `format` is not `"emutoolbox-sources"`. Its `version` is missing, not a number, or greater than the highest version the app supports. Its `sources` is missing or not an array.

#### Scenario: Not JSON
- **WHEN** the user imports a plain-text file
- **THEN** nothing is imported and the invalid-file message is shown

#### Scenario: Other JSON document
- **WHEN** the user imports a JSON file without `"format":"emutoolbox-sources"`
- **THEN** nothing is imported and the invalid-file message is shown

#### Scenario: Newer version
- **WHEN** the user imports a file with `"version":2`
- **THEN** nothing is imported and a message says the file was made by a newer version of EmuToolBox

### Requirement: Imported files are untrusted
A file over 1 MiB, or with more than 1000 entries in `sources`, SHALL be rejected whole with a message stating the limit. The size limit SHALL be checked while reading, stopping one byte past 1 MiB, so an oversized file is never read whole. Unknown keys SHALL be ignored. Ids, timestamps and release information in the file SHALL NOT be read or saved.

#### Scenario: Oversized file
- **WHEN** the user imports a 5 MiB file
- **THEN** nothing is imported and a message says the file is too large

#### Scenario: Too many entries
- **WHEN** the user imports a file with 1001 entries
- **THEN** nothing is imported and a message says the file has too many sources

#### Scenario: Extra keys
- **WHEN** an entry also has `"id": 7`, `"previousTag": "v1.19"` and `"color": "red"`
- **THEN** the entry is imported by its name, source, tags and pre-release setting alone, and its previous version is "None"

### Requirement: Import and export results survive rotation
An export or import in progress SHALL finish and report its result even if the device is rotated while it runs. The result message SHALL be shown once.

#### Scenario: Rotate during import
- **WHEN** the user picks a file to import and rotates the device before the import finishes
- **THEN** the sources are imported and the summary is shown once

### Requirement: Accepted page suffixes per host
A GitHub source MAY end in one of the page suffixes `/releases`, `/releases/latest`, `/releases/tag/<tag>` or `/tree/<ref>`. A git.eden-emu.dev source MAY end in one of `/releases`, `/releases/latest`, `/releases/tag/<tag>` or `/src/branch/<ref>`. Either may have an optional trailing `/`. A suffix accepted for one host SHALL NOT be accepted for the other, and `.git` SHALL NOT be combined with a suffix.

#### Scenario: Eden server page URLs
- **WHEN** the Source is "https://git.eden-emu.dev/eden-emu/eden/releases", "https://git.eden-emu.dev/eden-emu/eden/releases/tag/v0.2.1", "https://git.eden-emu.dev/eden-emu/eden/src/branch/master" or "https://GIT.EDEN-EMU.DEV/eden-emu/eden.git"
- **THEN** the source is saved as "https://git.eden-emu.dev/eden-emu/eden"

#### Scenario: Suffix of the other host
- **WHEN** the Source is "https://github.com/a/b/src/branch/main" or "https://git.eden-emu.dev/a/b/tree/main"
- **THEN** nothing is saved and the Source field shows the invalid-URL error

### Requirement: Source field names both hosts
On the add and edit screens, the Source field's placeholder and its invalid-URL error SHALL name both accepted hosts, GitHub and git.eden-emu.dev. The Settings empty-list message SHALL NOT say that only GitHub repositories can be watched.

#### Scenario: Error text
- **WHEN** the user enters "https://gitlab.com/a/b" and taps "Accept"
- **THEN** the Source error names both github.com and git.eden-emu.dev as accepted hosts

#### Scenario: Empty list
- **WHEN** the user opens Settings with no saved sources
- **THEN** the empty-list message does not mention GitHub alone

### Requirement: Sources survive the host upgrade
Updating the app from a version that only accepted GitHub sources SHALL keep every saved source, its order, its Name, Source, Tags, pre-release setting and all its release information. Each existing source SHALL be a GitHub source.

#### Scenario: Upgrade with saved sources
- **WHEN** a device with three saved sources, one with tags, one with pre-releases on and one with a completed download, installs the version that accepts git.eden-emu.dev
- **THEN** Settings lists the same three sources in the same order with the same values, and the Apps panels show the same versions and signs as before

#### Scenario: Add Eden after upgrade
- **WHEN** after that upgrade the user adds "https://git.eden-emu.dev/eden-emu/eden"
- **THEN** it is saved alongside the existing sources without a duplicate error

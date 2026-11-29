# Spec Delta

## ADDED Requirements

### Requirement: Settings overflow menu
The Settings top app bar SHALL show an overflow menu button labelled for accessibility as "More options". Opening it SHALL show two items, "Export sources" and "Import sources". The GitHub account section, the "Add" button and the source list SHALL stay unchanged.

#### Scenario: Open the menu
- **WHEN** the user taps the overflow menu button on Settings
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
The exported file SHALL hold only the fields named in the sources file format. It SHALL NOT include release information (latest release, previous version, assets, failure reason, pending download), the sources' internal ids or creation times, or anything from the GitHub account, including the access token and the signed-in login.

#### Scenario: Signed-in export
- **WHEN** the user is signed in to GitHub and exports a source that has a completed download
- **THEN** the file contains no token, no login, no previous version and no release tag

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
Each imported entry SHALL be validated and normalised by the same rules as the add screen. The Name is trimmed and must not be blank. The Source must be an accepted GitHub repository URL and is saved normalised. Tags are normalised and must be within the tag limits. An entry with a missing field or a field of the wrong type SHALL count as invalid. Invalid entries SHALL be skipped, not saved.

#### Scenario: Normalised on import
- **WHEN** an entry has name " PPSSPP ", source "https://github.com/hrydgard/ppsspp/releases" and tags [" Sony ", "sony", "PSP"]
- **THEN** it is saved as Name "PPSSPP", Source "https://github.com/hrydgard/ppsspp" and tags "Sony" and "PSP"

#### Scenario: Not a GitHub URL
- **WHEN** an entry's source is "http://github.com/a/b" or "https://example.com/a/b"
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
An imported entry whose owner and repo match, ignoring letter case, a saved source or an earlier entry in the same file SHALL be skipped. The saved source SHALL keep its Name, Tags, pre-release setting and release information unchanged.

#### Scenario: Already saved
- **WHEN** "https://github.com/hrydgard/ppsspp" is saved as "PPSSPP" and the file has an entry named "PSP emulator" for "https://github.com/HRYDGARD/PPSSPP.git"
- **THEN** that entry is skipped, counted as already saved, and the saved source is still named "PPSSPP" with its previous version unchanged

#### Scenario: Repeated within the file
- **WHEN** a file has two entries for the same repository
- **THEN** only the first is saved and the second is counted as already saved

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

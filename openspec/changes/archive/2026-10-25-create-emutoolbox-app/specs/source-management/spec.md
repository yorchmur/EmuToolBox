# Spec Delta

## Purpose

Lets the user maintain the list of GitHub repositories EmuToolBox watches for new releases, through the Settings screen: viewing, adding and deleting sources.

## ADDED Requirements

### Requirement: Settings source list
The Settings screen SHALL show an "Add" button and a list of all saved sources in two columns, "Name" and "Source", in the order they were added. Values too long for their column SHALL be truncated with an ellipsis rather than wrapping or overflowing.

#### Scenario: List shows saved sources
- **WHEN** the user opens Settings with two saved sources
- **THEN** both appear as rows under the "Name" and "Source" column headers, oldest first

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
Tapping "Add" SHALL open a screen titled "Add a new source" with two text fields, "Name" and "Source", and two buttons, "Accept" and "Cancel".

#### Scenario: Open the add screen
- **WHEN** the user taps "Add" on Settings
- **THEN** a screen titled "Add a new source" opens with empty "Name" and "Source" fields and "Accept" and "Cancel" buttons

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
The "Source" value SHALL be accepted only in the form `https://github.com/<owner>/<repo>`, optionally followed by a trailing `/` or `.git`, which SHALL be removed before saving. Owner and repo SHALL contain only letters, digits, `-`, `_` and `.`, and SHALL NOT be `.` or `..`. Matching of the host SHALL ignore letter case.

#### Scenario: Valid URL
- **WHEN** the user enters Name "PPSSPP" and Source "https://github.com/hrydgard/ppsspp/" and taps "Accept"
- **THEN** the source is saved as "https://github.com/hrydgard/ppsspp"

#### Scenario: Not https
- **WHEN** the Source is "http://github.com/hrydgard/ppsspp" and the user taps "Accept"
- **THEN** nothing is saved, the screen stays open, and the Source field shows an error explaining that an https GitHub repository URL is required

#### Scenario: Other host or extra path
- **WHEN** the Source is "https://gitlab.com/a/b" or "https://github.com/a/b/releases"
- **THEN** nothing is saved and the Source field shows the same error

### Requirement: No duplicate sources
A source whose owner and repo match an already saved source, ignoring letter case, SHALL be rejected with an inline error on the Source field.

#### Scenario: Duplicate rejected
- **WHEN** "https://github.com/hrydgard/ppsspp" is saved and the user tries to add "https://github.com/HRYDGARD/PPSSPP.git"
- **THEN** nothing is saved and the Source field says the repository is already in the list

### Requirement: Accept saves and closes
When the input is valid, "Accept" SHALL save the trimmed Name and normalised Source, close the add screen, and show the new row at the end of the Settings list.

#### Scenario: Successful add
- **WHEN** the user enters a valid, new source and taps "Accept"
- **THEN** Settings is shown with the new row last

### Requirement: Delete a source
The user SHALL be able to delete a saved source from the Settings list. Deletion SHALL require confirmation in a dialog naming the source. Confirming SHALL remove the source and all release information stored for it; dismissing SHALL leave it unchanged.

#### Scenario: Confirm delete
- **WHEN** the user starts deleting the "PPSSPP" row and confirms the dialog
- **THEN** the row disappears from Settings and stays gone after restart

#### Scenario: Dismiss delete
- **WHEN** the user starts deleting a row and dismisses the dialog
- **THEN** the row is still listed

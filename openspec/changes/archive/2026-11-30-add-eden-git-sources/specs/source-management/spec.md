# Spec Delta

## RENAMED Requirements

- FROM: `### Requirement: Source must be a GitHub repository URL`
- TO: `### Requirement: Source must be a supported repository URL`

## MODIFIED Requirements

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

## ADDED Requirements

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

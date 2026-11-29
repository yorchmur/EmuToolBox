# Proposal

## Why

The source list only exists in the app's database, and the app opts out of Android backup (`allowBackup="false"`). Reinstalling, switching phones or setting up a second device means typing every source again: name, URL, tags and the pre-release switch. Users need a way to save the list to a file they control and load it back.

## What Changes

- Add a ⋮ overflow menu to the Settings top app bar with two items, "Export sources" and "Import sources". The GitHub account section, the "Add" row and the source list stay as they are.
- "Export sources" opens the system "save file" picker and writes every saved source to a JSON file the user names (suggested `emutoolbox-sources-YYYY-MM-DD.json`). For each source the file holds its Name, Source URL, Tags and "Include pre-releases" setting. It holds no release state and nothing from the GitHub account. The item is disabled when no sources are saved.
- The file is a versioned JSON document (`format`, `version`, `exportedAt`, `sources`), so a later change, such as support for a host other than GitHub, can extend it without breaking older files.
- "Import sources" opens the system "open file" picker and merges the file into the list:
  - entries whose repository is already saved, or that repeat an earlier entry in the same file, are skipped and the existing source is left untouched;
  - entries that break the rules of the add screen (blank name, a URL that is not an https GitHub repository, tags over the limits, wrong or missing fields) are skipped;
  - valid entries are added with the same normalisation as the add screen, and, like a source added by hand, start with no release information and get their Apps panel on the next Refresh;
  - a summary reports how many were added, already saved and invalid.
- A file that cannot be read, is not JSON, is over the size or entry limits, or is not a supported EmuToolBox sources file is rejected whole. Nothing is imported and the user is told why.
- The file is treated as untrusted input: limits are checked before it is parsed, unknown keys are ignored, ids and timestamps are never read from it, and every URL passes the same strict https-GitHub check as the add screen.

## Capabilities

### New Capabilities
<!-- none -->

### Modified Capabilities
- `source-management`: adds requirements for the Settings overflow menu, exporting the source list to a JSON file, the file format, importing a file with duplicate and invalid-entry handling, the import summary, and limits on imported files.

## Impact

- **UI**: `sources/SettingsScreen.kt` (top app bar actions, overflow menu, a `SnackbarHost` for results, document-picker launchers) and new strings in `res/values/strings.xml`.
- **State**: `sources/SettingsViewModel.kt` gains export and import actions and one-shot result messages.
- **Data**: a new JSON codec for the sources file (kotlinx.serialization, already a dependency), plus import and export functions on `sources/SourceRepository.kt`. A transactional batch insert on `data/db/SourceDao.kt` (and `FakeDatabase` in tests). No Room schema change and no migration.
- **Permissions**: none added. The system document pickers (Storage Access Framework) need no storage permission, and `INTERNET` stays the only one.
- **Specs**: `source-management` only. The `github-account` requirement "Token kept private" is unchanged and is relied on: the token never goes into the file.
- **Tests**: unit tests for the codec and repository import, a UI test for the Settings menu.

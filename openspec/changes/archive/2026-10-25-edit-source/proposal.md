# Proposal

## Why

A saved source can only be added or deleted. Fixing a typo in its Name, or pointing it at a repository that moved, means deleting it and adding it again, which also throws away its download history and its place in the list. Users need to edit a source where it is.

## What Changes

- Each row in the Settings source list gets an edit (pencil) icon button, placed before the delete icon.
- Tapping it opens the existing source form in edit mode: titled "Edit source", with Name and Source filled in from the saved values, and the same "Accept" and "Cancel" buttons.
- Edits follow the same rules as adding a source: both fields required, the same GitHub URL rule and normalisation, and no duplicates. The source being edited does not count as its own duplicate.
- An edited source keeps its position in the list.
- A Name-only edit keeps all release information. The Apps panel and the Details title show the new name.
- If an edit points the Source at a different repository, the release information stored for the old one is cleared: latest release, APK list, failure reason, previous version and any pending download. The panel stays on Apps and shows "not checked" until the next Refresh. A change of letter case only, or of a trailing `/` or `.git`, counts as the same repository and keeps everything.
- A refresh that was already running when the Source was edited does not write the old repository's result onto the edited source.
- Two related fixes, made while this change was in progress, bring Refresh back in line with the existing "Per-source failures are isolated" requirement:
  - An unexpected error while checking one source now fails only that source, with an unknown reason. Before, it cancelled the other sources' checks.
  - A `403` with a `Retry-After` header is GitHub's secondary rate limit. It is now reported as "rate limit reached", with the retry time, and no longer as an unknown failure.

## Capabilities

### New Capabilities

_None._

### Modified Capabilities

- `source-management`: adds editing a saved source. This covers the edit control on each row, the edit screen, validation and duplicate rules while editing, list position, and how release information is reset when the repository changes.
- `update-checking`: adds a rule that a check result is recorded only if the source still points at the repository that was checked.

## Impact

- **UI**: `sources/SettingsScreen.kt` (edit icon, wider trailing column), `sources/AddSourceScreen.kt` (edit-mode title), `shell/Routes.kt` and `shell/AppShell.kt` (optional source id on the form route), and new strings in `res/values/strings.xml`.
- **State**: `sources/AddSourceViewModel.kt` gains an edit mode that prefills once from the database and otherwise keeps input in `SavedStateHandle`.
- **Data**: `sources/SourceRepository.kt` gets an update operation. `data/db/SourceDao.kt` and `data/db/PanelDao.kt` get the update, the release-info reset, and repository-guarded result writes. There is no Room schema change and no migration.
- **Refresh**: `updates/RefreshUseCase.kt` passes the checked repository key along with each result, and turns an unexpected error from one check into a failure of that source only.
- **Network**: `data/network/GitHubErrorClassifier.kt` treats a `403` with `Retry-After` as a rate limit.
- **Tests**: unit tests for the repository, ViewModel, refresh guard, error isolation and secondary rate limit, and instrumented tests for the Settings edit flow.

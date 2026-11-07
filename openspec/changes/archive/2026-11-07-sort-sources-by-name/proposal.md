# Proposal

## Why

The Apps panels and the Settings rows are listed in the order the sources were added. With more than a handful of emulators and drivers, finding one means scanning the whole list. Sorting both lists by Name makes a source easy to find and keeps the two screens in the same order.

## What Changes

- **Settings lists sources alphabetically by Name**, ignoring letter case, instead of oldest first.
- **Apps lists panels alphabetically by Name** in the same way. The tag filter and the updates filter keep that order, as they already keep "their usual order".
- **Equal names keep add order.** Names are not unique (only the repository is), so two sources with the same Name, ignoring case, are listed in the order they were added. This keeps the list stable.
- **Renaming a source moves it.** After "Accept" on the edit screen, the row appears at its new alphabetical place in Settings, and its panel moves on Apps. This replaces "show the updated row in its original position". Settings does not scroll to the moved row.
- **Case folding covers A–Z only.** Accented and other non-ASCII letters are compared by character code, so "Émulator" sorts after "Zelda". This is accepted for now.
- **No data change.** No column is added or removed and the database version stays the same. The add time stays stored and is used to break ties.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `source-management`: "Settings source list" orders rows by Name, ignoring case, with ties in add order. "Accept saves the edit in place" shows the edited row at its new alphabetical position.
- `update-checking`: a new requirement fixes the order of the Apps panels (by Name, ignoring case, ties in add order). The filters keep that order.

## Impact

- **Data:** the `ORDER BY` of `SourceDao.observeAll()` and `getAll()` and of `PanelDao.observePanels()`. The `SourceDao.updateRow` KDoc no longer claims the source keeps its place. No schema, migration or `AppDatabase` version change.
- **Refresh:** `RefreshUseCase` checks sources in `getAll()` order, so checks now start in Name order. This only matters for which sources are checked before a rate limit stops the run.
- **UI:** none in code. `SettingsViewModel` and `AppsViewModel` pass the DAO order through unchanged.
- **Tests:** `testing/FakeDatabase.kt` (`sourceOrder`) mirrors the new order. `AppDatabaseTest` (`editedSourceKeepsItsPosition` and the add-order assertions) and order-dependent cases in `AppsViewModelTest` are updated. New cases cover case-insensitive order, ties in add order and a rename moving the row.
- **Out of scope:** the tag drop-down (already alphabetical), the order of tags on a row (kept as typed), the driver-asset picker (GitHub order), a user-selectable sort, and locale-aware or number-aware sorting.

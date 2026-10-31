# Design

## Context

- `AppDatabase` is at `version = 1`, exports its schema to `app/schemas/`, and is built in `di/Modules.kt` with `Room.databaseBuilder(...).build()`: no migrations and no destructive fallback. Any entity change without a migration crashes existing installs when the database opens.
- Apps panels come from `PanelDao.observePanels()`, which joins `panel` with `source.name` and `source.url` into `PanelWithSource`. A source only gets a panel on Refresh (`createMissingPanels`).
- `AppsViewModel` builds `AppsUiState` from that flow plus `RefreshUseCase.isRefreshing`. `updateCount` is derived from `panels`.
- The add and edit form (`AddSourceViewModel`) keeps its input in `SavedStateHandle` and prefills once on edit, guarded by a `prefilled` flag.
- Unit tests run against `testing/FakeDatabase.kt`, which reimplements both DAOs in memory.

## Goals / Non-Goals

**Goals:**
- Add tags with a schema migration that keeps every existing row.
- Keep filtering in memory in the ViewModel. The list is small, and the counter already derives from the panel list.

**Non-Goals:**
- Showing tags on Apps panels or in Details.
- Selecting more than one tag at a time, or renaming and deleting tags globally.
- The updates-only filter and how it combines with the tag filter. Both belong to `filter-by-updates`.

## Decisions

### Store tags as one normalised text column on `source`
Add `@ColumnInfo(defaultValue = "") val tags: String = ""` to `SourceEntity`, holding the normalised tags joined with `,`. A tag cannot contain a comma, because commas are the separator, so the encoding is unambiguous.
- *Alternative*: a `tag` table plus a `source_tag` join table. That gives indexed lookups and global renames. It costs two entities, cascades and more DAO code for a list of tens of rows, and this change needs none of that. Rejected.

### Room AutoMigration 1 → 2
Set `version = 2`, add `autoMigrations = [AutoMigration(from = 1, to = 2)]`, and commit the generated `app/schemas/.../2.json`. Adding a column with a default value is what AutoMigration handles without a spec class.
- *Alternative*: a hand-written `Migration(1, 2)` with `ALTER TABLE source ADD COLUMN tags TEXT NOT NULL DEFAULT ''`. This is equivalent, but the SQL has to stay in sync with the entity by hand. Rejected in favour of the generated one.
- *Alternative*: `fallbackToDestructiveMigration()`. Rejected, because it wipes sources and download history.
- Migration testing uses `MigrationTestHelper` from `room-testing`, which is already a dependency. It needs `sourceSets["androidTest"].assets.srcDir("$projectDir/schemas")` in `app/build.gradle.kts`.

### One pure helper owns parsing, normalisation and limits
Add a `domain/Tags.kt` with `parseTags(input): List<String>`, `formatTags(tags): String` for display (`", "`), `encodeTags` and `decodeTags` for the column, and a limits check (`MAX_TAGS = 20`, `MAX_TAG_LENGTH = 30`). Matching uses `equals(ignoreCase = true)`. Both `SourceRepository` and `AppsViewModel` use this helper, so the form, the Settings line and the filter cannot disagree.

### Repository reports tag-limit errors like Source errors
`SourceRepository.add` and `update` take a `tags: String` parameter and gain a `TagsTooMany` result (one result covering both limits). `AddSourceViewModel` stores the field error under its own `SavedStateHandle` key, next to `sourceError`, and clears it in `onTagsChange`. Each save reports one error: the repository checks the Source URL, then the tag limits, then duplicates, and stops at the first failure. The two errors still stay separate fields rather than one enum, because each field's edits clear only its own error.

### The join carries tags; the ViewModel filters
`observePanels()` selects `source.tags AS tags` into `PanelWithSource`, and `PanelUi` gets `tags: List<String>`. `AppsViewModel` combines the panel flow with `savedStateHandle.getStateFlow<String?>(KEY_TAG, null)`. It derives:
- `availableTags`: distinct tags ignoring case, keeping the first spelling met in panel order, sorted with `String.CASE_INSENSITIVE_ORDER`;
- `selectedTag`: the saved tag if it still matches one in `availableTags`, otherwise `null` ("All");
- `panels`: filtered by `selectedTag`, with `updateCount` computed from the filtered list (decided by the user);
- `hasAnyPanels`: whether there are any panels before filtering, which chooses between the Settings empty state and the no-match message.

A stale selection is resolved when the state is derived, not by writing to `SavedStateHandle` from inside the flow. It reads as "All" straight away. A later tag with the same name would re-select it, and that is acceptable because the user sees the active style.

`SavedStateHandle` survives rotation and process death but not a fresh launch from the launcher. That matches "resets on restart" without any extra persistence.

### Filter UI
- A `FilterButton` composable (`Icons.Filled.FilterList`) goes first in `TopAppBar.actions`, before `RefreshButton`. Inactive, it is a plain `IconButton`. Active, it uses `IconButtonDefaults.filledIconButtonColors(containerColor = secondary, contentColor = onSecondary)`, that is Start/Select grey with white. Content description: "Filter by tag" when inactive, "Filtered by %1$s" when active.
- A `DropdownMenu` anchored to the button lists `DropdownMenuItem`s, with a leading `Icons.Filled.Check` on the current choice.
- The "Tag: X" line is the first item in the `LazyColumn`, so it scrolls with the list and needs no extra layout slot.

## Risks / Trade-offs

- [Top bar width on narrow phones: filter icon + "Refresh" button with text + counter] → The filter is an icon only (48dp). The title "Apps" is short. Check at 320dp width in an instrumented or preview test.
- [Tags of sources without a panel are not offered until Refresh] → This is intended: listing them would offer a filter that shows nothing. The behaviour is specified in `update-checking` "Tag filter menu".
- [A comma-joined column cannot be queried by tag in SQL] → Filtering is in memory and there is no need for SQL queries by tag. A join table can replace the column later behind the same helper.
- [The AutoMigration schema file must be committed] → Task 1.2 checks that `2.json` exists and is in git.

## Migration Plan

- Version 2 installs over version 1. Room runs the auto-migration on first open and adds `tags` as `''` to every row. Release data is untouched.
- Rollback: Room does not support downgrading. Installing an older APK over version 2 would fail to open the database. This is acceptable for a side-loaded personal app. Users would uninstall first.

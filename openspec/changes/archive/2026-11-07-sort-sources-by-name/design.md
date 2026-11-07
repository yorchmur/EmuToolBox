# Design

## Context

Three DAO queries decide list order today, and nothing above them re-sorts:

- `SourceDao.observeAll()` (Settings, via `SourceRepository.observeSources()` → `SettingsViewModel`) and `SourceDao.getAll()` (Refresh) both use `ORDER BY createdAt, id`.
- `PanelDao.observePanels()` (Apps, via `AppsViewModel`) joins `source` and uses `ORDER BY source.createdAt, source.id`. `AppsViewModel` only filters this list, so the tag and updates filters already keep whatever order the query returns.

JVM tests run against `testing/FakeDatabase.kt`, which re-implements that order with `sourceOrder = compareBy({ it.createdAt }, { it.id })` for all three methods. Instrumented tests in `AppDatabaseTest` run the real queries.

`observePanels()` reads `source.name`, so Room re-emits it when a source row changes. A rename already updates the panel name without a Refresh; with the new order it also moves the panel.

## Goals / Non-Goals

**Goals:**
- One ordering rule, applied in one place per query, shared by Settings, Apps and Refresh.
- The fake database orders exactly as SQLite does for the names tests use.

**Non-Goals:**
- Locale-aware or number-aware collation ("Citra 2" before "Citra 10").
- Any change to the schema, the `name` column's declared collation, or the database version.
- A sort control in the UI.

## Decisions

### Sort in the DAO queries with `COLLATE NOCASE`

All three queries become `ORDER BY name COLLATE NOCASE, createdAt, id` (prefixed `source.` in `observePanels()`).

- **Why the query and not the ViewModels:** the order is then the same for every consumer, including Refresh, and the ViewModels stay as they are. Sorting in `SettingsViewModel` and `AppsViewModel` would need two comparators kept in step and would leave `getAll()` in add order.
- **Why `NOCASE` and not `COLLATE LOCALIZED` / `UNICODE` or a Kotlin `Collator`:** the user chose plain case-insensitive A–Z. `NOCASE` is built into SQLite, needs no Android-specific collation that Room's compile-time query check might not know, and is easy to mirror in the fake. Its limit is that it folds only ASCII `A`–`Z`. That limit is written into the proposal and is acceptable for emulator names.
- **Why not declare `@ColumnInfo(collate = NOCASE)` on `name`:** it changes the table definition, so it needs a migration and a version bump for no extra behaviour. A per-query `COLLATE` does the same job.

### Tie-break by `createdAt, id`

Names are not unique; only `repoKey` is. Keeping the old order as the secondary key makes equal names list in add order and keeps the list from reshuffling between emissions. `createdAt` stays on `SourceEntity` for this reason.

### Mirror the order in `FakeDatabase`

`sourceOrder` becomes: name with ASCII letters lower-cased, then `createdAt`, then `id`. The fold must touch only `A`–`Z` (for example, map each char in `'A'..'Z'` to lowercase and leave the others alone), not `String.lowercase()` or `CASE_INSENSITIVE_ORDER`. Those fold non-ASCII letters too, which would make the fake disagree with SQLite on names such as "Émulator". Compare the folded strings by char code, which matches SQLite's byte order for these names.

### Refresh follows the new order

`RefreshUseCase` takes `getAll()` as it is. Checks run in parallel with a permit limit, so the only visible effect is that, if the rate limit is hit, it is the sources later in Name order that are marked rate-limited. No code change is needed there.

## Risks / Trade-offs

- [Non-ASCII names sort by character code, e.g. "Émulator" after "Zelda"] → Accepted and stated in the proposal. A later change can switch to a Kotlin `Collator` if it matters.
- [Tests that assert positions by add order break] → `AppDatabaseTest.editedSourceKeepsItsPosition` and the add-order assertions are rewritten. Index-based assertions in `AppsViewModelTest` use names "A".."D" added in order, so they stay valid but are re-checked. Instrumented UI tests that compare row positions or the saved list order (`EditSourceTest`) are rewritten for the new order.
- [The tag drop-down shows a different spelling] → `distinctTags` keeps the first spelling of a tag in panel order, and the panel order is now by Name. With "Dolphin" tagged "Nintendo" and "Citra" tagged "nintendo", the entry now reads "nintendo". No spec fixes the spelling shown, so this is accepted and `AppsTagFilterTest` expects the new spelling.
- [The fake and SQLite drift apart] → An `AppDatabaseTest` case and a fake-backed unit test assert the same mixed-case, tied-name list, so a drift shows up as one of them failing.

## Migration Plan

None. No stored data changes, and the order is computed on every query. Rolling back is reverting the queries.

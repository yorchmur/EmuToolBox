# Design

## Context

- Sources live in the Room table `source` (`SourceEntity`). Its `repoKey` column, `lowercase(owner/repo)`, has a unique index. List order comes from `createdAt, id`.
- Per-source release state lives in `panel` (`PanelEntity`: `latestTag`, `releaseUrl`, `previousTag`, error fields, `pendingDownloadId`/`pendingTag`) and in `release_asset`. Both reference `source.id` with `ON DELETE CASCADE`. The source's name and URL reach Apps and Details through joins (`PanelDao.observePanels/observePanel`), so they are never copied.
- `AppsViewModel` already maps `latestTag == null` to `PanelStatus.NOT_CHECKED`, and Details already shows "None"/"Unknown" for null tags and opens the repository page when `releaseUrl` is null. A reset panel therefore renders correctly without any UI change.
- `RefreshUseCase` reads `sourceDao.getAll()` once, then checks the sources concurrently and writes each result by `sourceId` alone.
- `DownloadReconciler` promotes `pendingTag` to `previousTag` only when `pendingDownloadId` still matches.
- The add form (`AddSourceScreen` and `AddSourceViewModel`) keeps its input in `SavedStateHandle`. `SourceRepository.add` does the trimming, `parseGitHubSource` validation and the duplicate check.

## Goals / Non-Goals

**Goals:**
- Edit a source in place, reusing the add form's validation path.
- Make the repository-change reset atomic, so that neither a refresh nor a download that is in flight can write state for the old repository afterwards.

**Non-Goals:**
- No Room schema change or migration.
- No cancelling of a system download that is already running. The file still lands in Downloads, but it is no longer tracked.
- No change to Delete or Add behaviour.

## Decisions

### One form, optional source id
`AddSource` becomes `@Serializable data class AddSource(val sourceId: Long? = null)`. `null` means add and a value means edit. Settings navigates with `AddSource(row.id)`. The ViewModel reads the id from `SavedStateHandle` and exposes an `isEdit` flag that selects the title (`edit_source_title` = "Edit source").
*Alternative*: a separate `EditSource` route, screen and ViewModel. Rejected because it would duplicate the form and the validation wiring, which would drift apart.

### Prefill once, guarded by a saved flag
In edit mode the ViewModel loads the source with `SourceDao.getById` and writes Name and Source into `SavedStateHandle` only if the `KEY_PREFILLED` flag is not set, then sets the flag. After recreation or process death the user's in-progress input wins. If the source is missing, the ViewModel moves to `SAVED`/closed so the screen pops.

### `SourceRepository.update(id, name, source)` → `UpdateSourceResult`
The result mirrors `AddSourceResult`: `Updated`, `BlankInput`, `InvalidUrl`, `Duplicate`, `NotFound`. The repository trims the input, runs `parseGitHubSource`, and then:
- loads the current entity (`NotFound` if it is absent);
- returns `Duplicate` if the new `repoKey` differs from the current one and `existsByRepoKey` is true;
- calls `SourceDao.updateSource(...)`. It catches `SQLiteConstraintException` and returns `Duplicate`, the same pattern `add` uses for the race against the unique index.

Owner and repo still come only from `parseGitHubSource`, so the URL rule that guards requests to GitHub is unchanged.

### Reset in the same transaction as the update
`SourceDao` gets a `@Transaction` method `updateSource(entity, repoChanged: Boolean)`. It updates the `source` row, keeping `id` and `createdAt`. If `repoChanged` is true it also runs:
- `UPDATE panel SET latestTag=NULL, releaseUrl=NULL, previousTag=NULL, checkedAt=NULL, errorKind=NULL, errorDetail=NULL, rateLimitResetAt=NULL, pendingDownloadId=NULL, pendingTag=NULL WHERE sourceId=:id`
- `DELETE FROM release_asset WHERE sourceId=:id`

These are plain SQL statements in `SourceDao`, which keeps the transaction inside a single DAO. `repoChanged` is computed by comparing `repoKey`. A case-only change or a trailing `/` or `.git` change produces the same key, so it updates the URL text without a reset.

Clearing `pendingDownloadId` disarms the reconciler. Its `completePendingDownload ... WHERE pendingDownloadId = :downloadId` matches nothing, so the old tag can never become `previousTag`.

### Repository-guarded result writes
`PanelDao.updateSuccess` and `recordFailure` take an extra `repoKey` and add this condition:
`AND EXISTS (SELECT 1 FROM source WHERE id = :sourceId AND repoKey = :repoKey)`.
`recordSuccess` already skips the asset rewrite when `updateSuccess` returns 0, so stale assets are discarded too. `RefreshUseCase.record` passes `source.repoKey` from its snapshot. A rename leaves `repoKey` as it is, so its results still land.
*Alternative*: cancel the in-flight refresh when a source is edited. Rejected because it is coarser (it would drop the other sources' results) and it couples the sources feature to updates.

### Settings row
The trailing slot becomes a `Row` holding an `Edit` icon button and the existing delete button, each 48dp wide, so the column is 96dp. The header spacer becomes `TrailingColumnWidth = 96.dp`. The new string is `settings_edit_source` = "Edit %1$s". `SettingsScreen` gains an `onEdit: (Long) -> Unit` parameter, which `AppShell` wires to `navigate(AddSource(id)) { launchSingleTop = true }`.

## Risks / Trade-offs

- [The narrower Name/Source columns on small phones] → both columns still use ellipsis, and Source keeps twice Name's weight. This is accepted by the user's choice of an icon button.
- [A download for the old repository keeps running after a repository change, and finishes untracked with no "did not complete" message] → accepted. The APK still lands in Downloads, and the spec only requires that it not become the previous version.
- [`FakeDatabase` implements both DAOs, so the new DAO methods and the guard must be mirrored there, or the unit tests will diverge from Room] → the tasks include updating the fake. `AppDatabaseTest` (instrumented) covers the real SQL.
- [Editing to a repository that was just deleted elsewhere could hit the unique index] → the constraint exception maps to `Duplicate`, as it does for add.

## Migration Plan

No data migration. The database version stays at 1 and `app/schemas` is unchanged, because only queries change, not entities. Rollback is a plain revert.

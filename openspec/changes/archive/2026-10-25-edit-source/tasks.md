# Tasks

## 1. Data layer: update, reset and guarded writes

- [x] 1.1 Add `SourceDao.getById(id)` and a `@Transaction updateSource(entity, repoChanged)`. It updates the source row, keeping `id` and `createdAt`. When `repoChanged` is true, it also nulls every release field on the panel (latestTag, releaseUrl, previousTag, checkedAt, error fields, pending download fields) and deletes that source's `release_asset` rows. Verify by `./gradlew :app:compileDebugKotlin` and by confirming `app/schemas/.../1.json` is unchanged.
- [x] 1.2 Add a `repoKey` parameter to `PanelDao.updateSuccess`, `recordSuccess` and `recordFailure`, and make each write conditional on `EXISTS (SELECT 1 FROM source WHERE id = :sourceId AND repoKey = :repoKey)`. Verify that it compiles.
- [x] 1.3 Mirror 1.1 and 1.2 in `test/.../testing/FakeDatabase.kt`: `getById`, `updateSource` with the unique-repoKey check (excluding self) and the reset, and the repoKey guard on result writes. Verify by `./gradlew :app:testDebugUnitTest`, which must pass.
- [x] 1.4 Extend `androidTest/.../data/db/AppDatabaseTest.kt`. A repository-changing `updateSource` must clear the panel fields and the assets. A same-key update must keep them. A guarded `recordSuccess` with a stale repoKey must write nothing. A duplicate repoKey on update must throw `SQLiteConstraintException`. Verify by running those instrumented tests on an emulator.

## 2. Refresh guard

- [x] 2.1 Pass `source.repoKey` from the `RefreshUseCase` snapshot into `record(...)` and on to the guarded DAO writes. Verify with a new `RefreshUseCaseTest` case: change the source's repoKey in `FakeDatabase` while the fake checker is suspended, release the checker, and assert that the panel's `latestTag` stays null and no assets were written. Also add a rename-during-check case in which the result does land. Run `./gradlew :app:testDebugUnitTest`.

## 3. Repository: edit operation

- [x] 3.1 Add `UpdateSourceResult` (`Updated`, `BlankInput`, `InvalidUrl`, `Duplicate`, `NotFound`) and `SourceRepository.update(id, name, source)`. It trims, validates with `parseGitHubSource`, checks for a duplicate only when the repoKey changes, sets `repoChanged` by repoKey comparison, and maps `SQLiteConstraintException` to `Duplicate`. Verify with new `SourceRepositoryTest` cases: name-only edit keeps the panel, case-only or `.git` change updates the URL text and keeps the panel, repository change resets the panel and assets, duplicate against another source, own repoKey not a duplicate, invalid URL, blank input, missing id gives `NotFound`, and `createdAt` is unchanged.

## 4. Form: edit mode

- [x] 4.1 Change the `AddSource` route to `data class AddSource(val sourceId: Long? = null)`, and update `AppShell` so that Add navigates with `AddSource()`. Verify that `NavigationTest` and `AddSourceTest` still pass.
- [x] 4.2 Give `AddSourceViewModel` edit mode. It reads `sourceId` from `SavedStateHandle`, prefills Name and Source once (guarded by a saved `prefilled` flag), exposes `isEdit`, calls `repository.update` on accept, maps `Duplicate`/`InvalidUrl` to the existing field errors, and closes on `Updated` or `NotFound`. Verify with new `AddSourceViewModelTest` cases: the prefill happens; a recreated ViewModel with a `SavedStateHandle` holding edited text and the flag keeps that text; a duplicate shows an error and stays open; a missing source closes.
- [x] 4.3 In `AddSourceScreen`, choose the title from `isEdit` and add `edit_source_title` = "Edit source" to `strings.xml`. Verify by the instrumented test in 5.2.

## 5. Settings: edit control and flow

- [x] 5.1 Add an `onEdit: (Long) -> Unit` parameter to `SettingsScreen`/`SettingsContent`. Render a `Row` with an `Icons.Filled.Edit` button (content description `settings_edit_source` = "Edit %1$s") before the delete button, widen the header spacer to 96dp, and wire `onEdit` in `AppShell` to `navigate(AddSource(id)) { launchSingleTop = true }`. Verify with a `SettingsScreenTest` case asserting that the "Edit PPSSPP" node exists and is clickable, and that long values are still on one line.
- [x] 5.2 Add instrumented edit-flow tests (in `AddSourceTest` or a new `EditSourceTest`). Tapping edit opens "Edit source" with prefilled fields. Renaming and accepting shows the new name in the same row position. Cancel and system back leave the source unchanged. An invalid URL shows the error and stays open. A duplicate of another source shows the duplicate error. Input survives activity recreation. Verify that they pass on an emulator.
- [x] 5.3 Add an instrumented check in `AppsScreenTest` or `DetailsScreenTest`: after a repository change, the panel shows the not-checked state and the counter excludes it, and Details shows "None"/"Unknown". After a rename, the panel and the Details title show the new name. Verify that it passes on an emulator.

## 6. Integration

- [x] 6.1 Run `./gradlew :app:testDebugUnitTest :app:lintDebug` and the full `connectedDebugAndroidTest` suite. All must pass with no new lint warnings.

## 7. Related refresh fixes

- [x] 7.1 In `RefreshUseCase`, wrap each `checker.check` so that an unexpected exception (but not `CancellationException`) becomes `CheckError.Unknown(null)` for that source only. Verify with the `RefreshUseCaseTest` case "unexpected error fails only that source".
- [x] 7.2 In `GitHubErrorClassifier`, classify a `403` with a `Retry-After` header as `RateLimited`, with the reset time taken from `Retry-After`. Verify with the secondary-rate-limit cases in `GitHubErrorClassifierTest` and `GitHubReleaseCheckerTest`.

## Workflow follow-up

- Bump `versionCode` in `app/build.gradle.kts` in the same commit, as `CLAUDE.md` requires.
- Run `/opsx:verify`, then archive the change once it is reviewed.

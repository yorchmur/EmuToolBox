# Tasks

## 1. Source order in the database

- [x] 1.1 Change `SourceDao.observeAll()` and `SourceDao.getAll()` to `ORDER BY name COLLATE NOCASE, createdAt, id`, and reword the `updateRow` KDoc so it no longer says the source keeps its place in the list (it keeps `id` and `createdAt`, which break ties between equal names). Verify that `./gradlew :app:compileDebugKotlin` succeeds, so Room's query check accepts the `COLLATE` clause.
- [x] 1.2 Change `PanelDao.observePanels()` to `ORDER BY source.name COLLATE NOCASE, source.createdAt, source.id`. Verify that the module compiles.
- [x] 1.3 Update `AppDatabaseTest`:
  - Rewrite the add-order test (inserting "first", "second", "third") so it asserts Name order with names inserted out of order.
  - Add a case with mixed-case names ("dolphin", "Citra", "Eden") and two names equal ignoring case added at different times ("Turnip" before "turnip"), asserting the same order from `observeAll()`, `getAll()` and `observePanels()`.
  - Replace `editedSourceKeepsItsPosition` with two cases: an edit that keeps the Name keeps the row's position, and a rename moves the row to its new alphabetical position, both through `getAll()` and `observePanels()`.

  Note that the `source()` helper sets `name = repo.uppercase()`; give these cases explicit names. Verify with `./gradlew :app:connectedDebugAndroidTest --tests '*AppDatabaseTest*'` on the Pixel 8a.

## 2. Fake database and unit tests

- [x] 2.1 Change `sourceOrder` in `app/src/test/java/com/emutoolbox/testing/FakeDatabase.kt` to compare the Name with only ASCII `A`–`Z` lower-cased (by char code, not `lowercase()` or `CASE_INSENSITIVE_ORDER`), then `createdAt`, then `id`. Verify by running `./gradlew :app:testDebugUnitTest`: every existing test passes, or any failure is one that asserts add order and is fixed in 2.2.
- [x] 2.2 In `SourceRepositoryTest`, rename and rewrite `sources are listed in insertion order and can be deleted` so it adds "Second" before "First" and expects `["First", "Second"]`. Add a case where renaming a source moves it in `observeSources()`. Verify with `./gradlew :app:testDebugUnitTest --tests '*SourceRepositoryTest*'`.
- [x] 2.3 In `AppsViewModelTest`, add cases showing that panels are listed by Name ignoring case with ties in add order, that choosing a tag and turning on the updates filter both keep that order, and that renaming a source re-orders `uiState.panels` without a refresh. Re-check the index-based assertions (for example `panels[2]` in the updates-filter test) against the new order. Verify with `./gradlew :app:testDebugUnitTest --tests '*AppsViewModelTest*'`.
- [x] 2.4 Add a `RefreshUseCaseTest` case showing that the checker is called for sources in Name order when the parallelism is 1, or, if the use case cannot be set up that way, that the rate-limited sources are the ones later in Name order. Verify with `./gradlew :app:testDebugUnitTest --tests '*RefreshUseCaseTest*'`.

## 3. Integration check

- [x] 3.1 Run the full unit and instrumented suites (`./gradlew :app:testDebugUnitTest` and `./gradlew :app:connectedDebugAndroidTest` on the Pixel 8a), then install the debug build and confirm by hand that Settings and Apps list the same sources in the same Name order and that renaming a source moves its row and its panel.

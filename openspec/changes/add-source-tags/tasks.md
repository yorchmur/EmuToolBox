# Tasks

## 1. Database: tags column and migration

- [x] 1.1 Add `@ColumnInfo(defaultValue = "") val tags: String = ""` to `SourceEntity`. Set `AppDatabase` to `version = 2` with `autoMigrations = [AutoMigration(from = 1, to = 2)]`. Include `tags` in `SourceDao.updateRow`/`updateSource`. Verify that `./gradlew :app:compileDebugKotlin` succeeds and generates `app/schemas/com.emutoolbox.data.db.AppDatabase/2.json`, and that `1.json` is unchanged.
- [x] 1.2 Add `source.tags AS tags` to both `PanelDao` panel queries and a `tags` field to `PanelWithSource`. Mirror the column, the update and the join in `test/.../testing/FakeDatabase.kt`. Verify that `./gradlew :app:testDebugUnitTest` still passes and that `git status` shows `2.json` as a new file to commit.
- [x] 1.3 Add `sourceSets["androidTest"].assets.srcDir("$projectDir/schemas")` to `app/build.gradle.kts`. Add a `MigrationTestHelper` test in `androidTest/.../data/db/`: create version 1 with two sources, a panel with `previousTag`/`latestTag` and an asset, migrate to 2, and assert that the rows, order and release fields are intact and that `tags` is `''`. Also extend `AppDatabaseTest` so that a tags update round-trips and `observePanels` returns the tags. Verify that both pass on an emulator.

## 2. Domain: tag parsing and limits

- [x] 2.1 Create `domain/Tags.kt` with `parseTags`, `formatTags`, `encodeTags`/`decodeTags`, `MAX_TAGS = 20`, `MAX_TAG_LENGTH = 30` and a limits check, as in design.md. Verify with a new `TagsTest`: the " Sony , ,PSP,sony, Handheld " case gives `[Sony, PSP, Handheld]`; commas and spaces only give empty; 20 tags pass and 21 fail; 30 characters pass and 31 fail; and encode/decode round-trips.

## 3. Sources: repository, form and Settings line

- [x] 3.1 Add a `tags` parameter to `SourceRepository.add`/`update`. Normalise with `parseTags`, return a new `TagsTooMany` result on a limit breach before any write, and store `encodeTags`. Verify with new `SourceRepositoryTest` cases: tags saved normalised, limit breach saves nothing, and a tag-only edit keeps the panel's release fields and does not count as a repository change.
- [x] 3.2 In `AddSourceViewModel`, add `tags` and `tagsError` to `AddSourceUiState` with `SavedStateHandle` keys. Prefill with `formatTags` on edit, clear `tagsError` in `onTagsChange`, and map `TagsTooMany` to the error while keeping the form open. `canAccept` ignores tags. Verify with new `AddSourceViewModelTest` cases: prefill includes tags, recreation keeps typed tags, limit error shows and then clears on typing, and Accept is still disabled with only Tags filled.
- [x] 3.3 In `AddSourceScreen`, add the "Tags" `OutlinedTextField` below Source, using `gameBoyTextFieldColors()`, a supporting hint "Separate tags with commas", the limits error, and test tag `tags_field`. Add the strings to `strings.xml`. Verify with `AddSourceTest`/`EditSourceTest` cases: add with tags shows them in Settings, edit opens with "Sony, PSP", and the 21-tag error is shown.
- [x] 3.4 Add `tags: List<String>` to `SourceRow` in `SettingsViewModel`. In `SettingsScreen`, render the Name cell as a `Column` with the Name and, when tags exist, a one-line `bodySmall` `formatTags` line with ellipsis. Verify with `SettingsScreenTest` cases: "Sony, PSP" appears under "PPSSPP", a long tag list stays on one line, and a row without tags has no tags line.

## 4. Apps: tag filter

- [x] 4.1 Add `tags` to `PanelUi` and `toUi()`. Inject `SavedStateHandle` into `AppsViewModel`, then add `availableTags`, `selectedTag`, `hasAnyPanels` and `selectTag(tag: String?)` as in design.md. Compute `panels` and `updateCount` over the filtered list. Verify with a new `AppsViewModelTest` against `FakeDatabase`: distinct and sorted tags ignoring case, filtering ignoring case, counter follows the filter, the selection falls back to null when the tag disappears, and a new ViewModel over the same `SavedStateHandle` keeps the selection.
- [x] 4.2 In `AppsScreen`, add `FilterButton` and its `DropdownMenu` before `RefreshButton`, with "All" first, a check on the current choice, inactive and active styles per the visual-theme delta, and content descriptions "Filter by tag" / "Filtered by %1$s". Add the "Tag: %1$s" line as the first list item and the no-match message when `hasAnyPanels` is true and `panels` is empty. Add the strings. Verify with `AppsScreenTest` cases: the button is left of Refresh, choosing a tag shows only those panels and the "Tag:" line, "All" restores the list, the no-match message hides "Open Settings", and the selection survives `activityRule.scenario.recreate()`.
- [x] 4.3 Add an "ink icon on body" non-text pair (`Ink` against `Body` ≥ 3:1) to `PaletteContrastTest` for the inactive filter icon. White on `StartSelectGrey` and `StartSelectGrey` on `Body` are already covered. Verify that `./gradlew :app:testDebugUnitTest` passes.

## 5. Integration

- [x] 5.1 Run `./gradlew :app:testDebugUnitTest :app:lintDebug` and the full `connectedDebugAndroidTest` suite. All must pass with no new lint warnings. Check by hand on a 320dp-wide emulator that the top bar fits the filter, Refresh and the counter without clipping.
- [x] 5.2 Install the previous build with saved sources and a completed download, install this build over it, and confirm that Settings and Apps show the same data with no tags.

## Workflow follow-up

- Bump `versionCode` in `app/build.gradle.kts` in the same commit, as `CLAUDE.md` requires.
- `filter-by-updates` builds on this change's Apps state (`hasAnyPanels`, no-match message, filtered `updateCount`), so apply it after this one.
- Run `/opsx:verify`, then archive the change once it is reviewed.

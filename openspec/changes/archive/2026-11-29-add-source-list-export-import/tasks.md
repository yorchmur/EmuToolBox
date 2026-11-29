# Tasks

## 1. Sources file codec

- [x] 1.1 Add `domain/SourcesFile.kt` with `SOURCES_FILE_FORMAT`, `SOURCES_FILE_VERSION = 1`, `MAX_IMPORT_BYTES = 1 MiB`, `MAX_IMPORT_SOURCES = 1000`, the `@Serializable` export DTOs (exactly `name`, `source`, `tags`, `includePrereleases` per entry, plus `format`, `version`, `exportedAt`), and an `encodeSourcesFile(entries, exportedAt)` function; verify it compiles with `gradlew :app:compileDebugKotlin`
- [x] 1.2 Add the lenient decoder (`parseSourcesFile(text): SourcesFileParse` returning `Ok(List<RawEntry>)`, `NotSourcesFile`, `NewerVersion` or `TooManyEntries`; per-entry `RawEntry.Valid` / `RawEntry.Invalid`; only named keys read) as described in design §3
- [x] 1.3 Add `SourcesFileTest` covering: the exact entry JSON from the spec scenario, empty tags as `[]`, round trip, not JSON, top-level array, wrong `format`, missing/non-numeric `version`, `version: 2` → `NewerVersion`, missing `sources`, 1001 entries → `TooManyEntries`, unknown keys ignored (`id`, `previousTag`, `color`), and wrong types (`includePrereleases: "yes"`, missing `tags`, non-string tag) → `Invalid`; verify with `gradlew :app:testDebugUnitTest --tests "*SourcesFileTest"`

## 2. Repository and DAO

- [x] 2.1 Add `@Transaction insertAll(sources: List<SourceEntity>)` to `SourceDao` and the same all-or-nothing behaviour (unique `repoKey` → throw, nothing saved) to `testing/FakeDatabase`; verify with a new case in `AppDatabaseTest` (androidTest) that a batch with a conflicting `repoKey` saves nothing
- [x] 2.2 Add `SourceRepository.exportText()` (sources in list order, `exportedAt` from the injected `Clock`) and `SourceRepository.import(entries): ImportResult` (normalise with `trim` / `parseGitHubSource` / `parseTags` + `tagsWithinLimits`, skip saved and in-file duplicates by `repoKey`, `createdAt = clock.millis() + index`, one `insertAll`, `SQLiteConstraintException` → `Failed`) per design §4
- [x] 2.3 Extend `SourceRepositoryTest`: export contains only the four fields per entry and no release tag after a completed download, normalisation scenario (" PPSSPP ", `/releases` suffix, `[" Sony ", "sony", "PSP"]`), blank name / http / other host / 21 tags / 31-char tag counted invalid, already-saved entry skipped with the saved Name and panel unchanged, repeated in-file entry counted once, equal names keep file order after an existing one, imported sources have no panel, constraint failure saves nothing and returns `Failed`; verify with `gradlew :app:testDebugUnitTest --tests "*SourceRepositoryTest"`

## 3. Document I/O

- [x] 3.1 Add the `SourcesDocuments` interface and `DocumentRead` result (`Content`, `TooLarge`, `Unreadable`) in `sources/`, and `ContentResolverDocuments` (UTF-8, `openOutputStream(uri, "wt")`, reads at most `MAX_IMPORT_BYTES + 1` bytes, maps `IOException`/`SecurityException` to `Unreadable`, runs on `@IoDispatcher`), bound in a Hilt module in `di/Modules.kt`; verify with `gradlew :app:assembleDebug`
- [x] 3.2 Add an in-memory `FakeSourcesDocuments` under `app/src/test/.../testing/` (and a Hilt test replacement in `androidTest/.../testing/TestModules.kt`) that records writes and serves configured reads, failures and oversized results; verify the existing unit and instrumented test sources still compile with `gradlew :app:compileDebugUnitTestKotlin :app:compileDebugAndroidTestKotlin`

## 4. Settings ViewModel

- [x] 4.1 Add `canExport`, `suggestedExportName()`, `export(uri)`, `import(uri)` and the one-shot `messages` flow (`SettingsMessage`: `Exported`, `ExportFailed`, `Imported`, `ImportFailed`, `InvalidFile`, `NewerVersion`, `FileTooLarge`, `TooManySources`) to `SettingsViewModel`, injecting `SourcesDocuments` and `Clock`, per design §5
- [x] 4.2 Extend `SettingsViewModelTest`: `canExport` false with no sources and true after an add; suggested name `emutoolbox-sources-2026-11-29.json` with a fixed clock; export writes the encoded text and emits `Exported(3)`; write failure emits `ExportFailed`; import emits `Imported(added, alreadySaved, invalid)` with the right counts; `TooLarge` → `FileTooLarge`, not JSON → `InvalidFile`, version 2 → `NewerVersion`, 1001 entries → `TooManySources`, and none of those change the list; each message is delivered once; verify with `gradlew :app:testDebugUnitTest --tests "*SettingsViewModelTest"`

## 5. Settings UI

- [x] 5.1 Add the strings to `res/values/strings.xml`: "More options", "Export sources", "Import sources", the exported, export-failed, import-failed, invalid-file, newer-version, too-large and too-many messages, and `<plurals>` for the added / already-in-the-list / invalid parts of the summary (zero already-saved and invalid parts left out)
- [x] 5.2 In `SettingsScreen.kt`, add the top-bar `MoreVert` button with its `DropdownMenu` (expanded state `rememberSaveable`, "Export sources" `enabled = canExport`), the `CreateDocument("application/json")` and `OpenDocument` launchers (import filter `application/json`, `text/plain`, `application/octet-stream`; a null result does nothing), and a `SnackbarHost` on the `Scaffold` fed from `viewModel.messages` in a `LaunchedEffect`. Keep `SettingsContent` previewable/testable by passing the menu state and callbacks as parameters
- [x] 5.3 Extend `SettingsScreenTest` (androidTest): the menu button is labelled "More options", opening it shows both items, "Export sources" is disabled with an empty list and enabled with a source, tapping outside closes the menu, and choosing an item calls its callback; verify with `gradlew :app:connectedDebugAndroidTest --tests "*SettingsScreenTest"` on an emulator (`ANDROID_SERIAL=emulator-5554`; instrumented runs never target the Pixel 8a, because they wipe its app data)
- [x] 5.4 Update the comment in `res/xml/data_extraction_rules.xml` to say automatic backup and device transfer stay off and only a user-started export leaves the device; verify `gradlew :app:assembleDebug` still passes and the manifest still declares only `INTERNET` (`aapt2 dump permissions` or the merged manifest)

## 6. Documentation and integration

- [x] 6.1 Add an "Export and import sources" section to `README.md` describing the menu, the file format (`format`, `version`, entry fields), the skip-duplicates and skip-invalid behaviour, and that no token or release state is exported; verify the documented JSON example parses with the new codec (add it as a `SourcesFileTest` case)
- [x] 6.2 On an emulator (not the Pixel 8a, whose saved sources this would delete), with a debug build: add three sources (one with tags and pre-releases on), export to Downloads, open the file and check it holds only the four fields per entry, delete all sources, import the file and confirm the summary "3 added" and identical rows; import the same file again and confirm "0 added, 3 already in the list"; rotate during an import and confirm the summary appears once
- [x] 6.3 Run the full suite: `gradlew :app:testDebugUnitTest :app:lintDebug` passes, and `openspec validate add-source-list-export-import --strict` reports the change valid (a `PropertyEscape` lint error in the untracked `local.properties` fails on the starting commit too and is recorded as pre-existing, not fixed here)

## Workflow follow-up

- Sync the `source-management` delta into the main spec and archive the change after review.
- Bump `versionCode` and the patch number of `versionName` in `app/build.gradle.kts` in the implementation commit, as `CLAUDE.md` requires.

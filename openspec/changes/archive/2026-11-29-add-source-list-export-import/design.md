# Design

## Context

- Sources live in Room (`SourceEntity`: `name`, `owner`, `repo`, `url`, `repoKey` (unique), `createdAt`, `tags` (comma-joined), `includePrereleases`). Release state is kept in the `panel` and `release_asset` tables, which cascade from `source`.
- `SourceRepository.add` holds the add rules: trim the name, `parseGitHubSource`, `parseTags` / `tagsWithinLimits`, the duplicate check on `repoKey`, then `dao.insert`. Edits reuse the same functions.
- The Settings screen (`SettingsScreen.kt`) has its own `Scaffold` with a `TopAppBar` (title and drawer icon only) and no `SnackbarHost`. `DetailsScreen` already shows the pattern of a screen-local `SnackbarHostState`.
- The manifest declares only `INTERNET`. `allowBackup="false"`, and `data_extraction_rules.xml` excludes everything.
- `kotlinx.serialization.json` and an injected `java.time.Clock` are already available. Unit tests run on the JVM with `isReturnDefaultValues = true`, so `android.net.Uri` can't be built there.

## Goals / Non-Goals

**Goals:**
- A pure-Kotlin codec for the sources file, testable on the JVM, that lets one bad entry fail on its own without failing the file.
- One validation path. Imported entries go through the same normalisation functions as the add screen.
- No new permissions, no schema change, no migration.

**Non-Goals:**
- Exporting or restoring release state, downloads or the GitHub account.
- Import that overwrites or replaces existing sources (decided: skip duplicates).
- Automatic or cloud backup. Backup stays disabled. Export is only ever started by the user.
- Hosts other than GitHub. The file's `version` field leaves room for that, but no such host is supported here.

## Decisions

### 1. System document pickers (Storage Access Framework)
`SettingsScreen` registers `rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json"))` for export and `OpenDocument()` for import. The import MIME filter is `application/json`, `text/plain` and `application/octet-stream`, because many file providers report `.json` files as octet-stream. A null result (cancelled) does nothing.
- *Why:* works on API 29+ with no storage permission, and lets the user pick any provider (Downloads, Drive, SD card).
- *Alternative rejected:* writing to `Downloads` through `MediaStore`. The user couldn't choose the location, and reading back an arbitrary file still needs a picker.

### 2. A small I/O seam keyed by URI strings
New interface `SourcesDocuments` (in `sources/`):
`suspend fun write(uri: String, text: String)` and `suspend fun read(uri: String, maxBytes: Int): DocumentRead`. `DocumentRead` is one of `Content(text)`, `TooLarge` or `Unreadable`. The production implementation, `ContentResolverDocuments`, parses the string with `Uri.parse`, uses `ContentResolver.openOutputStream(uri, "wt")` / `openInputStream`, runs on the `@IoDispatcher`, and reads at most `maxBytes + 1` bytes to detect oversized files without loading them. It decodes the bytes as UTF-8 and maps `IOException` / `SecurityException` / `FileNotFoundException` to `Unreadable` (read) or a thrown failure the ViewModel reports (write). It's bound in a Hilt module and faked in tests.
- *Why strings:* the ViewModel stays testable on the JVM without Robolectric or a mocking library. The screen passes `uri.toString()`.

### 3. Codec: `domain/SourcesFile.kt`
- **Encode:** `@Serializable` DTOs `SourcesFileDto(format, version, exportedAt, sources: List<SourceEntryDto>)` and `SourceEntryDto(name, source, tags, includePrereleases)`, built field by field from `SourceEntity`. Since the DTO lists exactly these fields, nothing else can leak into the file (token, login, ids, release state). `Json { prettyPrint = true; encodeDefaults = true }`.
- **Decode:** parse to a `JsonElement` first (`Json.parseToJsonElement`). Check the top level by hand: an object, `format == "emutoolbox-sources"`, `version` an integer ≤ `SOURCES_FILE_VERSION` (1), and `sources` an array of ≤ 1000 elements. Then read each element leniently: it must be an object, `name` and `source` JSON strings, `tags` an array of strings, and `includePrereleases` a JSON boolean (not the string `"true"`). A failing element becomes `RawEntry.Invalid`. Unknown keys are ignored because only the named keys are ever read.
- Result type: `SourcesFileParse` = `Ok(entries: List<RawEntry>)` | `NotSourcesFile` | `NewerVersion` | `TooManyEntries`.
- *Why not `decodeFromString<SourcesFileDto>`:* a single wrong type would throw for the whole file, but the spec says to skip that entry and import the rest.

### 4. Repository import and export
- `SourceRepository.exportText(): SourcesExport` reads `dao.getAll()` (already in list order) and encodes it with `exportedAt = Instant.now(clock)`. `SourcesExport` holds the text and the number of sources written, which the "exported" message reports.
- `SourceRepository.import(entries: List<RawEntry>): ImportResult` loads the saved `repoKey`s once. For each valid entry in file order it applies `name.trim()`, `parseGitHubSource`, `parseTags(tags.joinToString(","))` + `tagsWithinLimits`. A tag that itself contains a comma is split by that join, which matches what the add screen would do with the same text. Then it checks the key against saved keys and keys seen earlier in the file, and builds a `SourceEntity` with `createdAt = clock.millis() + index`, so equal names keep file order after existing sources. It counts `added`, `alreadySaved` and `invalid`.
- New DAO method `@Transaction suspend fun insertAll(sources: List<SourceEntity>)` (`@Insert(onConflict = ABORT)`), so the batch is saved all together or not at all. A `SQLiteConstraintException` from a concurrent add becomes `ImportResult.Failed` with nothing saved. `FakeDatabase` gets the same all-or-nothing behaviour.
- New sources get no `panel` row, exactly as a freshly added source does today: their panel appears on the next Refresh (`createMissingPanels`), with no release information and previous version "None".

### 5. ViewModel and messages
`SettingsViewModel` gains `canExport: StateFlow<Boolean>` (sources non-empty), `suggestedExportName(): String` (`"emutoolbox-sources-${LocalDate.now(clock)}.json"`), `export(uri: String)` and `import(uri: String)`. Both run in `viewModelScope`, so they survive rotation. Results go to a `Channel<SettingsMessage>` exposed with `receiveAsFlow()`, so each is delivered exactly once. `SettingsMessage` is one of `Exported(count)`, `ExportFailed`, `Imported(added, alreadySaved, invalid)`, `ImportFailed`, `InvalidFile`, `NewerVersion`, `FileTooLarge`, `TooManySources`. `SettingsScreen` collects it in a `LaunchedEffect` and shows it in a new `SnackbarHost` on its `Scaffold`. The counts use `<plurals>` resources, and the summary leaves out zero counts other than "added".
- *Why local, not the app-wide `UserMessages`:* these results belong to the Settings screen, and `UserMessages` is for messages that have to outlive the screen (download completion).

### 6. Overflow menu
`TopAppBar(actions = …)` gets an `IconButton` with `Icons.Filled.MoreVert` (in material-icons-core), content description "More options", and a `DropdownMenu` with two `DropdownMenuItem`s. "Export sources" is `enabled = canExport`. The menu's expanded state is `rememberSaveable`. Picking an item closes the menu before launching the picker.

### 7. Limits
`MAX_IMPORT_BYTES = 1 * 1024 * 1024` and `MAX_IMPORT_SOURCES = 1000`, as constants next to the codec. The byte cap is enforced in `SourcesDocuments.read` before decoding, and the entry cap in the codec before any entry is read. No name-length limit is added because the add screen has none, and the byte cap already bounds what a file can hold.

## Risks / Trade-offs

- [The user hand-edits the file and gets the types wrong] → that entry is counted as invalid and the rest still import. The summary tells them how many were dropped.
- [A provider reports a `.json` file with an unexpected MIME type and it's greyed out in the picker] → the filter also accepts `text/plain` and `application/octet-stream`. Content is validated anyway, so a looser filter is safe.
- [An exported file sits in shared storage, readable by other apps or synced to cloud] → it holds only source names, public repository URLs and tags. The token is never written. This is the user's explicit choice of location.
- [A concurrent add between the duplicate check and the batch insert] → the unique index aborts the transaction and the user sees "import failed". Retrying the import then skips the conflicting repository.
- [The `data_extraction_rules.xml` comment says the source list stays on the device] → update the comment to say automatic backup and transfer stay off, and only a user-started export leaves the device.

## Migration Plan

No data migration. Room stays at version 3. Rolling back removes the menu, and files the user already exported are simply ignored.

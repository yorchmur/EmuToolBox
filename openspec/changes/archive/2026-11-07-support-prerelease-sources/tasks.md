# Tasks

## 1. Lenient source URL parsing

- [x] 1.1 Extend `parseGitHubSource` in `domain/GitHubSource.kt` to accept the allow-listed suffixes (`releases`, `releases/latest`, `releases/tag/<1+ segments>`, `tree/<1+ segments>`), with an optional trailing `/`, while keeping `.git` valid only without a suffix and still rejecting queries, fragments and empty segments. Update the KDoc. Verify with `GitHubSourceTest` cases for every accepted suffix (including the boxshelf-beta `/releases` and `/releases/tag/v1.82.0-beta.8` URLs) and rejected cases (`/issues`, `/releases/tag`, `/tree`, `/tree/`, `a/b//releases`, `b.git/releases`, `?page=2`, `#readme`).
- [x] 1.2 Add `SourceRepositoryTest` cases showing that a suffix-only Source edit (`…/ppsspp` → `…/ppsspp/releases`) saves the bare URL and keeps release information, and that adding a `/releases` URL saves it normalised.

## 2. Data model and migration

- [x] 2.1 Add `includePrereleases: Boolean` with `@ColumnInfo(defaultValue = "0")` to `SourceEntity`, and add `ONLY_PRERELEASES` to the end of `PanelErrorKind`. Bump `AppDatabase` to version 3 with `AutoMigration(from = 2, to = 3)`. Verify that `./gradlew :app:compileDebugKotlin` succeeds and generates `app/schemas/com.emutoolbox.data.db.AppDatabase/3.json`, then commit that file.
- [x] 2.2 Make `SourceDao.updateRow` / `updateSource` write `includePrereleases`, keeping `repoChanged` based on `repoKey` only. Verify with an `AppDatabaseTest` case where changing only the switch keeps the panel's `latestTag`, `previousTag` and assets.
- [x] 2.3 Add `MigrationTest.migrate2To3KeepsSourcesAndReleaseInformation`, seeding version 2 with tagged sources, a panel and an asset, and asserting that they survive and `includePrereleases` reads 0. Verify with `./gradlew :app:connectedDebugAndroidTest --tests '*MigrationTest*'` on the Pixel 8a.

## 3. Release lookup

- [x] 3.1 Add `draft` and `prerelease` (default `false`) to `ReleaseDto`. Add `@GET("repos/{owner}/{repo}/releases") listReleases(owner, repo, @Query("per_page") perPage)` to `GitHubApi`, and remove `repository` and `RepositoryDto` once they are unused. Verify that the module compiles.
- [x] 3.2 Add `CheckError.OnlyPreReleases` and change `ReleaseChecker.check` to `check(owner, repo, includePrereleases)`. Update `GitHubReleaseChecker` as follows:
  - **Off:** call `releases/latest`. On a 404, call `releases?per_page=1`: a 404 gives `NotFound`, `[]` gives `NoReleases`, and a non-empty list gives `OnlyPreReleases`.
  - **On:** call `releases?per_page=10` and take the first non-draft entry. A 404 gives `NotFound`, and an empty list or drafts only gives `NoReleases`.
  - Rate-limit and network handling stay unchanged.
  - Update the classifier KDoc.

  Verify with `GitHubReleaseCheckerTest` MockWebServer cases:
  - Off, stable present: `v1.9` is chosen.
  - Off, only pre-releases: `OnlyPreReleases`.
  - Off, no releases: `NoReleases`.
  - Off, missing repo: `NotFound`.
  - On, newest pre-release: `v2.0-beta.1` with its assets.
  - On, draft first: the draft is skipped.
  - On, empty list: `NoReleases`.
  - On, 404: `NotFound`.
  - On, rate limited: the reset time is reported.
  - The request paths and `per_page` values are as designed.
- [x] 3.3 Make `RefreshUseCase` pass `source.includePrereleases` to the checker and map `OnlyPreReleases` ↔ `PanelErrorKind.ONLY_PRERELEASES`, both in `RefreshUseCase.kind()` and in `AppsViewModel`. Update the fake checkers in the unit and instrumented test modules (`RefreshUseCaseTest`, `AppsViewModelTest`, `testing/TestModules.kt`). Verify with a `RefreshUseCaseTest` case showing that the flag reaches the checker for each source and that an `OnlyPreReleases` failure is stored and read back as such.
- [x] 3.4 Add the `reason_only_prereleases` string and map it in `AppsScreen`'s reason text. Verify with an `AppsScreenTest` case where a panel with `ONLY_PRERELEASES` shows "check failed" and the only-pre-releases reason.

## 4. Include pre-releases switch

- [x] 4.1 Add `includePrereleases` to `AddSourceUiState` and keep it in `SavedStateHandle`. Prefill it from the saved source on edit, add a setter, and pass it through `SourceRepository.add(…, includePrereleases)` / `update(…, includePrereleases)`. Verify with `AddSourceViewModelTest` cases:
  - The add default is off.
  - Prefill reads the saved value.
  - The value survives recreation from `SavedStateHandle`.
  - The value is passed on save.
  - It does not affect `canAccept`.

  Also verify with `SourceRepositoryTest` that add and update persist it.
- [x] 4.2 Add the "Include pre-releases" row, with supporting text, under Tags in `AddSourceScreen`, using a `Switch` and `Modifier.toggleable(role = Role.Switch)` on the row, and add its strings to `strings.xml`. Verify with `AddSourceTest` / `EditSourceTest` cases:
  - The switch is shown off on Add.
  - Turning it on and saving persists it.
  - The edit screen shows the saved state.
  - The state survives rotation.
  - The switch alone does not enable Accept.
  - The node exposes the label with toggleable state.

## 5. Integration check

- [x] 5.1 Run `./gradlew :app:testDebugUnitTest :app:lintDebug` and `:app:connectedDebugAndroidTest` on the Pixel 8a, and confirm all pass. Then install the debug build and manually check these cases:
  - Adding `https://github.com/sassiestrhihno/boxshelf-beta/releases` with the switch off shows the only-pre-releases reason after Refresh.
  - Turning the switch on and refreshing shows `v1.82.0-beta.8` (or newer) with a downloadable APK in Details.
  - An existing stable source is unchanged.

## Workflow follow-up

- Follow the CLAUDE.md rule to bump `versionCode` and the `versionName` patch number in `app/build.gradle.kts` with each commit.
- Archive the change with `/opsx:archive` after review.

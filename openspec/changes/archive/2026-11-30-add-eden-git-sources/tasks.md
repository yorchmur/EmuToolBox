# Tasks

## 1. Verify the Eden server API (gate)

- [x] 1.1 Checked the live server on 2026-11-30: `/api/v1/version`, `releases/latest` and `releases?limit=` for `eden-emu/eden` and `eden-ci/nightly`, a nonexistent repository, the headers, and the download hosts. The findings are recorded in design.md's "Verified API". They confirmed the Forgejo API, `limit`, the 404 behaviour and the field names, and turned up two differences: assets are hosted on `stable.`/`nightly.eden-emu.dev`, and nightlies have no attached files. Both were folded into design §9–§11 and the specs.

## 2. Host-aware source parsing

- [x] 2.1 In `domain/`, add `RepoHost` (`GITHUB`, `EDEN`, each with its domain, API base URL, display name and page-suffix rule) and replace `GitHubRepo`/`parseGitHubSource` with `RepoRef(host, owner, repo)`/`parseSourceUrl`, per design §1–§2:
  - `url` uses the host's domain
  - `repoKey` is unchanged for GitHub and host-prefixed for Eden

  Update the call sites in `SourceRepository` (add, update, import). Verify with `gradlew :app:compileDebugKotlin`.
- [x] 2.2 Extend `GitHubSourceTest`, renamed to fit the new file, with the spec scenarios:
  - the Eden base URL and its page suffixes (`/releases`, `/releases/latest`, `/releases/tag/x`, `/src/branch/x`), a `.git` ending, and the host in upper case
  - `https://git.eden-emu.dev/eden-ci/nightly/releases` → `https://git.eden-emu.dev/eden-ci/nightly`
  - rejection of `http://git.eden-emu.dev/…`, `codeberg.org`, `eden-emu.dev`, a port, user-info, `/tree/…` on Eden and `/src/branch/…` on GitHub
  - `repoKey` for GitHub unchanged from today and prefixed for Eden
  - all existing GitHub cases still passing

  Verify with `gradlew :app:testDebugUnitTest --tests "*Source*Test"`.

## 3. Database: host column and identity

- [x] 3.1 Add `host` (default `github.com`) to `SourceEntity`, bump `AppDatabase` to version 4 with `AutoMigration(3, 4)`, and commit the exported `app/schemas/.../4.json`. Make `SourceDao` insert/update/insertAll write `host`, and add `host` to the `PanelWithSource` projection. Update `testing/FakeDatabase` to match. Verify with `gradlew :app:assembleDebug` and check that `4.json` exists.
- [x] 3.2 Extend `MigrationTest` (androidTest) to cover 3 → 4. Seed three sources: one with tags, one with pre-releases on, and one with a panel, assets and a completed download. After migrating, check that every row has `host = 'github.com'` and the same `repoKey`, tags, pre-release flag, panel and assets. Verify with `gradlew :app:connectedDebugAndroidTest --tests "*MigrationTest"` on an emulator (`ANDROID_SERIAL=emulator-5554`, never the Pixel 8a).
- [x] 3.3 Extend `SourceRepositoryTest` with:
  - Eden add saved normalised with `host = EDEN`
  - an Eden duplicate in other case or with a suffix is rejected
  - the same owner/repo on both hosts can both be saved
  - a GitHub → Eden edit clears release information and a GitHub panel result for the old key is discarded (`recordSuccess` with the old `repoKey` does nothing)
  - an Eden suffix-only edit keeps release information
  - import accepts an Eden entry, treats a cross-host pair as two sources, and counts a `codeberg.org` entry as invalid

  Verify with `gradlew :app:testDebugUnitTest --tests "*SourceRepositoryTest"`.

## 4. Eden release checker

- [x] 4.1 Add `ForgejoApi` (Retrofit, `releases/latest` and `releases?limit=`, reusing `ReleaseDto`), its `okHttpClient` factory (headers, timeouts, its own `Cache(cacheDir/eden-http, 5 MiB)`, **no** `AuthInterceptor` and no `CachePrivacyInterceptor`) and `ForgejoErrorClassifier`, per design §4–§5. Add the optional `body: String? = null` to `ReleaseDto`. Verify with `gradlew :app:compileDebugKotlin`, and confirm `GitHubReleaseCheckerTest` still passes.
- [x] 4.2 Add `domain/ReleaseNotes.kt` with `extractNoteApkLinks(body): List<ReleaseAsset>`, per design §10. Add `ReleaseNotesTest` covering:
  - the real nightly body (fixture trimmed from `eden-ci/nightly`), giving the standard, optimized and legacy APKs in note order, with AppImage, zsync, ZIP, DMG and torrent links ignored
  - bare and Markdown links, a duplicate URL kept once, and `.APK` in upper case
  - hostile input: `http://` links, `https://evil.com/a.apk`, `https://eden-emu.dev.attacker.net/a.apk`, `https://nightly.eden-emu.dev:8443/a.apk`, `https://u@nightly.eden-emu.dev/a.apk`, `…/a.apk?x=1`, `…/a.apk#f` and `javascript:` are all ignored
  - 25 links capped at 20
  - a 5 MiB body with the only link after 64 KiB gives none
  - a null or empty body gives none

  Verify with `gradlew :app:testDebugUnitTest --tests "*ReleaseNotesTest"`.
- [x] 4.3 Add `CheckError.ServerUnreachable` and `ForgejoReleaseChecker`. It mirrors `GitHubReleaseChecker`'s stable, pre-release (`limit=10`) and 404-explaining (`limit=1`) paths. It uses the attached assets, or the APKs from the notes when no attached asset is an APK or ZIP. It maps every `IOException` to `ServerUnreachable` and a serialization error to `Unknown`. Add `ForgejoReleaseCheckerTest` (MockWebServer, fixtures cut from the real `eden-emu/eden` v0.2.1 and `eden-ci/nightly` answers) covering:
  - stable `v0.2.1` with its attached assets
  - a nightly with no assets whose APKs come from its notes
  - attached assets take precedence over links in the notes
  - pre-release switch on picks the first non-draft
  - stable 404 explained as not found, no releases or only pre-releases (canned)
  - 429 with `Retry-After` → `RateLimited`
  - 500 → `Unknown(500)`
  - a socket timeout or closed connection → `ServerUnreachable`
  - the request paths use `limit`, not `per_page`

  Verify with `gradlew :app:testDebugUnitTest --tests "*Forgejo*Test"`.
- [x] 4.4 Add a unit test that builds the Eden client next to an `ApiCredentials` holding a token, plus the GitHub client with that token, against MockWebServer. It asserts the Eden request carries no `Authorization` header and that the cache directories are distinct. Verify with `gradlew :app:testDebugUnitTest --tests "*TokenScopeTest"`.

## 5. Routing and Refresh

- [x] 5.1 Change `ReleaseChecker.check` to take `RepoHost`, add `RoutingReleaseChecker`, and bind it in `ServicesModule`. Provide `ForgejoApi` as a singleton in `NetworkModule`. Update every fake (`RefreshUseCaseTest`, `AppsViewModelTest`, `androidTest/.../testing/TestModules.kt`). Verify with `gradlew :app:compileDebugUnitTestKotlin :app:compileDebugAndroidTestKotlin`.
- [x] 5.2 In `RefreshUseCase`:
  - pass `source.host`
  - track rate limits per host (design §7)
  - map `ServerUnreachable` to an appended `PanelErrorKind.SERVER_UNREACHABLE`
  - in `AppsViewModel`, map that kind back

  Extend `RefreshUseCaseTest` with:
  - an Eden source routed with `EDEN` and a GitHub source with `GITHUB`
  - APKs taken from the notes are stored as the source's release assets
  - a GitHub rate limit still lets an Eden source be checked, and the reverse
  - a `ServerUnreachable` failure kept with its last known version and persisted

  Verify with `gradlew :app:testDebugUnitTest --tests "*RefreshUseCaseTest" --tests "*AppsViewModelTest"`.

## 6. Choosing among several APKs

- [x] 6.1 In `domain/ApkSelector.kt`, drop the "first APK" fallback from `selectApk`, so it returns the ABI match or the universal APK, else null. Make `downloadCandidates` for non-drivers sources return that single APK, else every APK in asset order (design §11). Update `ApkSelectorTest`:
  - ABI and universal still auto-pick
  - Eden's four `v0.2.1` APKs on an arm64 device give all four in order
  - one APK gives that one
  - ZIPs are still ignored without the Drivers tag
  - two unlabelled GitHub APKs give both

  Verify with `gradlew :app:testDebugUnitTest --tests "*ApkSelectorTest"`.
- [x] 6.2 Extend `DetailsViewModelTest`: a non-drivers source with several unlabelled APKs gives `DownloadAvailability.Choose`, opening the picker starts nothing, choosing one enqueues it, and dismissing leaves the previous version unchanged. Extend `DetailsScreenTest` (androidTest): the Eden `v0.2.1` list shows four files in order and choosing "…-standard.apk" reports the choice. Add the Hilt test `EdenDownloadFlowTest` (androidTest), which needs `MainActivity` and so cannot live in the compose-only `DetailsScreenTest`: from the Apps panel, "Download" lists the four files and choosing "…-standard.apk" starts a download through the fake `Downloader`. Verify with `gradlew :app:testDebugUnitTest --tests "*DetailsViewModelTest"` and `gradlew :app:connectedDebugAndroidTest` (`DetailsScreenTest`, `EdenDownloadFlowTest`) on the emulator.

## 7. User-facing text

- [x] 7.1 Update `res/values/strings.xml` per design §8: the Source hint, the invalid-URL error naming both hosts, the Settings empty text, the rate-limit reasons parameterised by host name, and the new `reason_server_unreachable`. In `AppsScreen`'s reason mapping, use the panel's host for the rate-limit and unreachable reasons. Verify with `gradlew :app:assembleDebug :app:lintDebug`, recording the known pre-existing `local.properties` lint error as pre-existing if it appears.
- [x] 7.2 Extend the UI tests (androidTest):
  - `AddSourceTest`: an Eden URL is accepted, and the invalid-URL error text names github.com and git.eden-emu.dev
  - `AppsScreenTest`: a panel for an Eden source with `SERVER_UNREACHABLE` shows "Couldn't reach git.eden-emu.dev", and an Eden rate-limit panel doesn't mention GitHub
  - `DetailsScreenTest`: "Web" for an Eden source opens its https release URL through the fake `UrlLauncher`

  Verify with `gradlew :app:connectedDebugAndroidTest` on the emulator.
- [x] 7.3 Update `README.md`:
  - a supported sources section with both hosts, giving `eden-emu/eden` (stable) and `eden-ci/nightly` as examples
  - a note that Eden nightly APKs come from links in the release notes
  - a note that "Download" asks which APK when several fit
  - the export/import notes saying `source` may be a git.eden-emu.dev URL

  Verify that the documented example URLs pass `parseSourceUrl` by adding them as cases in the parser test.

## 8. Integration check

- [x] 8.1 On the emulator, with a debug build that has existing GitHub sources from the previous version installed first:
  1. Upgrade, and confirm the sources and panels are unchanged.
  2. Add `https://git.eden-emu.dev/eden-emu/eden` and `https://git.eden-emu.dev/eden-ci/nightly/releases` and tap Refresh. The panels should show `v0.2.1`, or newer, and the latest nightly tag.
  3. Open the stable source's Details. "Web" should open the git.eden-emu.dev release page, and "Download" should show the four APKs. Choose `-standard`, and it should save to Downloads and show up to date on completion.
  4. Open the nightly's Details. "Download" should list the APKs from its notes, and choosing one should download from `nightly.eden-emu.dev`.
  5. Turn on airplane mode and tap Refresh. Eden panels should show "Couldn't reach git.eden-emu.dev" and GitHub panels "no network".
  6. Export and re-import, and confirm both Eden entries round-trip.
- [x] 8.2 Run `gradlew :app:testDebugUnitTest :app:lintDebug` and `openspec validate add-eden-git-sources --strict`. Both should pass, apart from the pre-existing `local.properties` lint error.

## Workflow follow-up

- Sync the `source-management`, `update-checking`, `release-details` and `github-account` deltas into the main specs and archive the change after review.
- Bump `versionCode` and the patch number of `versionName` in `app/build.gradle.kts` in the implementation commit, as `CLAUDE.md` requires.

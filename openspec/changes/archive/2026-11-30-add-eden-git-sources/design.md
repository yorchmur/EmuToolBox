# Design

## Context

See proposal.md for why. This is the current state the design works from:

- **Identity.** A source's identity is its `repoKey` = `lowercase(owner/repo)`. Several things depend on it: the unique index on `source.repoKey`, the duplicate checks in `SourceRepository.add/update/import`, the "repository changed" test (`repo.repoKey != current.repoKey`), and the guard in `PanelDao` (`SAME_REPO`) that discards a result for a repository the source no longer points at.
- **URL parsing.** `parseGitHubSource` in `domain/GitHubSource.kt` is the single parser behind add, edit and import. It hardcodes `github.com`. `GitHubRepo.url` builds `https://github.com/...`.
- **Release checks.** `ReleaseChecker.check(owner, repo, includePrereleases)` is bound to `GitHubReleaseChecker`, which uses one Retrofit client for `api.github.com`. That client carries `AuthInterceptor` (scoped to `api.github.com`), `CachePrivacyInterceptor` and a 10 MiB cache in `cacheDir/github-http`, and the cache is emptied whenever the account changes.
- **Rate limits.** `RefreshUseCase` runs at most 4 checks at once. After the first `RateLimited` result, every source not yet checked is marked rate limited without being checked.
- **Failures.** `PanelErrorKind` is stored by name and is append-only. `AppsScreen` maps each `CheckError` to a reason string. The rate-limit strings say "GitHub".
- **Details.** `DetailsViewModel` already opens only https addresses: the release URL, falling back to `source.url`. It refuses non-https asset URLs. Nothing there is specific to GitHub.
- **Database.** Room is at schema version 3 with exported schemas (`app/schemas`), and both earlier versions used auto-migrations. `MigrationTest` exists in androidTest.
- **Eden server.** git.eden-emu.dev runs Forgejo 17.0.1 behind Cloudflare. This was verified on 2026-11-30; see "Verified API". Its files are not served from git.eden-emu.dev itself. Stable releases attach assets hosted on `stable.eden-emu.dev`. Nightly releases (`eden-ci/nightly`) attach nothing, and link their APKs on `nightly.eden-emu.dev` from the release notes.
- **APK selection.** `ApkSelector.downloadCandidates` already returns a list, and `DetailsViewModel` already shows `DownloadAvailability.Choose` as a file list whenever there is more than one candidate. For non-drivers sources, `selectApk` falls back to the first APK. On Eden that is the ChromeOS build, because the assets come in alphabetical order.

## Goals / Non-Goals

**Goals:**
- Add a second host while leaving every GitHub code path behaving exactly as it does today.
- Keep the identity rule in one place, so duplicates, "same repository" and stale-result discarding all extend to hosts with no extra logic.
- Make "the GitHub token never reaches Eden" a property of how the clients are built, not of a runtime check alone.

**Non-Goals:**
- A general "any Forgejo host" feature, or a user-editable host list.
- Signing in to Eden.
- Detecting whether the phone is offline, as opposed to the server being down (see Decision 6).
- Changing the export file format.

## Decisions

### 1. A closed host enum drives parsing, identity and routing

Add `enum class RepoHost(val domain: String, val apiBaseUrl: String)` with `GITHUB("github.com", "https://api.github.com/")` and `EDEN("git.eden-emu.dev", "https://git.eden-emu.dev/api/v1/")`. Each entry carries its own page-suffix rule:
- GitHub: `releases`, `releases/latest`, `releases/tag/…`, `tree/…`
- Eden: `releases`, `releases/latest`, `releases/tag/…`, `src/branch/…`

`GitHubRepo` becomes `RepoRef(host, owner, repo)`, with `url = "https://${host.domain}/$owner/$repo"`. `parseGitHubSource` becomes `parseSourceUrl`. It looks the URI host up in the enum, ignoring case, so an unknown host means invalid. Everything else stays as it is: the scheme, port, user-info, query, fragment, segment and `.git` rules.

*Why:* the allow-list is the enum, so adding a host later is one entry plus a checker. *Alternative:* a configurable host list. Rejected because the user chose an exact allow-list, and a list would let imported files point the app at arbitrary servers.

### 2. `repoKey` gets a host prefix only for non-GitHub hosts

`repoKey` is `lowercase(owner/repo)` for GitHub, unchanged, and `lowercase(domain/owner/repo)` otherwise, for example `git.eden-emu.dev/eden-emu/eden`. Because every identity check already compares `repoKey`, all of these work with no new logic:
- duplicates across hosts
- a host change counting as a repository change
- `SAME_REPO` discarding stale results after a host edit
- import de-duplication

The two key shapes can't collide: a GitHub key has exactly one `/`, a prefixed key has two.

*Alternative:* prefix every key, GitHub included. Rejected because it needs a hand-written migration that rewrites every row's unique key, all for the sake of uniformity.

### 3. A `host` column, auto-migrated

Add `@ColumnInfo(defaultValue = "github.com") val host: String = "github.com"` to `SourceEntity`, bump to schema 4 with `AutoMigration(from = 3, to = 4)`, and export `4.json`. Existing rows become GitHub sources, and their keys and release information are untouched. `SourceDao.updateSource` and `insert/insertAll` write `host`. The `PanelWithSource` projection adds `host`, so the Apps reason text can name the right server.

*Alternative:* derive the host from `url` or from the `repoKey` prefix. Rejected because an explicit column keeps routing and queries simple, and costs only an auto-migration.

### 4. A routing `ReleaseChecker` and a separate Eden client

The signature becomes `ReleaseChecker.check(host: RepoHost, owner, repo, includePrereleases)`. `RoutingReleaseChecker` is bound in `ServicesModule` and sends each call to `GitHubReleaseChecker`, which is otherwise unchanged and ignores the host, or to the new `ForgejoReleaseChecker`.

The Eden side gets its own Retrofit interface, `ForgejoApi`:
- `GET repos/{owner}/{repo}/releases/latest` for the stable path
- `GET repos/{owner}/{repo}/releases?limit=N` for the pre-release path (`limit=10`) and to explain a stable 404 (`limit=1`). This mirrors `GitHubReleaseChecker` exactly. Forgejo ignores `per_page`, which is confirmed, so the parameter must be `limit`.
- `ReleaseDto`/`AssetDto` are reused, since the verified field names match. `ReleaseDto` gains an optional `body: String? = null`. GitHub answers also have a `body`, but the GitHub checker never reads it.

Its `OkHttpClient` comes from a new factory:
- `Accept: application/json` and the same User-Agent
- the same timeouts
- its own `Cache(cacheDir/eden-http, 5 MiB)`
- **no `AuthInterceptor` and no `CachePrivacyInterceptor`**, so no code path can attach the GitHub token, and no account change touches this cache

*Alternative:* one shared client with host-conditional interceptors. Rejected because it would make token scoping depend on a runtime host check alone. `AuthInterceptor` keeps its host check as a second layer.

### 5. Eden error classification

`ForgejoErrorClassifier` mirrors the pure GitHub one:
- `2xx` → Ok
- `404` → NotFound
- `429`, or `403` with `X-RateLimit-Remaining: 0` → `RateLimited(resetAt)`, from `Retry-After` seconds or `X-RateLimit-Reset`
- anything else → `Unknown(code)`

The 404 rules (missing repository vs no releases vs only pre-releases) are kept, provided task 1 confirms Forgejo's `releases/latest` returns 404 when there is no stable release.

### 6. Connection failures on Eden become "server unreachable"

Add `CheckError.ServerUnreachable` and append `PanelErrorKind.SERVER_UNREACHABLE`. `ForgejoReleaseChecker` maps **every** `IOException` to it, including `UnknownHostException`, `ConnectException`, `SocketTimeoutException` and `SSLException`. `GitHubReleaseChecker` keeps mapping `IOException` to `NoNetwork`. The panel reason reads "Couldn't reach git.eden-emu.dev", with the domain taken from the panel's `host`.

*Alternative:* query `ConnectivityManager` and say "no network" when offline. Rejected: it adds a permission-free but platform-dependent check, and the spec accepts the server-unreachable reason when offline.

### 7. Rate limits are tracked per host

`RefreshUseCase` swaps its single `AtomicReference<RateLimited?>` for one per `RepoHost`, for example a `ConcurrentHashMap<RepoHost, RateLimited>`. A GitHub limit only short-circuits GitHub sources. The rate-limit reason string takes the host's display name: "GitHub limit reached" for GitHub, "git.eden-emu.dev limit reached" for Eden.

### 8. Strings

- Source hint: `https://github.com/owner/repo or https://git.eden-emu.dev/owner/repo`
- Invalid-URL error: "Enter an https repository URL on github.com or git.eden-emu.dev, such as https://github.com/owner/repo"
- Settings empty text: "No sources yet. Tap Add to watch a repository."
- Rate-limit reasons: parameterised by host name
- New reason: `reason_server_unreachable` ("Couldn't reach %1$s")

The GitHub account section is unchanged.

### 9. Web is unchanged; download hosts are not git.eden-emu.dev

`DetailsViewModel` already opens only https URLs and falls back to the saved repository URL, which is now host-correct. Release `html_url` values are `https://git.eden-emu.dev/<owner>/<repo>/releases/tag/<tag>`.

Download URLs point at other hosts: `https://stable.eden-emu.dev/<tag>/<file>` for attached assets, and `https://nightly.eden-emu.dev/<tag>/<file>` for links in the notes. Both are served by Cloudflare with `Content-Type: application/vnd.android.package-archive`. The download rule stays "https only", with no host check for attached assets, the same as GitHub's CDN URLs today. Links taken from the notes do get a host check, because the notes are free text (§10).

### 10. APK links from release notes, read in the Eden checker

`ForgejoReleaseChecker.toRelease()` uses the attached assets. When none of them is an APK or ZIP, it adds the APKs from `extractNoteApkLinks(body)`, a pure function in `domain/ReleaseNotes.kt`. `RefreshUseCase` stays host-agnostic: it stores whatever `Release.assets` holds, as it does today. GitHub never reads notes, because the call only exists in the Eden checker.

`extractNoteApkLinks`:
- reads at most the first 64 KiB of `body`, by characters, before matching
- finds candidates with a simple `https://[^\s()<>\[\]"']+` scan, which covers Markdown `[text](url)` and bare URLs
- parses each candidate with `java.net.URI` and keeps it only when:
  - the scheme is `https`
  - the host is `eden-emu.dev` or ends in `.eden-emu.dev`, compared in lower case, so `eden-emu.dev.attacker.net` fails
  - there is no port, user-info, query or fragment
  - the raw path ends in `.apk`, ignoring case
- names each file after the last path segment, which `FileNames` sanitises later
- drops duplicate URLs, keeps note order, and stops after 20 links

*Alternative:* scrape the HTML release page. Rejected because it is heavier, more fragile, and the API body already holds the same links. *Alternative:* allow `.zip` from notes for Drivers sources. Rejected because nightly notes link Windows builds as ZIPs.

### 11. Several APKs with no clear fit → let the user choose

In `downloadCandidates`, a non-drivers source returns the ABI match or the "universal" APK when there is one, as a single item. Otherwise it returns **all** APKs in asset order. A single APK still downloads directly, and two or more reach the existing `Choose` list and picker. `selectApk` loses its "first APK" fallback and can return null when nothing fits. No new UI is needed: the list, its rotation handling and dismiss behaviour already exist for drivers sources. This changes behaviour for GitHub sources with several unlabelled APKs too, which is intended (see the release-details delta).

## Risks / Trade-offs

- **[Forgejo's "only pre-releases" 404 was not observed live]** No Eden repository without a stable release was found. → The existing "explain the 404" logic is kept and tested with canned answers. If Forgejo behaves differently, only `ForgejoReleaseChecker` changes.
- **[The nightly notes format changes]** for example the links move hosts or become relative. → The panel still shows the new version, and "Download" shows the no-APK note with "Web" available, so the user can still get the file. Adding a host later is a one-line allow-list change.
- **[A link in the notes is malicious]** → Only https links to `eden-emu.dev` hosts ending in `.apk` are kept, and the scan size and link count are capped (§10). The app never installs anything, so the user still installs from Downloads.
- **[Caching is weak]** The server sends `Cache-Control: public, max-age=180` and no ETag, and its `Last-Modified` equals the response time. → Repeat Refreshes within 3 minutes are served from the cache, and after that it is a full refetch. The release list call is small, so this is acceptable.
- **[The server can't be reached from some networks]** It timed out once from the planning machine, then answered through Cloudflare. → Panels show "Couldn't reach git.eden-emu.dev" and keep their last known version. GitHub sources are unaffected.
- **[An offline phone shows "couldn't reach git.eden-emu.dev" instead of "no network"]** → Accepted by the user. The GitHub panels next to it still say "no network", which makes the cause clear.
- **[Older app versions read an export containing Eden entries]** → They count those entries as invalid and skip them, without failing the file, so format version 1 can stay.
- **[A future refactor shares one OkHttp client]** → A unit test asserts the Eden request has no `Authorization` header while credentials hold a token. `AuthInterceptor` keeps its host check.
- **[A redirect target is not https]** → DownloadManager's own behaviour applies, the same as for GitHub. Cleartext is still blocked app-wide by `network_security_config.xml`.

## Migration Plan

- Room `AutoMigration(3 → 4)` adds `source.host TEXT NOT NULL DEFAULT 'github.com'`. No data is rewritten. `MigrationTest` covers 3 → 4 with sources that have tags, pre-releases, a panel and a completed download.
- Rollback: an older APK can't be installed over this one, because `versionCode` only goes up. A user would have to uninstall, losing local data. The export file stays readable, except for Eden entries.

## Verified API

Checked with curl on 2026-11-30.

- **Server:** `GET /api/v1/version` → `{"version":"17.0.1+gitea-1.22.0"}`, which is Forgejo 17.0.1 with the Gitea 1.22 API. It sits behind Cloudflare.
- **Release list:** `GET /api/v1/repos/{owner}/{repo}/releases?limit=N` returns newest first. `limit` and `page` work. `per_page` is ignored, and the default of 30 is returned instead. The answer carries `Link` (next/last) and `x-total-count` headers.
- **Latest release:** `GET …/releases/latest` returns 200 with the newest stable release.
- **Missing repository:** 404 for both `latest` and the list, with the body `{"message":"The target couldn't be found.", …}`.
- **Release fields:** `id`, `tag_name`, `target_commitish`, `name`, `body`, `url`, `html_url`, `tarball_url`, `zipball_url`, `hide_archive_links`, `upload_url`, `draft`, `prerelease`, `created_at`, `published_at`, `author`, `assets`, `archive_download_count`. Asset fields include `name`, `size` and `browser_download_url`.
- **Headers:** `Cache-Control: public, max-age=180`, with `Last-Modified` equal to the response time. There was no `ETag` and no `X-RateLimit-*`. Any rate limit would come from Cloudflare (429).
- **`eden-emu/eden` (stable):** the latest release is `v0.2.1`, published 2026-06-01. `-rc` tags are published with `prerelease: false`. Releases attach 35–40 assets on `https://stable.eden-emu.dev/<tag>/…`. The Android assets are `Eden-Android-v0.2.1-chromeos.apk`, `-legacy.apk`, `-optimized.apk` and `-standard.apk`, with no ABI in the names, listed alphabetically.
- **`eden-ci/nightly`:** 155 releases, all with `prerelease: false` and **0 attached assets**. Tags look like `v1795995219.ef22d01ad2` and names like "Eden Nightly - Nov 29 2026". The `body` Markdown links `https://nightly.eden-emu.dev/<tag>/Eden-Android-<hash>-standard.apk`, `-optimized.apk` and `-legacy.apk`, along with Linux AppImages and zsync files, Windows ZIPs, and a DMG and torrent. A HEAD request on the APK returned 200, `application/vnd.android.package-archive`, 28.8 MB.

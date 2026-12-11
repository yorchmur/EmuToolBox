# Design

## Context

See `proposal.md` for motivation and scope. EmuToolBox is a single-module Android app (Kotlin, Jetpack Compose, Material 3, Navigation Compose with `@Serializable` routes, Hilt, Room v4 with exported schemas and `AutoMigration`s, Retrofit + OkHttp + `kotlinx.serialization`). Key existing constraints that shape this design:
- `AppShell.kt` hosts a `ModalNavigationDrawer` with `navigateTopLevel` popping up to `Apps`; drawer gestures are enabled only on top-level destinations.
- `SettingsScreen.kt` renders `GitHubAccountSection` in a non-scrolling `Column` above the scrollable `LazyColumn` of sources.
- `KeystoreTokenStore` encrypts the GitHub token with AES-256-GCM in the Android Keystore, and `network_security_config.xml` forbids cleartext traffic (`cleartextTrafficPermitted="false"`).
- `gradle/libs.versions.toml` has no image-loading library and only `material-icons-core` (no `material-icons-extended`).
- The RetroAchievements Web API (`https://retroachievements.org/API/`) is read-only (`GET` only), authenticates via query parameters (`y=<webApiKey>`), has no global text-search endpoint (only per-console game lists), and has no write endpoint for favorites.

## Goals / Non-Goals

**Goals:**
- Keep RetroAchievements credentials completely isolated from GitHub and Eden networking, encrypted via Android Keystore, and never written to an OkHttp disk cache or exposed in UI/logs/exports.
- Provide responsive per-console game search backed by a local Room cache, Game Details with game icons, achievement badges, and user unlock status, expandable achievement descriptions, full-screen tracking with scrollable comments, and persistent local favorite games and achievements.
- Follow the existing Game Boy visual theme, Hilt DI + fake test module pattern, and Room auto-migration discipline.

**Non-Goals:**
- Writing favorites or "Want to Play" entries back to `retroachievements.org` (unsupported by the read-only Web API).
- Global cross-console scraping or background indexing of all consoles at once.
- Submitting achievement unlocks, emulator ROM hashing, or Rich Presence integration.
- Rendering HTML or WebView content for achievement descriptions or community comments.

## Decisions

### 1. Dedicated Keystore-backed credentials store for RetroAchievements
- **Decision**: Introduce a dedicated `RetroAchievementsCredentialStore` interface (backed by a Keystore AES-256-GCM implementation using its own SharedPreferences file `retroachievements_account` and Keystore key alias `retroachievements_api_key`) and a `@Singleton` `RetroAchievementsCredentials` holder exposing `StateFlow<RetroAchievementsAccount?>` and `StateFlow<Boolean>` (`loaded`), mirroring `GitHubCredentials`.
- **Rationale**: Keeps GitHub and RetroAchievements lifecycles independent (signing out of one never touches the other) and avoids coupling `GitHubCredentials`'s `TokenStore` binding in `AccountModule` / `InMemoryAccountModule`.
- **Alternatives considered**: Reusing one `TokenStore` with a combined payload (rejected — couples sign-out and corruption recovery across unrelated services).

### 2. Separate OkHttp client with NO HTTP disk cache for RetroAchievements API
- **Decision**: Provide a dedicated `RetroAchievementsApi` Retrofit client (`https://retroachievements.org/API/`) with its own `OkHttpClient` that attaches **no** OkHttp `Cache`, disables cross-host credential forwarding, and uses a `RetroAchievementsAuthInterceptor` scoped strictly to `request.url.host == "retroachievements.org"`.
- **Rationale**: Unlike GitHub's `Authorization` header (handled by `CachePrivacyInterceptor`), RetroAchievements authenticates via the `y` query parameter. OkHttp's disk `Cache` writes request URLs in plaintext to disk journal/header files, which would leak the Keystore-encrypted Web API key. Avoiding OkHttp disk cache completely eliminates that leak while Room caches structured console and game data without any credentials.
- **Endpoints**:
  - `API_GetUserProfile.php` (`u`, `y` passed explicitly during sign-in verification so credentials are verified before saving).
  - `API_GetConsoleIDs.php` (`a=1&g=1` — active gaming systems only).
  - `API_GetGameList.php` (`i=<consoleId>&f=1` — games with achievement sets).
  - `API_GetGameInfoAndUserProgress.php` (`g=<gameId>&u=<username>` — game metadata, achievement definitions, and user unlock timestamps).
  - `API_GetComments.php` (`t=2&i=<achievementId>&o=<offset>&c=<count>` — achievement wall comments, paginated in chunks of 100).
- **401 handling**: If an interceptor-authenticated call receives HTTP 401, `RetroAchievementsCredentials.invalidate(apiKey)` clears stored credentials and surfaces an authentication-expired error so the UI transitions cleanly to the signed-out prompt.
- **Alternatives considered**: Adding a custom OkHttp cache scrubbing query parameters (rejected — brittle and unnecessary when Room already caches console/game lists cleanly).

### 3. Coil (`coil3`) for HTTPS game icons and achievement badges
- **Decision**: Add `coil-compose` and `coil-network-okhttp` to `gradle/libs.versions.toml` and `app/build.gradle.kts`, configured with a separate credential-free `OkHttpClient` (and its own bounded disk cache in `context.cacheDir/ra-media`, safe because `media.retroachievements.org` takes no credentials). Update `about_technologies` in `strings.xml` to include `Coil`.
- **URL construction**: Normalize relative icon/badge paths strictly onto `https://media.retroachievements.org/...` (game icon `https://media.retroachievements.org<imageIcon>`, earned badge `https://media.retroachievements.org/Badge/<badgeName>.png`, locked badge `https://media.retroachievements.org/Badge/<badgeName>_lock.png`), rejecting absolute URLs to other hosts or path traversal.
- **Alternatives considered**: Hand-rolled `BitmapFactory` + `LruCache` (rejected — poor memory management, no Compose lifecycle cancellation, and harder placeholder/error handling).

### 4. Room schema v5 with `AutoMigration(from = 4, to = 5)`
- **Decision**: Bump `AppDatabase` from version 4 to version 5, keeping `source`, `panel`, and `release_asset` untouched, and adding four tables accessed through a new `RetroAchievementsDao`:
  - `ra_console` (`id: Int` PK, `name: String`, `iconUrl: String?`, `updatedAt: Long`)
  - `ra_game` (`id: Int` PK, `consoleId: Int`, `title: String`, `consoleName: String`, `imageIcon: String?`, `numAchievements: Int`, `points: Int`, `cachedAt: Long`; index on `consoleId`)
  - `ra_favorite_game` (`gameId: Int` PK, `title: String`, `consoleName: String`, `imageIcon: String?`, `addedAt: Long`)
  - `ra_favorite_achievement` (`achievementId: Int` PK, `gameId: Int`, `gameTitle: String`, `consoleName: String`, `title: String`, `description: String`, `badgeName: String?`, `points: Int`, `addedAt: Long`; index on `gameId`)
- **Rationale**: Storing favorites in dedicated tables separate from `ra_game` ensures refreshing or clearing cached platform catalogs never deletes a user's favorited games or achievements, and `ra_favorite_achievement` holds enough metadata to render Favorites and enter Tracking mode even before loading full Game Details.
- **Alternatives considered**: Adding `isFavorite` columns to `ra_game` (rejected — refreshing a console's game catalog or purging cache could clobber favorites).

### 5. Compact Settings integration and feature package structure
- **Decision**:
  - Place `RetroAchievementsAccountSection` in `SettingsScreen.kt` directly below `GitHubAccountSection` and above the `Add` button, using the same single-row status + Sign in / Sign out button layout, with a modal `RetroAchievementsSignInDialog` for Username + masked Web API key (using `gameBoyTextFieldColors()`).
  - Add a new `com.emutoolbox.retroachievements` package containing:
    - `RetroAchievementsScreen` + `RetroAchievementsViewModel` (signed-out gate, `Search` / `Favorites` two-option toggle, console picker + refresh + search field + game results, and Favorites sections for games & achievements).
    - `GameDetailsScreen` + `GameDetailsViewModel` (game header + favorite game toggle + achievement list with expandable description, Track icon, and Favorite icon).
    - `AchievementTrackingScreen` + `AchievementTrackingViewModel` (full-screen layout with top back button, `FLAG_KEEP_SCREEN_ON` managed via `DisposableEffect`, achievement badge/title/description, and scrollable plain-text comments with pagination & retry).
  - Add `@Serializable` routes in `Routes.kt`: `RetroAchievements`, `RetroAchievementsGame(val gameId: Int)`, and `RetroAchievementsTrack(val achievementId: Int, val gameId: Int, val title: String, val description: String, val badgeName: String?)`.
  - Introduce a `RetroAchievementsService` interface bound in `ServicesModule` (and replaced with a deterministic fake in `FakeServicesModule` for instrumented tests), matching `ReleaseChecker`.
  - Use custom lightweight vector drawables in `res/drawable/` for any icons not present in `material-icons-core` (e.g., trophy/gamepad, track/visibility, star/favorite outline) instead of pulling in `material-icons-extended`.

## Risks / Trade-offs

- **RA PHP JSON quirk for empty achievements** → `API_GetGameInfoAndUserProgress.php` returns `"Achievements": []` (JSON array) instead of `{}` (JSON object) for games with no achievements. Mitigation: decode `Achievements` with a custom `KSerializer` that accepts both a JSON object map and an empty JSON array.
- **RA rate limiting (HTTP 429)** → Repeated refreshes or rapid navigation could trigger throttling. Mitigation: cache console lists and per-console game lists in Room so searches run locally, avoid redundant network calls on rotation via `ViewModel` state, and show a clear rate-limit error with Retry.
- **Large console game lists (thousands of titles)** → Platforms like PS1 or NES have thousands of games. Mitigation: filter via Room `LIKE` query or background dispatcher, render in `LazyColumn` with stable keys (`game.id`), and filter to `f=1` (games with achievements).
- **Sensitive query parameter exposure** → Passing `y=<apiKey>` in query strings risks leakage in exceptions or caches. Mitigation: no OkHttp disk cache on the RA client, custom error classifier that never includes raw URLs or `Throwable.message` verbatim in UI strings, and host-checked interceptor.
- **Settings vertical space on small screens** → Adding a second account section above the `LazyColumn` uses extra height. Mitigation: keep both account sections compact (single status + button row each) and collect credentials inside a dialog rather than inline fields.

## Migration Plan

- `AppDatabase` version increments from `4` to `5` with `AutoMigration(from = 4, to = 5)` and exported schema `app/schemas/com.emutoolbox.data.db.AppDatabase/5.json`.
- Because only new tables (`ra_console`, `ra_game`, `ra_favorite_game`, `ra_favorite_achievement`) are added, existing user tables (`source`, `panel`, `release_asset`) require no data transformation and remain completely intact.
- Verified with a new `migrate4To5KeepsExistingSourcesAndPanels` instrumented test in `MigrationTest.kt`.

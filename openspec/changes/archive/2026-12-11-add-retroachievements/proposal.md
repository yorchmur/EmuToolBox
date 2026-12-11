# Proposal

## Why

EmuToolBox currently tracks emulator releases across GitHub and Eden's git server, but players using emulators often also use RetroAchievements (`retroachievements.org`) to browse achievement sets, check achievement guides/comments while playing, and keep track of games and achievements they care about. Integrating RetroAchievements directly into EmuToolBox brings achievement browsing, tracking, and local favorites into the same retro-styled companion app without switching to a browser.

## What Changes

- Add a **RetroAchievements** top-level destination to the navigation drawer, placed below **Apps** and above **Settings** (**BREAKING** for the existing drawer requirement that specifies exactly three entries).
- Add a **RetroAchievements account** section on the **Settings** screen (below the GitHub account section and above **Add**) where the user authenticates with their RetroAchievements username and Web API key via a sign-in dialog, validated against `retroachievements.org` and stored encrypted in the Android Keystore.
- Add the **RetroAchievements** screen with two options: **Search** and **Favorites**:
  - **Search**: Choose a console/platform, load and cache its game catalog from RetroAchievements, and filter matching games displaying their title, icon, and platform.
  - **Game Details**: Open a game from Search or Favorites to view game metadata (title, platform, icon/box art, progress summary), toggle the game as a local favorite, and browse its list of achievements with badges, points, and user unlock status.
  - **Achievement Details & Actions**: Tap an achievement to reveal its description along with a **Track** icon and a **Favorite** icon (storing favorite achievements locally on-device, since the RetroAchievements Web API is read-only).
  - **Achievement Tracking (Full-Screen)**: Tap the **Track** icon to enter a distraction-free full-screen view displaying the achievement badge, title, description, and scrollable community comments (`API_GetComments.php?t=2`), with a back button (and system Back) to exit tracking mode and keep-screen-on behavior while open.
  - **Favorites**: Show locally saved favorite games (tapping opens Game Details) and locally saved favorite achievements (tapping opens Game Details or Tracking mode, with unfavorite support).
- Add Coil (`coil-compose` + `coil-network-okhttp`) for HTTPS loading of game icons and achievement badges, and update the **About** screen (technologies list, privacy summary, credential-exclusion rules, and disclaimer) and **Settings** export-privacy guarantee to cover RetroAchievements.

## Capabilities

### New Capabilities
- `retroachievements-account`: Managing RetroAchievements username and Web API key authentication from Settings, validating credentials against `retroachievements.org`, encrypting the Web API key with Android Keystore, isolating credentials strictly to `retroachievements.org`, and preventing key leaks to HTTP caches, logs, exports, or About.
- `retroachievements`: Browsing RetroAchievements games by console/platform, viewing game details and achievement sets with icons/badges and unlock status, expanding achievement descriptions, entering full-screen achievement tracking with scrollable comments, and managing local on-device favorite games and favorite achievements.

### Modified Capabilities
- `app-shell`: Add "RetroAchievements" to the navigation drawer between "Apps" and "Settings" (four entries total), specify Back-to-Apps behavior from RetroAchievements, add Coil to About's technologies list, update About's privacy summary and credential-exclusion requirements to include RetroAchievements, and mention RetroAchievements in the About disclaimer.
- `source-management`: Extend the export-privacy requirement so exported sources files never include RetroAchievements credentials (username or Web API key), and note the RetroAchievements account section on Settings alongside GitHub account.
- `visual-theme`: Apply the Game Boy screen-green text field styling and flat Game Boy palette rules to the RetroAchievements credential and search inputs and full-screen tracking view.

## Impact

- **UI & Navigation**: `shell/Routes.kt`, `shell/AppShell.kt`, `sources/SettingsScreen.kt`, `sources/SettingsViewModel.kt`, `about/AboutScreen.kt`, `res/values/strings.xml`, plus a new `retroachievements/` feature package (main Search/Favorites screen, Game Details screen, full-screen Tracking screen, ViewModels, and UI state).
- **Account & Security**: New Keystore-backed `RetroAchievementsTokenStore` and `RetroAchievementsCredentials` in `data/account/`; dedicated RetroAchievements OkHttp client with **no** OkHttp disk cache (preventing the `y` query-parameter API key from being written to disk in plaintext) and host-scoped auth interceptor.
- **Networking & Images**: New `RetroAchievementsApi` (Retrofit + `kotlinx.serialization`) for `https://retroachievements.org/API/` (`API_GetUserProfile.php`, `API_GetConsoleIDs.php`, `API_GetGameList.php`, `API_GetGameInfoAndUserProgress.php`, `API_GetComments.php`), plus Coil (`coil3`) image loading configured over HTTPS for `https://media.retroachievements.org/`.
- **Persistence**: `AppDatabase` bumped from schema version 4 to version 5 with `AutoMigration(from = 4, to = 5)`, exported schema `5.json`, and new Room tables for cached consoles/games and local favorite games and achievements.
- **Tests**: Unit tests for RA API client/auth/error handling/ViewModels/repositories, Room 4 → 5 migration test in `MigrationTest.kt`, and instrumented tests updating `NavigationTest.kt`, `AboutScreenTest.kt`, and adding RetroAchievements account and UI flow tests.

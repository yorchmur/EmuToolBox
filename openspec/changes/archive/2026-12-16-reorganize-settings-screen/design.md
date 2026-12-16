# Design

## Context

See [proposal.md](proposal.md) for motivation and scope. Currently, EmuToolBox has a single top-level `Settings` route in `com.emutoolbox.shell.Routes` backed by `SettingsScreen` and `SettingsViewModel` in `com.emutoolbox.sources`. That single screen renders the GitHub account section, RetroAchievements account section, Add button, source list, and a top-bar overflow menu for Export/Import. Four other screens (`AppsScreen`, `RetroAchievementsScreen`, `GameDetailsScreen`, `AchievementTrackingScreen`) expose an `onOpenSettings` callback wired in `AppShell.kt` to `navigateTopLevel(Settings, destination)`.

The app already follows a consistent sub-screen pattern for `About` → `Licenses` and `RetroAchievements` → `RetroAchievementsGame`: child routes are `@Serializable` data objects/classes in `Routes.kt`, show an `ArrowBack` icon in their `TopAppBar`, have drawer swipe gestures disabled in `ModalNavigationDrawer`, and pop back with `navController.popBackStack()`.

## Goals / Non-Goals

**Goals:**
- Introduce a two-level Settings hierarchy (`Settings` hub → `SettingsCredentials` and `SettingsSources`) using Jetpack Navigation Compose with the same sub-screen conventions as `Licenses`.
- Decouple credentials state/lifecycle from sources CRUD/import/export state/lifecycle by splitting `SettingsViewModel` into `CredentialsViewModel` and `SourcesSettingsViewModel`.
- Keep the first-level Settings hub stateless, offline, and free of Keystore/Room reads.
- Route contextual "Open Settings" buttons directly to the relevant sub-screen while keeping `Settings` on the back stack beneath it.

**Non-Goals:**
- Changing credential storage, encryption, OAuth/API flows, Room schema, or source JSON import/export format.
- Adding dynamic status summaries (signed-in usernames or source counts) to the first-level Settings cards.
- Moving source files out of `com.emutoolbox.sources` into a new package.

## Decisions

### 1. Routes and Back-Stack Behavior
- **Decision**: Keep `@Serializable data object Settings` as the top-level drawer destination and add `@Serializable data object SettingsCredentials` and `@Serializable data object SettingsSources` in `Routes.kt`. Keep `AddSource(sourceId)` pushed directly from `SettingsSources`.
- **Rationale**: Mirrors `About` → `Licenses` cleanly. `AppShell.kt`'s existing check `gesturesEnabled = onApps || onRetroAchievements || onSettings || onAbout` automatically disables drawer swipe on both Settings sub-screens and `AddSource`.
- **Contextual "Open Settings" helper**: Add `NavHostController.openSettingsSubScreen(subRoute: Any, current: NavDestination?)` in `AppShell.kt`, which runs `navigateTopLevel(Settings, current)` followed by `navigate(subRoute) { launchSingleTop = true }`.
  - `Apps` empty state calls `openSettingsSubScreen(SettingsSources, destination)`.
  - `RetroAchievements`, `RetroAchievementsGame`, and `RetroAchievementsTrack` call `openSettingsSubScreen(SettingsCredentials, destination)`.
  - Back stack is always `Apps` → `Settings` → `<subRoute>`, so Back from the sub-screen goes to `Settings`, and Back again returns to `Apps`.
- **Alternative considered**: Navigating directly to the sub-screen without `Settings` beneath it, or opening the first-level hub for all shortcuts. Rejected because users coming from Apps or RetroAchievements want to act immediately without an extra tap, while keeping `Settings` beneath the sub-screen preserves a predictable Back path to discover the other Settings section.

### 2. Split ViewModels and Screens
- **Decision**:
  - Refactor `SettingsScreen.kt` to render only the first-level Settings hub (`SettingsScreen` / `SettingsContent`) with no ViewModel.
  - Create `CredentialsSettingsScreen.kt` + `CredentialsViewModel.kt` owning `GitHubCredentials`, `GitHubAuth`, `RetroAchievementsCredentials`, and `RetroAchievementsAuth`.
  - Create `SourcesSettingsScreen.kt` + `SourcesSettingsViewModel.kt` owning `SourceRepository`, `SourcesDocuments`, `Clock`, `sources`, `canExport`, and one-shot `SettingsMessage` export/import snackbar messages.
  - Reuse `GitHubAccountSection.kt` and `RetroAchievementsAccountSection.kt` unchanged inside `CredentialsSettingsScreen`.
- **Rationale**: Each sub-screen has an independent Hilt ViewModel scoped to its navigation back-stack entry. Opening `Settings` or `Sources` no longer triggers Keystore decryption; backing out of `Credentials` cancels any active GitHub device-code polling or RetroAchievements validation job cleanly; rotating on either sub-screen preserves its ViewModel, dialogs, and in-flight export/import jobs.
- **Alternative considered**: Keeping a single `SettingsViewModel` shared via parent back-stack entry (`navController.getBackStackEntry<Settings>()`). Rejected because it couples unrelated dependencies, eagerly runs Keystore reads when opening the hub or Sources, and keeps polling jobs alive after leaving Credentials.

### 3. First-Level Settings Hub UI and Theme
- **Decision**: Render "Credentials" and "Sources" in that order inside a vertical `Column` (16dp padding, 12dp spacing) as flat Material 3 `Card`s matching `AppsScreen` and `RetroAchievementsScreen`:
  - `shape = MaterialTheme.shapes.medium` (6dp, within the 8dp cap), `containerColor = MaterialTheme.colorScheme.surfaceVariant` (Game Boy frame grey), `elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)`.
  - Each card contains a `Row` with a `Column(Modifier.weight(1f))` holding the title (`titleMedium`) and static subtitle (`bodySmall`, `onSurfaceVariant`), plus a trailing chevron icon (`Icons.AutoMirrored.Filled.KeyboardArrowRight` from `material-icons-core`, no new icon dependency).
  - Stable test tags: `"settings_option_credentials"` and `"settings_option_sources"`.
  - First-level `TopAppBar` has only the `"Settings"` title and the drawer `Menu` button — no overflow menu.
- **Rationale**: Matches the established Game Boy card aesthetic and contrast guarantees in `visual-theme`, requires no extra dependencies, and keeps the hub instant and offline.

### 4. Overflow Menu and Snackbars on Sources Sub-Screen
- **Decision**: Move the `"More options"` (`MoreVert`) `DropdownMenu` ("Export sources" / "Import sources"), SAF `CreateDocument` / `OpenDocument` launchers, and `SnackbarHost` into `SourcesSettingsScreen`.
- **Rationale**: Both overflow actions operate strictly on the source list and depend on `canExport` and `SourcesSettingsViewModel.messages`. Keeping `repeatOnLifecycle(Lifecycle.State.STARTED)` collection inside `SourcesSettingsScreen` preserves one-shot message delivery across configuration changes while on Sources.

## Risks / Trade-offs

- **Existing tests target the flat Settings screen** → `NavigationTest`, `SettingsScreenTest`, `SettingsAccountTest`, `AddSourceTest`, `EditSourceTest`, and `SettingsViewModelTest` must be updated together with the screen/ViewModel split so the full unit and instrumented test suites pass.
- **Navigation back-stack double-navigate in `openSettingsSubScreen`** → In Navigation Compose, calling `navigate(Settings)` followed synchronously by `navigate(subRoute)` builds `[Apps, Settings, subRoute]` cleanly; add explicit instrumented tests in `NavigationTest` covering Back from both contextual shortcuts and activity recreation on both sub-screens to verify the back stack behavior on-device.
- **Leaving Sources mid-export/import** → If the user backs out of `Sources` before a slow SAF read/write finishes, `SourcesSettingsViewModel` is cleared and the snackbar is not shown. This is acceptable because SAF pickers return straight to `Sources` and reads/writes are fast local document I/O; rotation while on `Sources` still preserves `viewModelScope` and delivers the result once.

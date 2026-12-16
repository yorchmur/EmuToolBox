# Proposal

## Why

The Settings screen currently combines GitHub account sign-in, RetroAchievements account sign-in, source list management, and source export/import on a single screen, making it crowded and mixing unrelated concerns. Reorganizing Settings into a two-level structure gives users a clear top-level entry point with dedicated **Credentials** and **Sources** sub-screens, and makes it easier to grow Settings cleanly in the future.

## What Changes

- **Two-level Settings navigation**: Replace the flat Settings screen with a first-level **Settings** hub showing two options — **Credentials** and **Sources** — styled as flat Game Boy frame-grey cards with a title, short static subtitle, and trailing chevron.
- **Credentials sub-screen**: Move the **GitHub account** and **RetroAchievements account** sections (and their sign-in/sign-out dialogs) onto a dedicated **Credentials** screen pushed on top of Settings, with a top-bar Back arrow and drawer swipe disabled.
- **Sources sub-screen**: Move the **Add** button, two-column saved source list (with edit/delete controls and delete confirmation dialog), and the **More options** overflow menu (**Export sources** / **Import sources**) onto a dedicated **Sources** screen pushed on top of Settings, with a top-bar Back arrow and drawer swipe disabled. Adding or editing a source pushes on top of and returns to the Sources screen.
- **Contextual "Open Settings" deep-links**: Update "Open Settings" actions so the Apps empty state navigates directly to **Settings → Sources** and the RetroAchievements signed-out / invalid-credentials states navigate directly to **Settings → Credentials**, placing the first-level **Settings** hub beneath the sub-screen on the back stack (so Back goes to Settings, then Apps).
- **ViewModel separation**: Split the combined `SettingsViewModel` into focused ViewModels for Credentials and Sources so each sub-screen owns only its own state and lifecycle.

## Capabilities

### New Capabilities
<!-- None — this reorganizes existing Settings navigation, account, source, and shortcut behaviors. -->

### Modified Capabilities
- `app-shell`: Add the first-level Settings hub layout ("Credentials" and "Sources" options), Settings sub-screen navigation rules (Back arrow, disabled drawer swipe, Back stack order), and configuration-change survival for Settings routes.
- `github-account`: Move the "GitHub account" section from the single Settings screen to the Settings → Credentials screen (above RetroAchievements account, without an Add button below it).
- `retroachievements-account`: Move the "RetroAchievements account" section from the single Settings screen to the Settings → Credentials screen (below GitHub account, without an Add button below it).
- `source-management`: Move the source list, "Add" button, Add/Edit return target, and "More options" overflow menu ("Export sources" / "Import sources") from the single Settings screen to the Settings → Sources screen.
- `update-checking`: Update the Apps empty-state "Open Settings" shortcut to open Settings → Sources with Settings on the back stack.
- `retroachievements`: Update the RetroAchievements signed-out and invalid-credentials "Open Settings" shortcuts to open Settings → Credentials with Settings on the back stack.
- `visual-theme`: Specify that the first-level Settings hub cards use the fixed Game Boy frame-grey card styling (no drop shadow, flat corners, readable contrast).

## Impact

- **Navigation & Routes**: `app/src/main/java/com/emutoolbox/shell/Routes.kt` and `AppShell.kt` (add `SettingsCredentials` and `SettingsSources` routes, update `onOpenSettings` handlers and drawer gesture rules).
- **UI & ViewModels**: `app/src/main/java/com/emutoolbox/sources/SettingsScreen.kt` and `SettingsViewModel.kt` refactored into the first-level Settings hub, Credentials screen/ViewModel, and Sources screen/ViewModel; `GitHubAccountSection.kt` and `RetroAchievementsAccountSection.kt` reused in Credentials; `app/src/main/res/values/strings.xml` updated with new screen titles and card subtitles.
- **Persistence / Storage / Network**: No Room schema, Keystore, network, or permissions changes.
- **Tests**: Update unit tests (`SettingsViewModelTest.kt`) and instrumented UI/navigation tests (`NavigationTest.kt`, `SettingsScreenTest.kt`, `SettingsAccountTest.kt`, `SettingsMessagesTest.kt`, `AddSourceTest.kt`, `EditSourceTest.kt`) to cover the new two-level Settings hierarchy and contextual shortcuts.

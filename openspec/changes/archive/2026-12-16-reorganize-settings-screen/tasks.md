# Tasks

## 1. Strings and ViewModel Split

- [x] 1.1 Add Settings hub and sub-screen string resources (`settings_credentials_title`, `settings_credentials_subtitle`, `settings_sources_title`, `settings_sources_subtitle`) to `app/src/main/res/values/strings.xml`, and verify with `./gradlew :app:compileDebugKotlin`.
- [x] 1.2 Split `app/src/main/java/com/emutoolbox/sources/SettingsViewModel.kt` into `CredentialsViewModel.kt` (GitHub and RetroAchievements credential/auth state and actions) and `SourcesSettingsViewModel.kt` (sources list, `canExport`, delete, export/import, and `SettingsMessage` channel), removing the old combined ViewModel. Split `app/src/test/java/com/emutoolbox/sources/SettingsViewModelTest.kt` into `CredentialsViewModelTest.kt` and `SourcesSettingsViewModelTest.kt` and verify `./gradlew :app:testDebugUnitTest` passes.

## 2. Settings Hub, Credentials, and Sources Screens

- [x] 2.1 Create `app/src/main/java/com/emutoolbox/sources/CredentialsSettingsScreen.kt` (`CredentialsSettingsScreen` and `CredentialsSettingsContent`) with top-bar title "Credentials", `ArrowBack` navigation icon, `GitHubAccountSection` above `RetroAchievementsAccountSection`, and both sign-in dialogs. Update `app/src/androidTest/java/com/emutoolbox/sources/SettingsAccountTest.kt` to target `CredentialsSettingsContent` (verifying section ordering without an Add button) and verify `./gradlew :app:compileDebugAndroidTestKotlin` passes.
- [x] 2.2 Create `app/src/main/java/com/emutoolbox/sources/SourcesSettingsScreen.kt` (`SourcesSettingsScreen`, `SourcesSettingsContent`, `SourceTableRow`, `settingsMessageText`) with top-bar title "Sources", `ArrowBack` navigation icon, "More options" overflow menu ("Export sources" / "Import sources"), "Add" button, two-column source list, delete confirmation dialog, SAF document launchers, and `SnackbarHost`. Update `app/src/androidTest/java/com/emutoolbox/sources/SettingsScreenTest.kt` to target `SourcesSettingsContent` and verify `SettingsScreenTest` and `SettingsMessagesTest` compile with `./gradlew :app:compileDebugAndroidTestKotlin`.
- [x] 2.3 Refactor `app/src/main/java/com/emutoolbox/sources/SettingsScreen.kt` (`SettingsScreen` and `SettingsContent`) into the stateless first-level Settings hub with top-bar title "Settings", drawer menu icon (no overflow menu), and two Game Boy frame-grey `Card` items (`surfaceVariant`, `0.dp` elevation, `MaterialTheme.shapes.medium`) in order — "Credentials" (`settings_option_credentials`) and "Sources" (`settings_option_sources`) — each with title, static subtitle, and trailing chevron (`Icons.AutoMirrored.Filled.KeyboardArrowRight`). Add Compose UI tests covering the hub layout, card order, click callbacks, absence of overflow menu, and card palette/elevation, and verify `./gradlew :app:compileDebugAndroidTestKotlin` passes.

## 3. Two-Level Navigation and Contextual Shortcuts

- [x] 3.1 Add `@Serializable data object SettingsCredentials` and `@Serializable data object SettingsSources` to `app/src/main/java/com/emutoolbox/shell/Routes.kt` and wire them in `app/src/main/java/com/emutoolbox/shell/AppShell.kt`: connect `Settings` to `SettingsCredentials` and `SettingsSources`, push `AddSource` from `SettingsSources`, keep drawer gestures restricted to the four top-level destinations, and add `openSettingsSubScreen(...)` so `Apps` opens `SettingsSources` and `RetroAchievements` / `RetroAchievementsGame` / `RetroAchievementsTrack` open `SettingsCredentials`, each with `Settings` beneath it on the back stack. Verify `./gradlew :app:assembleDebug` passes.
- [x] 3.2 Update instrumented tests in `app/src/androidTest/java/com/emutoolbox/shell/NavigationTest.kt`, `app/src/androidTest/java/com/emutoolbox/sources/AddSourceTest.kt`, and `app/src/androidTest/java/com/emutoolbox/sources/EditSourceTest.kt` for the two-level Settings flow, adding navigation tests for: Settings hub → Credentials / Sources and Back, disabled drawer swipe on both sub-screens, activity recreation on Credentials and Sources, and contextual "Open Settings" shortcuts from Apps (Sources → Settings → Apps) and RetroAchievements (Credentials → Settings → Apps). Verify `./gradlew :app:compileDebugAndroidTestKotlin` passes.

## 4. End-to-End Verification

- [x] 4.1 Run `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:lintDebug` and verify all unit tests pass, debug APK and Android tests compile, and lint introduces zero new errors or warnings.

## Workflow follow-up

- Run instrumented tests (`./gradlew :app:connectedDebugAndroidTest`) on the `Medium_Phone_API_37.0` emulator when invoking builder with `--connected` or during manual QA.

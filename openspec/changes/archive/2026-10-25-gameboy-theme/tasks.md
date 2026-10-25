# Tasks

## 1. Palette and theme

- [x] 1.1 Add `ui/theme/Palette.kt` with the Game Boy colour constants from design.md Decision 1. Add `src/test/.../ui/theme/PaletteContrastTest.kt`, which computes the WCAG 2.1 contrast ratio for every pair in the design's contrast table and asserts each meets its threshold (4.5 for text, 3 for icons and boundaries). Verify by `./gradlew :app:testDebugUnitTest`.
- [x] 1.2 Rewrite `EmuToolBoxTheme` in `ui/theme/Theme.kt`. Remove the `darkTheme`/`dynamicColor` parameters and the dynamic and dark branches. Always pass one `lightColorScheme(...)` that sets every slot explicitly, including `surfaceContainer*`, `inverseSurface`/`inverseOnSurface`, `outline` and `outlineVariant`. Pass `Shapes(2/4/6/8/8dp)`. Verify that `./gradlew :app:compileDebugKotlin` succeeds, and that `grep -r dynamic app/src/main` finds no dynamic colour call.

## 2. Shared component styles

- [x] 2.1 Add `ui/theme/Buttons.kt` with `PrimaryActionButton` (primary container, `shapes.small`) and `SecondaryActionButton` (secondary container, `shapes.small`). Both keep the Material disabled colours and pass through `enabled`, `modifier`, `contentPadding` and `content`. Verify by compiling, and by a Compose preview or screenshot of both in enabled and disabled states.
- [x] 2.2 Add `ui/theme/TextFields.kt` with `gameBoyTextFieldColors()` as in Decision 4: green container in every state, darkest-green text, label and cursor, dark-green placeholder, `error` for the error outline and label. Verify by compiling.

## 3. Apply to screens

- [x] 3.1 `updates/AppsScreen.kt`:
  - Change `Panel` from `ElevatedCard` to `Card` with the `surfaceVariant` container, 0dp elevation and the `medium` shape.
  - "Details" becomes `PrimaryActionButton`.
  - `RefreshButton` becomes `PrimaryActionButton`, keeping the progress indicator, tinted with `LocalContentColor` (the button is disabled while refreshing, so this is the muted disabled content colour; `onPrimary` would be near-invisible on the disabled container), and the `refresh_button`/`refresh_progress` tags.
  - The empty-state button becomes `PrimaryActionButton`.
  - `UpdateCounter` uses `primary`/`onPrimary` when above 0.
  - Verify by `AppsScreenTest` passing on an emulator.
- [x] 3.2 `details/DetailsScreen.kt`: "Web" becomes `SecondaryActionButton` and "Download" becomes `PrimaryActionButton`. Enabled conditions are unchanged. Verify by `DetailsScreenTest` passing, including the disabled-Download case.
- [x] 3.3 `sources/AddSourceScreen.kt`: both `OutlinedTextField`s use `gameBoyTextFieldColors()`; "Cancel" becomes `SecondaryActionButton` and "Accept" becomes `PrimaryActionButton`. Verify by `AddSourceTest` and `EditSourceTest` passing.
- [x] 3.4 `sources/SettingsScreen.kt`: "Add" becomes `PrimaryActionButton` with the icon content padding kept. In the delete dialog, the confirm `TextButton` uses `primary` content colour and dismiss uses `onSurfaceVariant`. Verify by `SettingsScreenTest` passing.
- [x] 3.5 `shell/AppShell.kt`: set the `ModalDrawerSheet` container to the body grey and its shape to `large`. Set the `NavigationDrawerItem` selected container to the frame grey and its text/icon to ink. Verify by `NavigationTest` passing, and by the drawer appearing light grey with the current entry highlighted.

## 4. Window, system bars and launcher icon

- [x] 4.1 Add `gb_body` to `res/values/colors.xml`. In `res/values/themes.xml`, set `android:windowBackground` to it and set `windowLightStatusBar`/`windowLightNavigationBar` to true. In `MainActivity`, call `enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(...), navigationBarStyle = SystemBarStyle.light(...))`. Verify on an emulator with system dark mode on: a cold start shows no white flash, and the bar icons are dark on grey.
- [x] 4.2 Re-colour the launcher icon as in Decision 7. `ic_launcher_background` becomes `#C8C6C1`. In `ic_launcher_foreground.xml`, the gamepad body becomes `#A8A6AE`, the D-pad `#1C1C22` and the face buttons `#8A1745`. Keep every path unchanged. Verify on an emulator that the launcher shows the new colours, and that with themed icons enabled (Android 13+) the gamepad silhouette is still visible.

## 5. Integration

- [x] 5.1 Run `./gradlew :app:testDebugUnitTest` and `./gradlew :app:connectedDebugAndroidTest`. Verify that both pass with no test changes beyond those named above.
- [x] 5.2 On an Android 10 emulator and on an Android 17 emulator, the latter with system dark mode on and a strongly coloured wallpaper, walk through Apps (panels in all three sign states plus check-failed), Details (Download enabled and disabled), Settings (list and delete dialog), and Add/Edit source (empty, typed and invalid-URL error). Verify that every screen matches the `visual-theme` spec scenarios, and that both devices show the same palette.
- [x] 5.3 When committing, bump `versionCode` by 1 in `app/build.gradle.kts` (per CLAUDE.md), leaving `versionName` unchanged. Verify by checking that the diff of `app/build.gradle.kts` changes only `versionCode`.

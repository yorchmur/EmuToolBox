# Tasks

## 0. Project licence

- [x] 0.1 Add a root `LICENSE` file with the exact text of https://www.gnu.org/licenses/gpl-3.0.txt, unmodified. Add a "License" section to `README.md`:
  - "Copyright © 2026 yorchmur. EmuToolBox is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License v3.0. See LICENSE."
  - a line telling contributors to rerun the licence-compatibility check (task 1.3) when adding a dependency

  Verify that `LICENSE` is byte-identical to the downloaded gnu.org text (compare hashes).

## 1. Build-time values and licence generation

- [x] 1.1 In `app/build.gradle.kts`, compute the last-update year and the short commit with `providers.exec`:
  - year: `git log -1 --format=%cd --date=format:%Y`
  - commit: `git rev-parse --short=7 HEAD`
  - both with `isIgnoreExitValue = true`
  - accept the year only if it is 4 digits, else use `Year.now()`; accept the commit only if it is 7 hex characters, else use `"unknown"`
  - add `buildConfigField("int", "LAST_UPDATE_YEAR", …)` and `buildConfigField("String", "GIT_COMMIT", …)`

  Verify:
  - `./gradlew :app:assembleDebug` succeeds twice, with the configuration cache reused on the second run
  - the generated `BuildConfig` values match `git log -1 --format=%cd` and `git rev-parse --short=7 HEAD`
- [x] 1.2 Add the AboutLibraries Gradle plugin (`com.mikepenz.aboutlibraries.plugin.android`) and `aboutlibraries-core` to `gradle/libs.versions.toml`, using the latest stable release that supports AGP 9, and apply them in `app/build.gradle.kts`. Verify:
  - `./gradlew :app:assembleRelease` (unsigned is fine) succeeds with R8 on
  - the generated library JSON resource is in the APK and lists OkHttp under the Apache License 2.0
  - the release APK size before and after is recorded in the PR description

  If the plugin doesn't work with AGP 9.4, stop and switch to the hand-written `assets/licenses` fallback in `design.md` decision 5. Note the switch in `design.md` before continuing.
- [x] 1.3 Check licence compatibility (`design.md` decision 7): list every library and licence from the generated AboutLibraries metadata for the release variant. Verify that none has a missing or unknown licence or GPL-2.0-only, and paste the library/licence table into the PR description. If a library fails, stop and raise it with the owner before continuing.
- [x] 1.4 In `app/build.gradle.kts`, register a copy task through `androidComponents.onVariants` that puts `$rootDir/LICENSE` at `raw/emutoolbox_license.txt` in a generated res directory, added with `variant.sources.res?.addGeneratedSourceDirectory(...)` (`design.md` decision 6). Verify:
  - `./gradlew :app:assembleDebug` succeeds with the configuration cache reused on a second run
  - the APK's `res/raw/emutoolbox_license.txt` is byte-identical to `LICENSE`

## 2. About screen content

- [x] 2.1 Add the About strings to `res/values/strings.xml`:
  - `nav_about`, the title, and section headings
  - labels for version, last updated, version code, commit, build type and Copy, plus a "Copied" message
  - three link labels
  - "Open-source licences"
  - the licence notice: "Copyright © 2026 yorchmur", the GPL-3.0 free-software statement, the no-warranty statement, and the pointer to the licences entry
  - four privacy statements, worded exactly as in the spec's "About privacy summary"
  - the disclaimer
  - `<string-array name="about_technologies" translatable="false">` with the ten names, and an XML comment pointing at `gradle/libs.versions.toml`

  Verify that the resources compile.
- [x] 2.2 Create `about/BuildDetails.kt` with a pure `buildDetailsLine(versionName, versionCode, commit, buildType, androidRelease, sdkInt, manufacturer, model)`. It drops the manufacturer when the model already starts with it. Verify with a JVM unit test `app/src/test/.../about/BuildDetailsTest.kt` covering:
  - the spec example, which must give "EmuToolBox 0.2.4 (26) · abc1234 · release · Android 15 (API 35) · Google Pixel 8a"
  - an "unknown" commit
  - a model that already includes the manufacturer
- [x] 2.3 Create `about/AboutLinks.kt` with the three https URL constants. Create `about/AboutScreen.kt`:
  - `AboutScreen(onOpenDrawer, onOpenLicenses)`: Scaffold, TopAppBar with the drawer `Menu` icon, and a snackbar host.
  - A stateless `AboutContent(...)` in a vertically scrolling column with the sections in spec order:
    - header
    - build details, plus a Copy button that writes `buildDetailsLine(...)` to `ClipboardManager` and shows "Copied" only when `SDK_INT <= 32`
    - links through `rememberUrlLauncher()`, showing `R.string.details_no_browser` on failure
    - technologies
    - licence notice and the "Open-source licences" entry
    - privacy
    - disclaimer
  - Reads only `BuildConfig.VERSION_NAME`, `VERSION_CODE`, `BUILD_TYPE`, `LAST_UPDATE_YEAR`, `GIT_COMMIT` and `android.os.Build`.

  Verify with `androidTest/.../about/AboutScreenTest.kt`:
  - all sections are present in order
  - the ten technology names are shown with no version numbers
  - the real screen shows the `BuildConfig` values
  - Copy puts the expected line on the clipboard
  - each link sends its exact URL to a `LocalUrlLauncher` fake
  - a fake that returns false shows the "no browser" message
  - the licence notice (copyright line, GPL-3.0 statement, no-warranty statement) is shown
  - the four privacy statements and the disclaimer are shown

## 3. Licences screen

- [x] 3.1 Create `about/LicensesScreen.kt`:
  - `LicensesScreen(onBack)`: TopAppBar with a back arrow.
  - A `LazyColumn` whose first row is "EmuToolBox — GNU General Public License v3.0", with its text read from `R.raw.emutoolbox_license`. It is followed by libraries from `Libs.Builder().withContext(context).build()`, sorted by name, showing name and licence name.
  - Tapping a row expands its full licence text inline. Expanded rows are kept in `rememberSaveable`.
  - Game Boy theme colours.

  Verify with `androidTest/.../about/LicensesScreenTest.kt`:
  - the first row is EmuToolBox with GPL-3.0
  - tapping it shows text that starts with "GNU GENERAL PUBLIC LICENSE" and "Version 3, 29 June 2007"
  - OkHttp is listed with "Apache License 2.0"
  - tapping it shows licence text
  - the expanded state survives `activity.recreate()`

## 4. Drawer and navigation

- [x] 4.1 In `shell/Routes.kt`, add `@Serializable data object About` and `@Serializable data object Licenses`. In `shell/AppShell.kt`:
  - compute `onAbout`
  - add a third `NavigationDrawerItem` ("About", `Icons.Filled.Info`) below Settings that calls `goToTopLevel(About)`
  - extend `gesturesEnabled` to `onApps || onSettings || onAbout`
  - register `composable<About> { AboutScreen(onOpenDrawer = openDrawer, onOpenLicenses = { navController.navigate(Licenses) { launchSingleTop = true } }) }`
  - register `composable<Licenses> { LicensesScreen(onBack = { navController.popBackStack() }) }`

  Verify by extending `androidTest/.../shell/NavigationTest.kt`:
  - the drawer shows Apps, Settings and About in order, with the current entry highlighted
  - selecting About shows the About title and closes the drawer
  - Apps → Settings → About then Back lands on Apps
  - About → Licences then Back lands on About
  - a start-edge swipe on Licences doesn't open the drawer
  - About and Licences each stay shown after `activity.recreate()`
- [x] 4.2 Add a test that signs in through the test `InMemoryAccountModule` token store, opens About, taps Copy, and opens Licences. It asserts that no account name, token or client ID text appears on either screen or in the clipboard text. Verify that it passes.

## 5. Integration check

- [x] 5.1 Run `./gradlew :app:testDebugUnitTest :app:connectedDebugAndroidTest` on the emulator (`emulator-5554`) and verify that all tests pass. Then run `AboutScreenTest` and `LicensesScreenTest` again with the emulator in airplane mode, and verify that they pass offline. Instrumented runs never use the Pixel 8a, because they uninstall the app and wipe its data; the hands-on phone checks are in Workflow follow-up.

## Workflow follow-up

- On the Pixel 8a, after installing the build normally (not through an instrumented run):
  - In airplane mode, open About and Licences. Confirm that there are no errors and the version matches Android's App info for EmuToolBox.
  - Tap Copy and paste into a text field to check the line.
  - With the network back on, tap each link and confirm that the pages load.

- Before releasing a build that includes About:
  - the owner makes the repository public on GitHub
  - confirm `gh repo view --json visibility,licenseInfo` reports `PUBLIC` and `gpl-3.0`
  - confirm the three About links load in a signed-out (private) browser window

- Bump `versionCode` and the `versionName` patch number in `app/build.gradle.kts` in the commit, per CLAUDE.md.
- Archive the change after review. Archiving folds the MODIFIED "Application identity and version" requirement into `openspec/specs/app-shell/spec.md` and removes the stale "0.0.1" pin.

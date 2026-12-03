# Design

## Context

- **Drawer and navigation today.** `shell/AppShell.kt` builds the drawer from two hard-coded `NavigationDrawerItem`s and turns drawer gestures on only when `onApps || onSettings`. Top-level moves go through `navigateTopLevel`, which runs `popUpTo<Apps>()` and so keeps Apps at the bottom of the back stack. Pushed screens (`AddSource`, `Details`) use `navController.navigate` and `popBackStack`.
- **Routes.** `shell/Routes.kt` holds `@Serializable` route objects.
- **Version.** It's already in code as `BuildConfig.VERSION_NAME`, which `di/Modules.kt` uses for the User-Agent. `buildConfig = true` is already set.
- **Configuration cache.** `gradle.properties` turns on `org.gradle.configuration-cache=true`. Any external process run at configuration time must go through `providers.exec`, or the cache breaks.
- **Release builds.** `scripts/release.ps1` builds release APKs only from a clean `main` that matches `origin/main`, so HEAD's date and SHA at release time describe the released source.
- **Opening links.** `details/UrlLauncher.kt` opens only https links in the browser and returns false when nothing can handle them. `LocalUrlLauncher` lets tests swap in a fake. `DetailsScreen` shows `R.string.details_no_browser` on failure.
- **Privacy facts the summary must match.**
  - API calls go to `api.github.com` (`GitHubApi`), `github.com` (device-flow sign-in) and `git.eden-emu.dev` (`SourceUrl.EDEN`).
  - Downloads come from release assets or `*.eden-emu.dev` note links (`release-details` spec).
  - The token is stored encrypted with a Keystore key, and `allowBackup="false"` keeps it out of backups (`github-account` spec, "Token kept private").

## Goals / Non-Goals

**Goals:**
- The About and Licences screens follow the existing screen patterns (Scaffold, TopAppBar, theme colours) and add no new runtime permissions.
- Every value About shows comes from build-time constants or bundled resources.

**Non-Goals:**
- Per-file GPL headers in source files. The root `LICENSE` and the in-app notice are what this change delivers.
- Making the repository public. That's the owner's step on GitHub, and it must happen before the release that ships About.
- A changelog, library versions, or checking for EmuToolBox updates from About.
- Using AboutLibraries' own Compose UI module (`aboutlibraries-compose`). Its Material styling would not follow the Game Boy theme.
- ViewModels for About or Licences.

## Decisions

1. **About is a top-level route, Licences is a pushed route.**
   - Add `@Serializable data object About` and `@Serializable data object Licenses` to `Routes.kt`.
   - About is reached with `goToTopLevel(About)`, so Back returns to Apps through the existing `popUpTo<Apps>()`.
   - Licences is pushed with `navController.navigate(Licenses) { launchSingleTop = true }` and leaves with `popBackStack()`, like `Details`.
   - `gesturesEnabled` becomes `onApps || onSettings || onAbout`, so Licences has no drawer swipe.
   - The About drawer item uses `Icons.Filled.Info`.
   - *Alternative:* About as a pushed screen. Rejected because the user chose a drawer entry, and drawer entries here are top-level.

2. **Year and SHA from git via `providers.exec`.**
   - In `app/build.gradle.kts`, run `git log -1 --format=%cd --date=format:%Y` and `git rev-parse --short=7 HEAD` through `providers.exec`, with `isIgnoreExitValue = true`.
   - Accept the year only if it is four digits, otherwise use `java.time.Year.now()`. Accept the SHA only if it is 7 hex characters, otherwise use `"unknown"`.
   - Expose them as `buildConfigField("int", "LAST_UPDATE_YEAR", …)` and `buildConfigField("String", "GIT_COMMIT", …)`.
   - Committer date (`%cd`) is used because it reflects when the change landed.
   - *Alternative:* build-time year. Rejected because it isn't reproducible.
   - *Alternative:* `PackageInfo.lastUpdateTime`. Rejected because it records device install time.

3. **Build type and device from platform constants.**
   - Build type is `BuildConfig.BUILD_TYPE`.
   - Device and OS come from `Build.MANUFACTURER`, `Build.MODEL`, `Build.VERSION.RELEASE` and `Build.VERSION.SDK_INT`.
   - A pure function `buildDetailsLine(...)` formats the copied line, so a JVM unit test can cover the format without a device.
   - The manufacturer prefix is dropped when the model already starts with it, so the line reads "Google Pixel 8a" and not "Google Google Pixel 8a".

4. **Copy via `ClipboardManager`.**
   - Use the platform `ClipboardManager` through `LocalContext`, with plain-text `ClipData` labelled "EmuToolBox build details".
   - Show the "Copied" snackbar only when `SDK_INT <= 32`, because Android 13+ shows its own clipboard confirmation and a second message would duplicate it.
   - *Alternative:* Compose `LocalClipboard`. Acceptable as well; the platform manager is chosen so tests can read the clip back directly.

5. **Licences via the AboutLibraries Gradle plugin plus `aboutlibraries-core`.**
   - Add the plugin (`com.mikepenz.aboutlibraries.plugin.android`) and the core library to `libs.versions.toml`, using the latest stable release that supports AGP 9.
   - The plugin generates the library and licence JSON as a resource at build time. `aboutlibraries-core` parses it (`Libs.Builder().withContext(context).build()`).
   - `LicensesScreen` renders name and licence name in a `LazyColumn`. Tapping a row expands its licence text inline, so there's no third route. The expanded text is emitted as one lazy item per paragraph. The GPL alone is 35 KB, which is too much for a single `Text` to lay out.
   - Generation runs at build time from the resolved runtime classpath, so the list always matches what ships and needs no network at runtime.
   - `aboutlibraries-core` finds its JSON by name (`getIdentifier`), so the resource shrinker can't see the reference. `app/src/main/res/raw/keep.xml` keeps `@raw/aboutlibraries` and `@raw/emutoolbox_license` in release builds.
   - Configure the plugin to skip libraries without licence info only if a build fails on them, and record any such exclusion in the build file.
   - *Alternative:* Google `oss-licenses-plugin`. Rejected because it pulls in a Play Services runtime library.
   - *Alternative:* a hand-written `assets/licenses` file. Rejected as the primary path because it drifts. It remains the fallback if the plugin doesn't work with AGP 9.4.

6. **The GPL-3.0 text has one source: the root `LICENSE`.**
   - Through `androidComponents.onVariants`, a small task copies `$rootDir/LICENSE` to `res/raw/emutoolbox_license.txt` in a generated directory, registered with `variant.sources.res?.addGeneratedSourceDirectory(...)`. It's declared as a task input, so it stays configuration-cache safe.
   - `LicensesScreen` puts a synthetic "EmuToolBox — GNU General Public License v3.0" row first, reading its text from that raw resource. The AboutLibraries rows follow.
   - The About notice text (copyright, free software, no warranty) lives in `strings.xml`, following GPL-3.0 §5(d) "Appropriate Legal Notices".
   - The copyright holder is `yorchmur` and the first year is 2026, the year of the first commit. The year in the notice is fixed and doesn't use `LAST_UPDATE_YEAR`, because a copyright notice states the first publication year.
   - *Alternative:* a hand-copied `res/raw` file. Rejected because it can drift from `LICENSE`.
   - *Alternative:* fetching the text from gnu.org. Rejected because About and Licences must stay offline.

7. **Check licence compatibility at build time.** A verification task reads the AboutLibraries-generated metadata and fails if any bundled library has no licence, an unknown licence, or GPL-2.0-only. All current dependencies (AndroidX, Kotlin, Hilt, Square, kotlinx) are Apache 2.0, which GPL-3.0 can include. This stays a task-level check, not a permanent Gradle gate, to keep the build simple.

8. **Links are constants plus `rememberUrlLauncher()`.**
   - The three https URLs are `const val`s in `about/AboutLinks.kt`.
   - Taps call `rememberUrlLauncher().open(url)`. On `false`, the screen shows `R.string.details_no_browser` in its own snackbar host. The string is reused, not duplicated.
   - Tests provide a fake through `LocalUrlLauncher` and assert the exact URLs.

9. **Text lives in resources.**
   - The privacy summary, licence notice and disclaimer are `strings.xml` entries.
   - The technologies are `<string-array name="about_technologies" translatable="false">`, with an XML comment pointing maintainers to `gradle/libs.versions.toml`.

10. **No sensitive constants on screen.** About reads only `VERSION_NAME`, `VERSION_CODE`, `BUILD_TYPE`, `LAST_UPDATE_YEAR` and `GIT_COMMIT`, plus `android.os.Build`. It never reads `GITHUB_CLIENT_ID` and injects no account or network dependency, so the offline and no-credential requirements hold by construction. A test also checks the copied text while signed in.

## Risks / Trade-offs

- **[Risk]** The AboutLibraries plugin may lag AGP 9.4. → The first build task checks compatibility before any UI work. If it fails, use a hand-maintained `assets/licenses` file, and add a design note and an XML comment saying when to regenerate it.
- **[Risk]** The plugin adds build time and one small runtime library (`aboutlibraries-core`, no transitive Compose UI). → Accepted for licence compliance. Confirm the size of the release APK before and after in the integration task.
- **[Risk]** Debug builds from uncommitted work show the last commit's year and SHA. → Acceptable, because release builds require a clean tree.
- **[Risk]** The privacy summary can become false if networking changes later. → The spec ties the statements to requirements, so a future change that adds a host has to update the summary in the same change.
- **[Risk]** The hand-written technologies list can drift. → Accepted by the user. An XML comment points to `libs.versions.toml`.
- **[Risk]** The repository is private today, so the three links and the GPL source offer reach only the owner. → Making the repo public is a release precondition. The integration task checks that the links load in a signed-out browser before release. Issues are already turned on.
- **[Risk]** A future dependency under a GPL-incompatible licence would make the APK impossible to distribute. → Decision 7's check runs now. Whoever adds a dependency should rerun it (noted in the README's License section).

## Migration Plan

No data migration.
1. Merge the change, including `LICENSE` and the README update.
2. The owner makes the repository public on GitHub.
3. Confirm that GitHub detects GPL-3.0 and that the links load signed out.
4. Ship a normal release.

To roll back, revert the commit. The plugin and library leave nothing behind on devices. Code already published under GPL-3.0 stays under GPL-3.0 for those copies.

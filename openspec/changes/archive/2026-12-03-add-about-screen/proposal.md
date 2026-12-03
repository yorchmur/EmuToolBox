# Proposal

## Why

The app has no way to show the user which version they're running, how current it is, or what it's built with. To find the version today you have to open Android's app-info screen. Bug reports arrive without build details. The release APKs bundle Apache 2.0 libraries without showing their licence notices. The `app-shell` spec also still pins the version to "0.0.1", but the build has been at 0.2.x for a while. An About screen fixes all of this: it shows the version the build really carries, makes bug reports easy, credits the libraries, and states plainly what the app does with the network and your data.

## What Changes

- Add a third navigation-drawer entry, **About**, directly below **Settings**. The drawer becomes Apps, Settings, About.
- Add a top-level **About** screen. Its top bar has the drawer icon, and the drawer swipe gesture works on it the same way as on Apps and Settings. Back from About returns to Apps, as it does from Settings.
- The About screen scrolls and shows, in this order:
  1. **Header**: "EmuToolBox", the installed version name, and the year of last update. The year is that of the newest git commit the APK was built from, recorded at build time.
  2. **Build details**: version code, short commit SHA and build type (debug/release). A **Copy** button copies those details plus the Android version and device model to the clipboard as one line, for bug reports.
  3. **Project links**: Source code, Report an issue and Releases, all on the app's GitHub repository. They open in the browser.
  4. **Technologies**: a fixed list of names only, no versions. Kotlin, Jetpack Compose, Material 3, Jetpack Navigation, Hilt, Room, Retrofit, OkHttp, kotlinx.serialization, Kotlin Coroutines.
  5. **Licence**:
     - the GPL-3.0 notice: "Copyright © 2026 yorchmur", the statement that EmuToolBox is free software under the GNU General Public License v3.0, and a no-warranty statement
     - an **Open-source licences** entry that opens a **Licences** screen. EmuToolBox's own GPL-3.0 text comes first, then every bundled third-party library with its licence. The list is generated at build time.
  6. **Privacy**: a short summary of which servers the app contacts, how the GitHub token is stored, and that the source list stays on the device unless exported.
  7. **Disclaimer**: not affiliated with or endorsed by Nintendo or any emulator project.
- About and Licences make no network request when opened. Links reach the network only through the browser, and only when tapped. Neither screen, nor the copied text, includes the GitHub client ID, tokens or any account details.
- **Licence the project under GPL-3.0**:
  - add a root `LICENSE` with the exact GPL-3.0 text, and a "License" section in `README.md`
  - the repository goes public before the release that ships About, so the links and the GPL source offer reach everyone. Making it public is the owner's step on GitHub and isn't part of this change.
- **Spec correction**: the "Application identity and version" requirement no longer pins "0.0.1". The reported version is whatever `versionName` the build declares.

## Capabilities

### New Capabilities

None. The About and Licences screens belong to the app shell, which already owns app identity, version and drawer navigation.

### Modified Capabilities

- `app-shell`:
  - "Drawer navigation" goes from exactly two entries to three (Apps, Settings, About).
  - "Application identity and version" stops pinning "0.0.1".
  - New requirements cover:
    - About's content and section order
    - the update-year source
    - build details and Copy
    - project links
    - technologies
    - the GPL-3.0 notice
    - the Licences screen
    - the privacy summary
    - the disclaimer
    - offline behaviour
    - what must never be shown or copied

## Impact

- **Code**:
  - `shell/Routes.kt`: new `About` and `Licenses` routes.
  - `shell/AppShell.kt`: drawer item, gesture condition and two destinations.
  - New `about/AboutScreen.kt` and `about/LicensesScreen.kt`.
  - `res/values/strings.xml`.
  - Reuses `details/UrlLauncher.kt` for links.
- **Build**:
  - `app/build.gradle.kts` gains `LAST_UPDATE_YEAR` and `GIT_COMMIT` BuildConfig fields, both read from git through configuration-cache-safe providers.
  - New AboutLibraries Gradle plugin, which generates the licence list at build time.
  - New `aboutlibraries-core` runtime library to read that list.
  - Both are added to `gradle/libs.versions.toml`.
  - The root `LICENSE` is copied into the APK as a generated resource.
  - The build checks that no bundled library's licence is incompatible with GPL-3.0.
- **Repository**: new root `LICENSE` file, and a "License" section in `README.md`.
- **Tests**:
  - `androidTest/.../shell/NavigationTest.kt` is extended for the third entry.
  - New About and Licences screen UI tests, with links checked through the `LocalUrlLauncher` test fake.
- **No impact** on the database, the update-check network calls, account storage or other specs.
- **Out of scope**: per-file licence headers in the source code, and changing the repository's visibility on GitHub.

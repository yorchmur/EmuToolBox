# Proposal

## Why

Emulators and similar Android apps are mostly distributed as APKs attached to GitHub Releases, outside any store, so nothing tells the user when a new build is out. EmuToolBox gives them one place to list those repositories, see which ones have a newer release than the one they last downloaded, and fetch it. The repository is empty today, so this change also establishes the app itself (version 0.0.1).

## What Changes

- New Android application **EmuToolBox**, version 0.0.1, built with Kotlin and Jetpack Compose, targeting Android 17.
- A navigation drawer with two destinations: **Apps** and **Settings**.
- **Settings**: a persistent list of sources (two columns, Name and Source) with an **Add** button that opens an "Add a new source" screen (Name and Source fields, Accept and Cancel buttons), and the ability to delete a source with confirmation. A source is a GitHub repository URL; input is trimmed, validated and de-duplicated.
- **Apps**: one panel per source, a **Refresh** button that reconciles panels with the Settings list and checks each repository's latest GitHub Release, an update sign on each panel, and a counter of available updates at the top right. Per-source failures (network, no releases, rate limit) are shown on that panel only.
- **Details** screen per app: "Details of [Name]", previous version (last version downloaded through EmuToolBox), new version (latest release tag), a **Web** button that opens the release page in the browser, and a **Download** button that downloads the best-matching APK to the device's Downloads folder.
- Security baseline: HTTPS only, validated repository paths, only `https` links handed to the browser, downloads via the system download service, no in-app APK installation, no stored credentials.
- Out of scope for 0.0.1: background/periodic checks and notifications, editing sources, forges other than GitHub, detecting installed app versions, authenticated GitHub API access, pre-releases.

## Capabilities

### New Capabilities
- `app-shell`: application identity, version, platform compatibility, and drawer navigation between Apps and Settings.
- `source-management`: the persistent list of GitHub repository sources, adding (with validation) and deleting them.
- `update-checking`: the Apps screen — panels per source, Refresh reconciliation, latest-release lookup, update signs and the update counter.
- `release-details`: the per-app Details screen — previous/new version, opening the release page, and downloading the release APK.

### Modified Capabilities
<!-- None: there are no existing specs. -->

## Impact

- New Gradle Android project at the repository root (app module, version catalog, wrapper).
- New dependencies: Jetpack Compose + Material 3, Navigation Compose, Lifecycle/ViewModel, Room, a networking stack with kotlinx.serialization, Hilt, coroutines; test libraries for unit, Room and Compose UI tests.
- External system: GitHub REST API (`api.github.com`, unauthenticated, 60 requests/hour per IP) and GitHub release asset downloads.
- Device: writes APK files to the public Downloads folder via the system download service; requires the `INTERNET` permission only.

# EmuToolBox

EmuToolBox is an Android app that keeps track of emulators and other apps released on GitHub or on
Eden's own git server. Add the repositories you follow, tap **Refresh**, and it shows which ones have a
new release. From there
you can open the release page or download the APK (or driver ZIP) straight to your Downloads folder.

It has a fixed light theme modelled on the original Game Boy.

- **Runs on:** Android 10 (API 29) and later, targets Android 17 (API 37)
- **Permissions:** Internet only. It needs no storage permission and never installs packages itself.

## Install

Download `EmuToolBox-<version>.apk` from the
[Releases page](https://github.com/yorchmur/EmuToolBox/releases) and open it on your device. Android
will ask you to allow installs from your browser or file manager the first time.

## Using it

### Add sources (Settings)

Open the drawer and choose **Settings**, then **Add**. Each source has:

- **Name**: how the app is labelled on the Apps screen.
- **Source**: a repository URL on one of the [supported sources](#supported-sources), such as
  `https://github.com/<owner>/<repo>`. You can paste a release or branch page URL too; everything after
  the repository name is dropped when saving. The same repository can't be added twice, but the same
  owner and name on the two hosts are different sources.
- **Tags** (optional): comma-separated labels for filtering, up to 20 tags of 30 characters each.
  Duplicates (ignoring case) are removed.
- **Include pre-releases**: off by default. When on, Refresh also considers pre-releases.

Sources are listed by name and can be edited or deleted from the same screen. Changing a source to a
different repository, including the same owner and name on the other host, clears its stored release
information.

### Supported sources

Only these two hosts are accepted, always over `https`:

| Host | Example | Page URLs you can paste |
| --- | --- | --- |
| GitHub | `https://github.com/hrydgard/ppsspp` | `.../releases`, `.../releases/latest`, `.../releases/tag/<tag>`, `.../tree/<ref>` |
| Eden's server (git.eden-emu.dev) | `https://git.eden-emu.dev/eden-emu/eden` (stable releases), `https://git.eden-emu.dev/eden-ci/nightly` (nightly builds) | `.../releases`, `.../releases/latest`, `.../releases/tag/<tag>`, `.../src/branch/<ref>` |

Eden's nightly releases attach no files: their APKs are only linked from the release notes, on
`nightly.eden-emu.dev`. For an Eden release with no attached APK or ZIP, the app takes the APKs from
those links. It only accepts https links to `eden-emu.dev` hosts that end in `.apk`, reads at most the
first 64 KiB of the notes and keeps at most 20 links. GitHub release notes are never read.

Requests to git.eden-emu.dev never carry your GitHub sign-in or any other credentials.

### Export and import sources

The app keeps no automatic backup, so to move your sources to a new phone or a fresh install, use the
**⋮** (More options) menu at the top of Settings:

- **Export sources** saves every source to a JSON file wherever you choose (Downloads, a cloud drive, an
  SD card), suggested as `emutoolbox-sources-YYYY-MM-DD.json`. It is disabled while the list is empty.
- **Import sources** reads such a file and adds its sources to the list. A source whose repository is
  already saved, or that appears twice in the file, is skipped and the saved one is left as it is. An
  entry that breaks the Add rules (blank name, a URL that isn't an https repository on a supported
  host, too many or too long tags, a missing or wrongly typed field) is skipped too. A message then says how many were
  added, already in the list and invalid. Like sources added by hand, imported sources get their panel on
  the Apps screen at the next Refresh.

A file that isn't JSON, isn't an EmuToolBox sources file, comes from a newer version of the app, is over
1 MiB or holds more than 1000 sources is rejected as a whole, and nothing is imported.

The file holds only each source's settings. It never contains release information (latest or previous
version, downloads) or anything from your GitHub account, such as the token or your login:

```json
{
  "format": "emutoolbox-sources",
  "version": 1,
  "exportedAt": "2026-11-29T10:15:30.123Z",
  "sources": [
    {
      "name": "Azahar",
      "source": "https://github.com/azahar-emu/azahar",
      "tags": [],
      "includePrereleases": false
    },
    {
      "name": "PPSSPP",
      "source": "https://github.com/hrydgard/ppsspp",
      "tags": ["Sony", "PSP"],
      "includePrereleases": true
    }
  ]
}
```

`format` and `version` identify the file, `exportedAt` is when it was written, and `sources` lists the
sources in Settings order. Other keys are ignored on import. An entry's `source` may be a GitHub or a
git.eden-emu.dev URL; older versions of the app count git.eden-emu.dev entries as invalid and skip them.

### Check for updates (Apps)

The Apps screen opens at launch and shows one panel per source, sorted by name. **Refresh** looks up
each source's latest release on its own host (drafts are never counted) and marks the panel as:

- **Update available**: the latest release tag differs from the one you last downloaded through
  EmuToolBox. A source you've never downloaded counts as having an update.
- **Up to date**
- **Check failed**: for example no network, repository not found, no releases, or the host's rate limit.
  When git.eden-emu.dev can't be reached (including when the phone is offline), its panels say so by
  name. One source failing doesn't stop the others, and GitHub's rate limit doesn't stop Eden checks.

The counter shows how many visible panels have an update; tap it to show only those. The tag filter
narrows the list to sources with a given tag. Results are kept between launches.

Answers from GitHub and git.eden-emu.dev are cached on the device, so refreshing again shortly after
doesn't use up requests.

### GitHub sign-in (optional)

Without signing in, GitHub allows 60 requests an hour per IP address, shared with every device on the
same network. Each Refresh uses one request per source, so with many sources you can hit the limit.

To raise it to 5,000 an hour, tap **Sign in** under **GitHub account** in Settings. The app shows a
short code; tap **Copy code and open GitHub**, paste the code on GitHub and approve. The app never sees
your password, and the token it gets has no permissions beyond reading public data. It is stored
encrypted on the device. **Sign out** forgets it. To revoke access completely, remove EmuToolBox at
[github.com/settings/applications](https://github.com/settings/applications).

### Release details and downloads

**Details** on a panel shows the previous and new versions, plus two actions:

- **Web** opens the release page in your browser.
- **Download** saves the release's APK to the public Downloads folder through Android's download manager,
  which shows its progress notification. When the release has several APKs, it picks the one for your
  device's CPU architecture, then a "universal" one. When none of them fits, as with Eden's standard,
  optimized, legacy and ChromeOS builds, it asks which APK to download.

A source tagged **Drivers** (any letter case) can also download ZIP files. If its release has more than
one APK or ZIP, you choose which one from a list.

When a download finishes, its tag becomes the source's previous version, which clears the update sign.
Files are only fetched over HTTPS, never overwrite an existing file, and are never installed, opened or
extracted by the app.

### About

**About** in the drawer shows:
- the version, the year of the last update, and build details (version code, commit, build type)
- **Copy**, which copies the build details, Android version and device model for bug reports
- links to the source code, the issue tracker and the releases
- the technologies the app is built with
- the licence notice and the full text of every licence that ships in the APK
- a short privacy summary

## Building

Requirements: Android Studio with its bundled JDK (Java 17 or later) and the Android SDK for API 37.

```bash
./gradlew :app:assembleDebug
```

```bash
./gradlew :app:testDebugUnitTest
```

```bash
./gradlew :app:connectedDebugAndroidTest
```

On Windows use `gradlew.bat`. If `JAVA_HOME` isn't set, point it at Android Studio's `jbr` folder.

### Stack

Kotlin, Jetpack Compose with Material 3, Navigation Compose, Room, Hilt, Retrofit with OkHttp, and
kotlinx.serialization. Source layout under `app/src/main/java/com/emutoolbox/`:

| Package | Contents |
| --- | --- |
| `shell` | App shell, drawer navigation and routes |
| `updates` | Apps screen, Refresh, filters |
| `details` | Details screen and downloads |
| `sources` | Settings, add and edit source screens, source repository |
| `domain` | Source URL parsing and hosts, tags, APK selection, release-note links, update rules |
| `data` | Room database, the GitHub API client and the git.eden-emu.dev (Forgejo) client |
| `ui/theme` | Game Boy palette and component styles |

### GitHub sign-in client ID

Sign-in uses GitHub's OAuth device flow, which needs the client ID of a GitHub OAuth App (the client ID
is public; no client secret is used). To set one up:

1. On GitHub, go to **Settings → Developer settings → OAuth Apps → New OAuth App**. Any homepage and
   callback URL will do (the device flow doesn't use the callback).
2. Tick **Enable Device Flow** and save.
3. Put the client ID in `local.properties`, the `GITHUB_CLIENT_ID` environment variable or
   `gradle.properties`:

   ```properties
   github.clientId=Ov23li...
   ```

Builds without a client ID still work; Settings then says sign-in is not set up.

### Release signing

Release builds are signed when these keys are in the gitignored `local.properties`:

```properties
release.storeFile=C:/path/to/emutoolbox-release.jks
release.storePassword=...
release.keyAlias=...
release.keyPassword=...
```

or the matching `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS` and
`RELEASE_KEY_PASSWORD` environment variables. Without them, `assembleRelease` produces an unsigned APK.
Keep the keystore backed up: every update must be signed with the same key.

### Publishing a release

`scripts/release.ps1` builds the signed release APK and publishes it as GitHub release
`v<versionName>`. It checks first that the working tree is clean, `main` is pushed, the tag doesn't
exist yet, the GitHub CLI is signed in and signing is configured. It never commits or pushes.

```powershell
./scripts/release.ps1 -NotesFile notes.md
```

Options: `-Prerelease`, `-Draft`, and `-DryRun` (build and verify without publishing). In Claude Code,
the `/release` command bumps the version if needed, writes the release notes and runs the script.

## License

Copyright © 2026 yorchmur. EmuToolBox is free software: you can redistribute it and/or modify it under
the terms of the GNU General Public License v3.0. It comes with no warranty. See [LICENSE](LICENSE).

The third-party libraries it bundles keep their own licences, which are listed in the app under
**About → Open-source licences**. When you add a dependency, run
`./gradlew :app:exportLibraryDefinitions` and check that its licence can be combined with GPL-3.0. Apache 2.0, MIT and BSD
are fine. GPL-2.0-only, proprietary or unknown licences are not.

## Development workflow

- Every commit bumps `versionCode` by 1 and the patch number of `versionName` in
  `app/build.gradle.kts` (see [CLAUDE.md](CLAUDE.md)).
- Features are specified with [OpenSpec](https://github.com/Fission-AI/OpenSpec). The current
  behaviour is described in `openspec/specs/` (`app-shell`, `github-account`, `source-management`,
  `update-checking`, `release-details`, `visual-theme`), and proposed changes live in `openspec/changes/`.

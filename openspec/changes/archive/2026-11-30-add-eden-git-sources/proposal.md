# Proposal

## Why

Eden, the Switch emulator, publishes its releases on its own git server, `https://git.eden-emu.dev`, not on GitHub. EmuToolBox only accepts `https://github.com/<owner>/<repo>` sources, so users can't watch Eden for new releases or download its APKs. That gap matters because Eden is one of the emulators this app is meant to track.

## What Changes

- The "Source" field on the add and edit screens also accepts `https://git.eden-emu.dev/<owner>/<repo>`. It allows the same trailing `/` and `.git`, plus that server's page suffixes: `/releases`, `/releases/latest`, `/releases/tag/<tag>` and `/src/branch/<ref>`. The value is saved normalised. No other host is accepted: the allow-list is exactly `github.com` and `git.eden-emu.dev`.
- Source identity includes the host. `github.com/a/b` and `git.eden-emu.dev/a/b` are different sources and can both be saved. The duplicate check compares host, owner and repo, ignoring letter case. Moving a source to the other host counts as a repository change, so its release information is reset.
- Refresh looks up an Eden source's latest release through that server's release API. The same rules apply as for GitHub:
  - drafts are never counted
  - the "Include pre-releases" switch decides whether pre-releases count
  - APK and ZIP assets are kept
  - failures stay per source
- Details works the same for Eden sources. "Web" opens the release page on git.eden-emu.dev. "Download" fetches the chosen APK or ZIP over HTTPS, with the existing selection, drivers and safe-file-name rules.
- Eden nightly builds (`https://git.eden-emu.dev/eden-ci/nightly`) attach no files. Their APKs are only linked from the release notes, on `nightly.eden-emu.dev`. For an Eden release with no attached APK or ZIP, the app takes the APKs from those links. It accepts only https links to `eden-emu.dev` hosts that end in `.apk`, caps how much of the notes it reads and how many links it keeps, and never takes ZIPs from notes. GitHub sources never read notes.
- When a release has several APKs and none matches the device's architecture or is marked "universal", "Download" shows the file list to choose from instead of picking the first. This applies to every source. Eden ships standard, optimized, legacy and ChromeOS APKs with no architecture in their names, so today's rule would pick the ChromeOS build.
- When an Eden source can't be reached at the connection level, its panel says the server couldn't be reached and names it, instead of "no network". GitHub sources keep "no network".
- User-facing text stops assuming GitHub. This covers the Source hint and the invalid-URL error, which name both hosts, and the rate-limit reason for an Eden source.
- The GitHub token is never sent to git.eden-emu.dev, and requests to Eden carry no credentials.
- The export/import file keeps format version 1. An entry's `source` may now be an Eden URL, and import validates it with the same host-aware rules. Older app versions count such entries as invalid and skip them.
- Upgrading keeps every saved source, its order, tags, pre-release setting and release information. Existing sources are GitHub sources.

Out of scope: signing in to git.eden-emu.dev, any host other than the two above, and installing APKs.

## Capabilities

### New Capabilities
<!-- none -->

### Modified Capabilities
- `source-management`: the Source URL rule accepts git.eden-emu.dev repositories. Duplicates and "same repository" are judged by host, owner and repo. Import validates Eden URLs. Sources survive the upgrade that adds hosts. The add/edit hint and error name both hosts.
- `update-checking`:
  - Refresh checks each source on its own host.
  - A new "server couldn't be reached" failure reason for Eden sources.
  - A host-neutral rate-limit reason.
  - HTTPS-only transport and the cache rules cover both hosts.
  - "Results apply only to the repository checked" compares the host too.
- `release-details`: "Web" opens the release page on the source's own host. Downloads for Eden sources follow the existing HTTPS and file-handling rules, including files served from `stable.` and `nightly.eden-emu.dev`. APK links are read from Eden release notes when no file is attached, and those links are treated as untrusted. For every source, APK selection shows a list when several APKs exist and none fits the device.
- `github-account`: the token is sent only to the GitHub API host. Requests to git.eden-emu.dev carry no token, whether the user is signed in or not.

## Impact

- **Domain**: `domain/GitHubSource.kt` becomes a host-aware repository reference and parser (GitHub plus git.eden-emu.dev). `domain/CheckResult.kt` gets a "server unreachable" error. `ReleaseChecker` receives the host.
- **Network**: a new Forgejo/Gitea v1 releases client and checker beside `data/network/GitHubApi.kt` and `GitHubReleaseChecker.kt`, with its own error classifier. Its base URL is `https://git.eden-emu.dev/api/v1/`. It shares the on-device HTTP cache directory rules and has no `AuthInterceptor`. A routing checker is bound in `di/Modules.kt`.
- **Data**: `source` gains a `host` column (default `github.com`), through a Room auto-migration from schema 3 to 4. GitHub rows keep their `repoKey`. Eden rows get a host-prefixed `repoKey`, so the existing unique index, duplicate checks and "same repository" checks keep working unchanged.
- **Refresh**: `updates/RefreshUseCase.kt` passes the host and maps the new error kind. `PanelErrorKind` gains an appended value.
- **UI/strings**: `res/values/strings.xml` changes the Source hint, the invalid-URL error, the Settings empty text, the rate-limit reasons and the new unreachable reason. The Apps panel reason mapping gets the new kind.
- **Tests**: the parser, the Eden checker against canned JSON (MockWebServer), the routing, the migration (androidTest `MigrationTest`), the repository duplicate and host-change rules, and the token-host scoping.
- **Details**: `domain/ApkSelector.kt` (`selectApk`/`downloadCandidates` drop the "first APK" fallback and return every APK when none fits). A new `domain/ReleaseNotes.kt` extracts APK links from notes. `ReleaseDto` gets an optional `body`. The existing file list UI in `DetailsScreen` is reused unchanged.
- **Verified**: the Eden server's API was checked against the live server on 2026-11-30 (Forgejo 17.0.1). The findings are in design.md's "Verified API".

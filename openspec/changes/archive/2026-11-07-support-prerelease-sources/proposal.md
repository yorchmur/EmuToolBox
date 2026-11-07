# Proposal

## Why

Some projects publish APKs only as GitHub pre-releases. One example is `https://github.com/sassiestrhihno/boxshelf-beta`, where every release from v1.82.0-beta.2 to beta.8 is marked Pre-release. EmuToolBox looks up only `releases/latest`, which leaves pre-releases out, so these sources always fail with "no releases" even though they have APKs to download. Pasting the URL from a browser's Releases page (`…/releases`) is also rejected, so users must trim the URL by hand before they can add the source.

## What Changes

- **Per-source "Include pre-releases" switch** on the Add and Edit source screens. It is off by default.
  - **Off:** behaviour stays as today, using the newest stable release.
  - **On:** Refresh uses the newest release, stable or pre-release, and never a draft.
  - The setting is saved with the source.
- **Clearer reason for pre-release-only repositories:** when the switch is off and the repository has only pre-releases, the panel says that only pre-releases are available instead of "no releases". This points the user to the switch.
- **Turning the switch on or off keeps the stored release information** until the next Refresh, the same way a Name or Tags edit does.
- **Pasted GitHub URLs are accepted.** A Source value may end in `/releases`, `/releases/latest`, `/releases/tag/<tag>` or `/tree/<ref>`. It is saved normalised to `https://github.com/<owner>/<repo>`. All other extra paths, hosts, schemes, queries and fragments are still rejected.
- **Existing sources survive the upgrade** with the switch off, so they behave exactly as before.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `source-management`: the Source URL rule accepts the listed GitHub page suffixes. A new "Include pre-releases" switch is added to the add and edit screens and saved per source. Changing the switch alone keeps release information. Saved sources survive the database upgrade.
- `update-checking`: "Refresh checks the latest release" now depends on the source's pre-release setting. A new failure reason covers "only pre-releases".

## Impact

- **Domain:** `parseGitHubSource` (`domain/GitHubSource.kt`), `ReleaseChecker` / `CheckError` (`domain/CheckResult.kt`).
- **Network:** `GitHubApi` gains the releases-list endpoint. `GitHubReleaseChecker` and `GitHubErrorClassifier` choose between endpoints and tell "only pre-releases" apart from "no releases" and "not found".
- **Data:** `SourceEntity` gains an `includePrereleases` column. `PanelErrorKind` gains a value. `AppDatabase` goes from version 2 to 3 with an auto-migration, and the exported schema `app/schemas/.../3.json` is added.
- **UI:** `AddSourceScreen` / `AddSourceViewModel` (switch, saved state), `SourceRepository.add/update`, `RefreshUseCase`, the Apps panel reason text and `strings.xml`.
- **Tests:** `GitHubSourceTest`, `GitHubReleaseCheckerTest`, `SourceRepositoryTest`, `AddSourceViewModelTest`, `RefreshUseCaseTest`, `MigrationTest`, `AddSourceTest` / `EditSourceTest`.
- **Out of scope:** a pre-release badge on panels or Details; following the user's GitHub release notifications; authenticated API calls.

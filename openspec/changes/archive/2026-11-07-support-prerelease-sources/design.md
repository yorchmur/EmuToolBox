# Design

## Context

- **Release lookup:** `GitHubReleaseChecker.check(owner, repo)` calls `GET repos/{o}/{r}/releases/latest`. On a 404 it makes one follow-up call, `GET repos/{o}/{r}`, to tell "no releases" apart from "repository not found". `releases/latest` never returns drafts or pre-releases.
- **URL parsing:** `parseGitHubSource` requires exactly two path segments, with an optional trailing `/` or `.git`, and rejects queries, fragments, ports and user-info. The saved URL is rebuilt from owner and repo, and `repoKey` (lower-cased `owner/repo`) decides whether an edit changed repository.
- **Database:** `SourceEntity` has no release-selection setting. The database is at version 2 with exported schemas and Room auto-migrations, as in `MigrationTest.migrate1To2…`.
- **Failure reasons:** reasons flow `CheckError` → `PanelErrorKind`, which Room stores by enum name → `CheckError` → the reason string on the Apps panel.

## Goals / Non-Goals

**Goals:**
- Keep the number of GitHub requests per source per Refresh the same as today: one on success, two on the 404 path. Unauthenticated callers get only 60 requests an hour.
- Sources with the switch off must make the same request as today, `releases/latest`, so their results cannot change.

**Non-Goals:**
- Telling a pre-release apart from a stable release anywhere in the UI.
- Semantic version ordering. "Newest" means GitHub's own order.

## Decisions

### 1. Two lookup paths, chosen by the source setting
- **Switch off:** keep `releases/latest`. It is the only endpoint whose "newest stable" is exact. If we filtered the list endpoint ourselves, we could miss the stable release when more pre-releases than one page holds were published after it.
- **Switch on:** call `GET repos/{o}/{r}/releases?per_page=10` and take the first entry with `draft == false`. GitHub lists releases newest first. Anonymous callers never see drafts, but the filter costs nothing and guards against a future token. Ten entries give some room without a large payload.
  - 404 → `NotFound`.
  - An empty list, or only drafts → `NoReleases`.

*Alternative considered:* always using the list endpoint. That was rejected because of the paging gap above, and because it would change behaviour for existing sources.

### 2. Replace the repository probe with a one-item release list
On the switch-off 404 path, call `GET repos/{o}/{r}/releases?per_page=1` instead of `GET repos/{o}/{r}`:
- 404 → `NotFound`.
- `[]` → `NoReleases`.
- A non-empty list → the new `CheckError.OnlyPreReleases`. `latest` 404'd, so whatever is listed must be a pre-release.

This answers both questions with the same single follow-up request. `GitHubApi.repository` and `RepositoryDto` become unused and are removed.

### 3. `ReleaseChecker.check(owner, repo, includePrereleases)`
The setting is passed in by `RefreshUseCase` from the `SourceEntity` it already loads. The checker stays stateless and has no database access. `ReleaseDto` gains `draft` and `prerelease`, both defaulting to `false`. `prerelease` is not needed for selection, but it is parsed so tests can describe fixtures honestly.

### 4. Data model
- **Source setting:** `SourceEntity.includePrereleases: Boolean`, declared with `@ColumnInfo(defaultValue = "0")`.
- **Migration:** `AppDatabase` goes to version 3 with `AutoMigration(from = 2, to = 3)`. The new schema `app/schemas/com.emutoolbox.data.db.AppDatabase/3.json` is committed.
- **Error kind:** `PanelErrorKind.ONLY_PRERELEASES` is added at the end. The enum is stored as TEXT by name, so no migration is needed for it.
- **Saving an edit:** `SourceDao.updateRow` also writes `includePrereleases`. `repoChanged` is still computed from `repoKey` alone, so changing the switch keeps release information, as the spec requires. The next Refresh overwrites the panel as usual.

### 5. Lenient URL parsing
After the scheme, host, port, user-info, query and fragment checks, split the path into segments. Accept `owner/repo` followed by one of:

| Suffix | Rule |
|---|---|
| *(none)* | `repo` may end in `.git` |
| `releases` | |
| `releases/latest` | |
| `releases/tag/<1+ segments>` | |
| `tree/<1+ segments>` | |

A single trailing `/` is allowed. Empty segments are rejected anywhere: `a/b//releases` and `a/b/tree/` are refused.

Suffix segments after `tag/` and `tree/` are thrown away, so they only need to be non-empty. Tags may contain percent-encoded characters such as `%2B`. `.git` combined with a suffix is rejected, because GitHub never produces it.

The suffixes are matched against an allow-list, not by "ignore everything after repo". This keeps URLs such as `/issues`, or GitHub pages that are not repositories, clearly rejected.

### 6. UI
- **The switch:** `AddSourceScreen` gets a row under Tags: a label, supporting text and a `Switch`. The whole row is clickable through `Modifier.toggleable(role = Role.Switch)`, so TalkBack reads the label and state once.
- **Saved state:** `AddSourceViewModel` keeps the value in `SavedStateHandle` under a new key next to name, source and tags. `prefill` loads it, and `save` passes it to `SourceRepository.add/update`.
- **Reason text:** `AppsScreen` maps `OnlyPreReleases` to a new `reason_only_prereleases` string, for example "only pre-releases (turn on Include pre-releases in Settings)".

## Risks / Trade-offs

- **[GitHub list order is not formally documented as newest-first]** → GitHub sorts by creation date in practice, and `releases/latest` relies on the same ordering. A test fixture pins the "first non-draft wins" rule, so a change would show up as wrong tags, not crashes.
- **[More than 10 drafts ahead of the newest published release]** → Only possible with an authenticated token, which the app does not use. The result is `NoReleases`, not a wrong release.
- **[Turning the switch on keeps stale "update available" signs until Refresh]** → This matches the existing rule for Name and Tags edits, and the spec states it explicitly. Refresh is one tap.
- **[Room enum read by an older build after a downgrade]** → Downgrades are not supported (no `fallbackToDestructiveMigrationOnDowngrade` change is planned). Room would fail the same way for any schema bump.

## Migration Plan

Ship as a normal update. The auto-migration adds the column with default `0`, so every existing source keeps today's behaviour. `MigrationTest` gains `migrate2To3…`, which checks that sources, tags, panels and assets survive and that the new column reads `0`. Rollback means installing the previous APK over a version 3 database, which is not supported (see Risks).

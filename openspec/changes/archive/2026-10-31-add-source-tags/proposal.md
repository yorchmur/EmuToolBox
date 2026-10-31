# Proposal

## Why

The Apps screen lists every watched repository in one flat list. As the list grows, there is no way to group sources, for example by console or by emulator family, or to look at one group at a time. Tags give each source a lightweight grouping, and a tag filter on Apps lets the user narrow the list to one group.

## What Changes

- The Add and Edit source screens get an optional third text field, "Tags". Tags are separated by commas. Saved tags are tidied: entries are trimmed, empty entries are dropped, and duplicates are removed ignoring letter case (the first spelling is kept).
- Tag input is capped at 20 tags of at most 30 characters each. Going over the cap shows an inline error on the Tags field and nothing is saved.
- Each row in the Settings source list shows its tags on a small second line under the Name, truncated with an ellipsis. There is no new column, so Name and Source keep their widths.
- The Apps screen gets a filter button in the top app bar, to the left of "Refresh". Tapping it opens a drop-down with "All" first, then every distinct tag of the panels on screen, sorted alphabetically ignoring case.
- Choosing a tag shows only the panels whose source has that tag (matching ignores letter case). Choosing "All" removes the filter.
- While a tag is selected, the filter button shows an active style and a line above the list names the selected tag.
- While a tag is selected, the update counter counts only the updates among the panels shown.
- If the selected tag stops existing on every panel, for example because its source was deleted or the tag was edited away, the filter falls back to "All".
- When the filter leaves no panels, Apps shows a "no apps match" message instead of the "add a source in Settings" empty state.
- The selected tag survives rotation and theme changes. A fresh launch starts on "All".
- The database moves from version 1 to version 2 and gains a tags column. Existing installs keep their sources and release information through the upgrade.
- Editing only the tags is a same-repository edit and keeps all release information.

This is the first of two changes split from one prompt (`prompts/1-Tags and filters.md` in this change folder). The second change, `filter-by-updates`, makes the update counter tappable to show only apps with updates, and defines how that filter combines with this one.

## Capabilities

### New Capabilities

_None._

### Modified Capabilities

- `source-management`: adds the Tags field to the add and edit screens, the tag normalisation and limits, the tags line in the Settings list, and keeping sources through the database upgrade. Tag-only edits keep release information.
- `update-checking`: adds the tag filter button, its drop-down and "All", the fallback when the selected tag disappears, the no-match empty state, and how long the filter lasts. The Apps screen layout gains the filter button. While a tag is selected, the update counter counts only the panels shown.
- `visual-theme`: adds the filter button's inactive and active styles within the Game Boy palette and its contrast rules.

## Impact

- **Data**: `data/db/Entities.kt` (a `tags` column on `source`, defaulting to empty), `data/db/AppDatabase.kt` (version 2 with an auto-migration from 1), and `app/schemas/.../2.json` (new exported schema). `data/db/SourceDao.kt` (insert/update carry tags) and `data/db/PanelDao.kt` (`observePanels` and `PanelWithSource` carry the source's tags).
- **Domain**: a new tag parsing and normalisation helper alongside `domain/GitHubSource.kt`.
- **Sources**: `sources/SourceRepository.kt` (`add`/`update` accept tags and report a tag-limit error), `sources/AddSourceViewModel.kt` (Tags input in `SavedStateHandle`, prefilled on edit), `sources/AddSourceScreen.kt` (Tags field), `sources/SettingsViewModel.kt` and `sources/SettingsScreen.kt` (tags line under the Name).
- **Apps**: `updates/AppsViewModel.kt` (selected tag in `SavedStateHandle`, tag list, filtering and counter over the shown panels) and `updates/AppsScreen.kt` (filter button, drop-down, selected-tag line, no-match message).
- **Build**: `app/build.gradle.kts` adds the schemas folder to the androidTest assets for migration testing.
- **Resources**: new strings in `res/values/strings.xml`.
- **Tests**: unit tests for normalisation, limits, repository and ViewModels, and the fake database. Instrumented tests for the 1→2 migration, the form, the Settings tags line and the Apps filter.
- **Network**: none. Tags stay on the device and never reach a GitHub request.

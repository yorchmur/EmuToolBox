# Tasks

## 1. ViewModel: updates-only state

- [x] 1.1 Confirm that `add-source-tags` is applied: `AppsViewModel` takes `SavedStateHandle` and exposes `selectedTag`, `hasAnyPanels` and the tag-filtered `updateCount`. Stop and apply that change first if it is not.
- [x] 1.2 Add a `KEY_UPDATES_ONLY` boolean flow, an `updatesOnly` field on `AppsUiState` and `toggleUpdatesOnly()`. Apply the updates filter after the tag filter, keeping `updateCount` computed before it (design.md "Filter order"). Verify with new `AppsViewModelTest` cases: on shows only update-available panels; off restores the list; both filters on give the intersection; choosing "All" keeps `updatesOnly`; toggling keeps `selectedTag`; the filter stays on when the last update is downloaded and `panels` becomes empty while `hasAnyPanels` stays true; and a new ViewModel over the same `SavedStateHandle` keeps `updatesOnly`.

## 2. Counter toggle and style

- [x] 2.1 Make `UpdateCounter` take `active: Boolean` and `onToggle`. Wrap it in a `toggleable` `Box` with `Role.Switch` (no `minimumInteractiveComponentSize()`; see design.md), and move the `testTag` and the semantics (count description and state description) onto the wrapper. Add the `apps_updates_filter_on` / `apps_updates_filter_off` strings. Verify with `AppsScreenTest` cases: tapping toggles the panel list; `assertIsOn`/`assertIsOff` follow the state; the content description is still "2 updates available"; the node's touch bounds are at least 48dp; and the state survives `activityRule.scenario.recreate()`.
- [x] 2.2 Add the active style: a 2dp `GameBoy.Ink` ring in the badge's shape, and a 14dp filter-list icon (the local `FilterListIcon`; see design.md) before the number tinted with the badge content colour, both only when `active`. Verify that the existing fill-sampling tests still pass and add cases for the ring (sample just outside the fill edge for `Ink`) and the icon (`onNodeWithTag("update_counter_filter_icon", useUnmergedTree = true)` exists only when active) at counts 0 and 2.
- [x] 2.3 Add an "ink ring on body" non-text pair (`Ink` against `Body` ≥ 3:1) to `PaletteContrastTest`. Verify that `./gradlew :app:testDebugUnitTest` passes.

## 3. Integration

- [x] 3.1 Run `./gradlew :app:testDebugUnitTest :app:lintDebug` and the full `connectedDebugAndroidTest` suite. All must pass with no new lint warnings. Check by hand on a 320dp-wide emulator that the filter button, Refresh and the toggle counter fit without clipping, and that TalkBack announces the counter as a switch with its count.

## Workflow follow-up

- Bump `versionCode` in `app/build.gradle.kts` in the same commit, as `CLAUDE.md` requires.
- Run `/opsx:verify`, then archive the change once it is reviewed, after `add-source-tags` has been archived.

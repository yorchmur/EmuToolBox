# Tasks

## 1. Gap before the counter

- [x] 1.1 In the Apps `TopAppBar.actions` in `updates/AppsScreen.kt`, pass `modifier = Modifier.padding(start = 8.dp)` to `UpdateCounter` (design.md "Start padding passed in from the top bar"). Leave `UpdateCounter`, `RefreshButton` and `FilterButton` unchanged. Verify with a new `AppsScreenTest` case that `update_counter.boundsInRoot.left - refresh_button.boundsInRoot.right` is at least 8dp with the updates filter off, and again after tapping the counter so it shows its active style.
- [x] 1.2 Check the "Apps" title at 320dp width with the updates filter off and on, at counts 0 and 2. If it wraps in either state, apply the fallback in design.md "Paying for the width if the title wraps" (trim Refresh's end content padding by 8dp) and check again. Verify that the title is on one line in all four cases.

## 2. Integration

- [x] 2.1 Run `./gradlew :app:testDebugUnitTest :app:lintDebug` and the full `connectedDebugAndroidTest` suite. All must pass with no new lint warnings, including the existing `filterButtonIsLeftOfRefresh`, counter fill, ring and touch-target tests.

## Workflow follow-up

- Bump `versionCode` and the patch number of `versionName` in `app/build.gradle.kts` in the same commit, as `CLAUDE.md` requires.
- Run `/opsx:verify`, then archive the change once it is reviewed.

# Proposal

## Why

The update counter tells the user how many apps have a new release, but finding them means scanning every panel for the update-available sign. Making the counter itself a toggle gives a one-tap view of just the apps that need attention.

## What Changes

- The update counter on the Apps screen becomes a toggle. Tapping it shows only the panels marked "update available". Tapping it again shows all panels.
- While the updates filter is on, the counter shows an active style: a dark outline ring and a filter icon beside the number. It differs from the off state by shape, not only by colour, and keeps its existing blue or grey fill rules.
- The updates filter is independent of the tag filter from `add-source-tags`. Each keeps its own state, and when both are on, only panels with the selected tag *and* an update are shown. Choosing "All" in the tag menu does not turn off the updates filter, and toggling the counter does not change the selected tag.
- The number on the counter is unchanged by the updates filter: it still counts updates among the panels the tag filter shows.
- The counter stays tappable at 0. If the updates filter is on and the count falls to 0 (for example after a download completes), the filter stays on and the "no apps match" message is shown until the user taps the counter again.
- For accessibility, the counter is announced as a toggle with its on/off state as well as its count, and its touch target is at least 48dp.
- The updates filter survives rotation and theme changes. A fresh launch starts with it off.

This is the second of two changes split from one prompt. The prompt is filed with the first change: `openspec/changes/add-source-tags/prompts/1-Tags and filters.md`. Apply this change after `add-source-tags`, which adds the Apps filter state, the no-match message and the tag-filtered counter that this change builds on.

## Capabilities

### New Capabilities

_None._

### Modified Capabilities

- `update-checking`: the update counter becomes a toggle that filters the panels to those with an update. It combines with the tag filter, keeps its behaviour at 0, and lasts as long as the tag filter does.
- `visual-theme`: adds the counter's active style (outline ring and icon) with its contrast rules, and a minimum touch target for the counter.

## Impact

- **Apps**: `updates/AppsViewModel.kt` (an `updatesOnly` flag in `SavedStateHandle`, applied after the tag filter) and `updates/AppsScreen.kt` (`UpdateCounter` turns into a toggleable control with an active style).
- **Resources**: new strings in `res/values/strings.xml` for the toggle's state description.
- **Tests**: `AppsViewModelTest` (filtering, combination, stays on at 0, lifetime), `AppsScreenTest` (toggle, active style, semantics) and `PaletteContrastTest` (outline ring against the top bar).
- **Data / network**: none. There is no database change.

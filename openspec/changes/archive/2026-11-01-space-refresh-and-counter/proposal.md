# Proposal

## Why

On the Apps screen the update counter sits right against the Refresh button. Its outer padding is 4dp, and none while the updates filter is on, so the active ring touches the button. The two read as one control. The user wants the filter button and the Refresh button moved a little to the left so the counter stands apart.

## What Changes

- A fixed gap of at least 8dp separates the Refresh button's right edge from the update counter's left edge, both with the updates filter on and off.
- The counter stays at the top right. Because the top bar's actions are right-aligned, the filter button and the Refresh button shift left by the size of the new gap. Their order, size and look do not change.
- The "Apps" title still fits on one line at 320dp width, as it does now.
- The counter's colours, ring, icon, number, touch target and spoken description do not change.

## Capabilities

### New Capabilities

_None._

### Modified Capabilities

- `update-checking`: the "Apps screen layout" requirement adds a visible gap between the Refresh button and the update counter, with a scenario for each filter state.

## Impact

- **Screen**: `updates/AppsScreen.kt`, the `actions` slot of the Apps `TopAppBar` (where `UpdateCounter` is placed). `UpdateCounter` itself, `RefreshButton` and `FilterButton` are unchanged.
- **Tests**: `AppsScreenTest` gets a check that the gap is at least 8dp with the filter off and on. The existing order test (`filterButtonIsLeftOfRefresh`) and the counter fill, ring and touch-target tests keep passing.
- No new dependencies, no data, network or behaviour changes.

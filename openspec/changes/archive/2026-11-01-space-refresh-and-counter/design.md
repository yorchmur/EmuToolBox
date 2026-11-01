# Design

## Context

- The Apps `TopAppBar.actions` row in `updates/AppsScreen.kt` holds `FilterButton`, `RefreshButton` and `UpdateCounter`, right-aligned with no spacing between them.
- `UpdateCounter` pads itself by `gap` on both sides: 4dp while inactive, 0dp while active, so that the ring and icon fit without wrapping the "Apps" title at 320dp (see the archived `filter-by-updates` design). Its `testTag("update_counter")` is applied after that padding, so the tagged node's bounds are the badge (inactive) or the ring (active), not the padding.
- The counter relies on Compose's touch-area extension for its 48dp target rather than `minimumInteractiveComponentSize()`, for the same width reason.

## Goals / Non-Goals

**Goals:**
- Put a gap of at least 8dp between Refresh and the counter in both states, with the smallest width cost.

**Non-Goals:**
- Changing `UpdateCounter`'s own padding rules, its look or its semantics.
- Changing spacing between the filter button and Refresh, or the counter's distance from the screen edge.

## Decisions

### Start padding passed in from the top bar
Pass `modifier = Modifier.padding(start = 8.dp)` to `UpdateCounter` at its call site in `actions`. `UpdateCounter` already takes a `modifier` and applies it before its own `gap` padding and test tag, so the 8dp sits outside the counter in both states. The visible gap becomes 12dp while inactive (8 + 4) and 8dp while active (8 + 0).
- *Alternative*: a `Spacer(Modifier.width(8.dp))` between `RefreshButton` and `UpdateCounter`. Same layout, but the spacing then lives apart from the element it belongs to. Either is fine; the modifier keeps the call site to one line.
- *Alternative*: raise `gap` inside `UpdateCounter`. That widens both sides, including the right edge, and re-opens the active-state width budget the earlier change tuned. Rejected.
- *Alternative*: make the gap equal in both states (e.g. 8dp start padding only while active). Adds state-dependent spacing for a 4dp difference the user does not see as a problem. Rejected.

### Paying for the width if the title wraps
The row grows by 8dp. If the "Apps" title wraps at 320dp with the filter on (the widest state), trim Refresh's own end padding: pass `contentPadding = ButtonDefaults.ContentPadding` with `end` reduced by 8dp to `PrimaryActionButton` in `RefreshButton`. This keeps the total width unchanged and only tightens space inside the red button after the label. Apply this only if the 320dp check fails.

## Risks / Trade-offs

- [The 8dp widens the actions row and could wrap the title at 320dp] → Checked in a task at 320dp in both filter states; fallback above.
- [The counter's extended 48dp touch area reaches further left than its badge] → With the gap, less of that area overlaps Refresh than before. Taps inside Refresh's bounds still go to Refresh.

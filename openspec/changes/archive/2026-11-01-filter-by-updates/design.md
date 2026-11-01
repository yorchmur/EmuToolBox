# Design

## Context

- This change assumes `add-source-tags` has been applied. `AppsViewModel` then takes a `SavedStateHandle`, keeps the selected tag under its own key, derives `panels` (tag-filtered), `updateCount` (over those panels) and `hasAnyPanels`, and `AppsScreen` shows the no-match message when `hasAnyPanels && panels.isEmpty()`.
- `UpdateCounter` in `updates/AppsScreen.kt` is a Material3 `Badge` with `clearAndSetSemantics { contentDescription = … }`, about 20dp tall, inside `TopAppBar.actions` with 12dp horizontal padding.
- Instrumented tests already sample the counter's fill colour (`AppsScreenTest`, "counter fill"), so the fill must stay in the badge's left padding area.

## Goals / Non-Goals

**Goals:**
- Add one boolean of state and one extra filter step without changing how the tag filter or the counter number work.

**Non-Goals:**
- Changing the counter's number, its fill colours, or the panels' signs.
- Remembering the filter across launches.

## Decisions

### Filter order: tag first, then updates
`AppsViewModel` combines the panel flow with the two saved-state flows (`KEY_TAG`, `KEY_UPDATES_ONLY`). It applies the tag filter to get the tag-shown list and computes `updateCount` from that list, as before. It then applies `updatesOnly` to produce the displayed `panels`. Counting before the updates step keeps the number stable when the toggle flips. Counting after it would give the same number anyway, but would make the order of the two steps matter in code that should not care.
- `toggleUpdatesOnly()` flips the saved boolean. Nothing clears it automatically, so it stays on at 0 as the spec requires.
- `isFilterEmpty` (no-match message) stays `hasAnyPanels && panels.isEmpty()` and now covers both filters with no new branch.

### Counter as a `toggleable` wrapper around the existing badge
Wrap the `Badge` in a `Box` with `Modifier.toggleable(value = updatesOnly, role = Role.Switch, onValueChange = { onToggleUpdatesOnly() })`, keeping the existing 4dp horizontal padding. The 48dp touch target comes from Compose's automatic touch-area extension for clickable nodes smaller than the minimum touch target, which `touchBoundsInRoot` reports.
- *Alternative*: `minimumInteractiveComponentSize()`. It enlarges the layout, not only the hit area: the counter grew from about 32dp to 48dp wide and the "Apps" title wrapped onto two lines at 320dp. Rejected after the 320dp check.
- Semantics: the toggleable `Box` sets `contentDescription` (the plural count string) and `stateDescription` ("Showing only updates" / "Showing all apps") with plain `semantics`, so the node a screen reader focuses holds the role, state and count. `testTag("update_counter")` moves with it. Only the digit uses `clearAndSetSemantics {}`, so its text is not read after the description, and the icon has no content description. The wrapper does not use `clearAndSetSemantics`: that would hide the `update_counter_badge` and `update_counter_filter_icon` test tags from the unmerged tree, which the fill, ring and icon tests need. The announcement is the same either way.
- *Alternative*: `IconToggleButton` with the badge inside. It brings its own 40dp container and ripple shape, which fights the badge look and the existing fill-sampling test. Rejected.
- *Alternative*: Material `FilterChip`. Its pill shape and selected-colour behaviour clash with the visual-theme rules ("Flat, square shapes", fixed fills). Rejected.

### Active style: ring plus icon, fills unchanged
In the active state, add `Modifier.border(2.dp, GameBoy.Ink, CircleShape)` around the badge, using the same shape as the badge, and a 14dp filter-list icon tinted with the badge's `contentColor` before the number. Fills still come from the existing `count > 0` rule, so "Blue update counter" needs no change. The icon is placed after the left padding so that the fill-sampling test still reads the fill.
- Icon source: the icon is the local `FilterListIcon` vector in `AppsScreen.kt`, the same one the tag filter button uses, not `Icons.Filled.FilterList`. That icon is only in `material-icons-extended`, which the app does not depend on, and reusing the local vector makes the two filter controls match.
- Width: the ring and icon add about 22dp, which wrapped the "Apps" title at 320dp. While active, the counter drops its 4dp outer padding and the digit's 4dp side padding, so the active counter is about 4dp wider than the inactive one instead of about 20dp.
- Contrast: `Ink` against `Body` is far above 3:1. The icon uses the badge's text colour, which already passes 4.5:1 on both fills (white on blue, `InkMuted` on `Frame`), so it clears 3:1. Only the ring pair is new to `PaletteContrastTest`.

## Risks / Trade-offs

- [The extended touch area overlaps the Refresh button's edge] → Compose sends a tap inside Refresh's own bounds to Refresh, so only the 4dp gap and the area right of Refresh's edge reach the counter. Taps on the badge's left side within 48dp of its centre that land on Refresh go to Refresh. This is accepted in exchange for keeping the title on one line at 320dp.
- [Users may not discover that the counter is tappable] → The ripple on tap and the toggle role announced by screen readers make it discoverable. A tooltip is out of scope.
- [The filter staying on at 0 can look like data loss] → The no-match message and the active ring both show that a filter is on.

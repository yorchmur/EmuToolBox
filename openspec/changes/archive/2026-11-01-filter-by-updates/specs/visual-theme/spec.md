# Spec Delta

## ADDED Requirements

### Requirement: Active update counter style
While the updates filter is on, the update counter SHALL keep the fill and text colours set by "Blue update counter". It SHALL also add a dark outline ring around the counter and a small filter icon before the number, so the active state differs by shape and not only by colour. With the filter off, it SHALL show neither.

#### Scenario: Active with updates
- **WHEN** the updates filter is on and the counter shows 2
- **THEN** the counter is filled dark blue with light text, has a dark outline ring, and shows a filter icon before "2"

#### Scenario: Active at zero
- **WHEN** the updates filter is on and the counter shows 0
- **THEN** the counter is filled frame grey with muted dark text, has the dark outline ring, and shows the filter icon

#### Scenario: Inactive
- **WHEN** the updates filter is off
- **THEN** the counter shows no outline ring and no filter icon

### Requirement: Active counter contrast and size
The outline ring SHALL be at least 3:1 against the top bar grey. The filter icon SHALL be at least 3:1 against the counter's fill, and the number SHALL keep at least 4.5:1. The counter's touch target SHALL be at least 48dp by 48dp, even though its visible badge is smaller.

#### Scenario: Ring and icon contrast
- **WHEN** the counter is in its active style with either fill
- **THEN** the ring is at least 3:1 against the top bar grey and the icon at least 3:1 against the fill

#### Scenario: Touch target
- **WHEN** the user taps just outside the visible badge but within 48dp of its centre
- **THEN** the tap toggles the updates filter

# Spec Delta

## ADDED Requirements

### Requirement: Settings hub cards use the Game Boy palette
The "Credentials" and "Sources" option cards on the first-level Settings screen SHALL use the fixed Game Boy palette: body grey screen background, frame grey card containers with no drop shadow, flat corners (at most 8dp), and WCAG contrast minimums for the card title, subtitle, and trailing chevron.

#### Scenario: Settings hub cards match Game Boy style
- **WHEN** the user opens the first-level Settings screen
- **THEN** the "Credentials" and "Sources" cards are rendered in frame grey on the body grey background with no drop shadow, flat corners, and readable dark text and chevron

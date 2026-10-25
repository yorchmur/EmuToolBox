# Spec Delta

## ADDED Requirements

### Requirement: Blue update counter
When one or more updates are available, the update counter on the Apps screen SHALL be filled with a dark blue like the button lettering on the Game Boy, with light text. At 0 the counter SHALL be filled with the frame grey and use muted dark text. The blue SHALL be clearly different from the accent red and from the error colour. No other element SHALL change colour because of this.

#### Scenario: Updates available
- **WHEN** a refresh finishes with two panels marked update available
- **THEN** the counter shows 2, filled dark blue with light text

#### Scenario: No updates
- **WHEN** no panel is marked update available
- **THEN** the counter shows 0, filled frame grey with muted dark text

#### Scenario: Next to the Refresh button
- **WHEN** the counter shows a number above 0 beside the red "Refresh" button
- **THEN** the counter's blue is clearly different from the button's red

#### Scenario: Panel sign unchanged
- **WHEN** a panel shows the update-available sign
- **THEN** the sign's icon stays the accent red

## MODIFIED Requirements

### Requirement: Readable contrast
Every text colour SHALL have a contrast ratio of at least 4.5:1 with its background, and every icon and control boundary at least 3:1, as defined by WCAG 2.1. Disabled controls are exempt.

#### Scenario: Text on panels
- **WHEN** a panel shows its name, version, sign text and sign icon
- **THEN** the text is at least 4.5:1 and the icon at least 3:1 against the panel grey

#### Scenario: Text in green fields
- **WHEN** a text field shows typed text, a label or a placeholder
- **THEN** each is at least 4.5:1 against the field green

#### Scenario: Button labels
- **WHEN** a red or dark grey button is enabled
- **THEN** its label is at least 4.5:1 against its fill

#### Scenario: Update counter
- **WHEN** the counter shows a number above 0
- **THEN** the number is at least 4.5:1 against the blue fill, and the blue fill is at least 3:1 against the top bar grey

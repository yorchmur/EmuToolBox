# Spec Delta

## ADDED Requirements

### Requirement: Filter button style
With "All" chosen, the Apps filter button SHALL show a dark filter icon with no fill on the top bar grey. While a tag is selected, it SHALL be filled with the dark grey of the secondary actions and show a light icon, so active and inactive differ by fill and not only by colour. It SHALL NOT use the accent red or the counter blue. Its touch target SHALL be at least 48dp.

#### Scenario: No tag selected
- **WHEN** the Apps screen opens with "All" chosen
- **THEN** the filter button is a dark icon on the grey top bar without a fill

#### Scenario: Tag selected
- **WHEN** the user chooses a tag
- **THEN** the filter button is filled dark grey with a light icon, and neither red nor blue

#### Scenario: Contrast
- **WHEN** the filter button is shown in either style
- **THEN** its icon is at least 3:1 against what is behind it, and the active fill is at least 3:1 against the top bar grey

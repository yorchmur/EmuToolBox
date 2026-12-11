# Spec Delta

## ADDED Requirements

### Requirement: RetroAchievements screens use the Game Boy palette
The RetroAchievements Search/Favorites screen, Game Details screen, and full-screen Achievement Tracking view SHALL use the same fixed Game Boy body grey background, frame grey panels/cards with no drop shadow, accent red primary actions, dark grey secondary actions, flat corners (at most 8dp), and WCAG contrast minimums as the rest of the app.

#### Scenario: Tracking view palette
- **WHEN** the user opens full-screen achievement tracking mode with system dark mode enabled
- **THEN** the tracking view uses the fixed light Game Boy body grey background, frame grey sections and readable dark text

## MODIFIED Requirements

### Requirement: Screen-green text fields
The inside of the "Name", "Source", RetroAchievements search, and RetroAchievements "Username" and "Web API key" text fields SHALL be filled with a green like the Game Boy screen. The typed text, label and placeholder SHALL use dark green. The fill SHALL stay in the focused, unfocused, error and disabled states.

#### Scenario: Empty field
- **WHEN** the Add source screen opens
- **THEN** both fields are green inside, with a dark green label and placeholder

#### Scenario: Source error
- **WHEN** the Source field shows the invalid-URL error
- **THEN** the field stays green inside, and its outline and error message use the error colour

#### Scenario: RetroAchievements search and credential fields
- **WHEN** the user opens the RetroAchievements Search screen or the RetroAchievements sign-in dialog
- **THEN** the search, Username and Web API key fields are filled with the Game Boy screen green and use dark green text

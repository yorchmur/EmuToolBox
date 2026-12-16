# visual-theme Specification

## Purpose

Defines how EmuToolBox looks: a fixed retro palette and shape language inspired by the original Nintendo Game Boy, applied the same way on every screen and every supported device.

## Requirements

### Requirement: Fixed Game Boy palette
The application SHALL use one fixed light palette inspired by the original Game Boy on every screen. Its colours SHALL NOT depend on the device wallpaper, the Android version or the system dark-mode setting.

#### Scenario: Dark mode enabled
- **WHEN** the system dark theme is on and the user opens the app
- **THEN** the app shows the same light Game Boy palette as with dark theme off

#### Scenario: Wallpaper colours ignored
- **WHEN** the app runs on Android 12 or later with a strongly coloured wallpaper
- **THEN** no screen takes its colours from the wallpaper

#### Scenario: Oldest supported version
- **WHEN** the app runs on Android 10
- **THEN** it shows the same palette as on Android 17

### Requirement: Body grey background
Screen backgrounds, the top app bar and the navigation drawer SHALL use a light grey like the Game Boy body.

#### Scenario: Apps screen background
- **WHEN** the user opens the Apps screen
- **THEN** the area behind the panels and the top app bar are light grey

#### Scenario: Drawer
- **WHEN** the user opens the navigation drawer
- **THEN** the drawer sheet is light grey

### Requirement: Frame grey panels
Each panel on the Apps screen SHALL use a grey darker than the background, like the Game Boy screen frame, but light enough that its dark text and signs meet the contrast requirement. Panels SHALL have no drop shadow.

#### Scenario: Panel colour
- **WHEN** the Apps screen shows a panel
- **THEN** the panel is a mid grey that stands out from the light grey background, with no shadow

### Requirement: Red main actions
The main action buttons SHALL be filled in a red like the Game Boy A/B buttons, with light text: "Details", "Refresh", "Add", "Accept", "Download", and the Apps empty-state button that opens Settings. In the delete confirmation dialog, the confirm action's text SHALL use the same red.

#### Scenario: Details button
- **WHEN** the Apps screen shows a panel
- **THEN** its "Details" button is filled red with light text

#### Scenario: Delete dialog
- **WHEN** the delete confirmation dialog is shown
- **THEN** the confirm action is red text and the dismiss action is grey text

### Requirement: Grey secondary actions
The secondary action buttons "Cancel" and "Web" SHALL be filled in a dark grey like the Game Boy Start/Select buttons, with light text. They SHALL NOT use the accent red.

#### Scenario: Add source buttons
- **WHEN** the Add or Edit source screen is shown
- **THEN** "Cancel" is filled dark grey and "Accept" is filled red

#### Scenario: Details buttons
- **WHEN** the Details screen is shown
- **THEN** "Web" is filled dark grey and "Download" is filled red

### Requirement: Disabled buttons look disabled
A disabled button SHALL NOT show the accent red or the secondary grey fill. It SHALL be visibly different from its enabled state.

#### Scenario: Accept disabled
- **WHEN** the Name field is empty on the Add source screen
- **THEN** "Accept" is shown in a muted disabled style, not red

#### Scenario: Download disabled
- **WHEN** the latest release has no APK
- **THEN** "Download" is shown in the muted disabled style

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

### Requirement: Error colour distinct from accent
The colour used for errors (the "check failed" sign, inline field errors, the failed-download note) SHALL be clearly different from the accent red, so an error is not mistaken for a main action. Signs SHALL still differ by icon and text, not colour alone.

#### Scenario: Failed panel next to Details
- **WHEN** a panel shows the "check failed" sign
- **THEN** the sign's colour is clearly different from the red of its "Details" button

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

### Requirement: Flat, square shapes
Panels, buttons, text fields and dialogs SHALL use small corner radii (at most 8dp) instead of fully rounded shapes, for a hard-plastic look. The system font SHALL be kept.

#### Scenario: Button shape
- **WHEN** any filled button is shown
- **THEN** its corners are slightly rounded, not a pill shape

### Requirement: Launch background
The window background shown before the first screen is drawn SHALL be the body grey, and the status and navigation bar icons SHALL be dark so they stay readable on it.

#### Scenario: Cold start
- **WHEN** the user launches the app from the launcher
- **THEN** no white or dark flash appears before the Apps screen, and the status bar icons are dark on grey

### Requirement: Game Boy launcher icon
The launcher icon SHALL use the Game Boy palette in place of the previous navy colour and keep the gamepad shape. Its monochrome layer SHALL still show the gamepad when the launcher uses themed icons.

#### Scenario: Launcher
- **WHEN** the app is installed
- **THEN** its launcher icon shows the gamepad in Game Boy colours

#### Scenario: Themed icons
- **WHEN** the launcher uses themed (monochrome) icons
- **THEN** the gamepad silhouette is still recognisable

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

### Requirement: RetroAchievements screens use the Game Boy palette
The RetroAchievements Search/Favorites screen, Game Details screen, and full-screen Achievement Tracking view SHALL use the same fixed Game Boy body grey background, frame grey panels/cards with no drop shadow, accent red primary actions, dark grey secondary actions, flat corners (at most 8dp), and WCAG contrast minimums as the rest of the app.

#### Scenario: Tracking view palette
- **WHEN** the user opens full-screen achievement tracking mode with system dark mode enabled
- **THEN** the tracking view uses the fixed light Game Boy body grey background, frame grey sections and readable dark text

### Requirement: Settings hub cards use the Game Boy palette
The "Credentials" and "Sources" option cards on the first-level Settings screen SHALL use the fixed Game Boy palette: body grey screen background, frame grey card containers with no drop shadow, flat corners (at most 8dp), and WCAG contrast minimums for the card title, subtitle, and trailing chevron.

#### Scenario: Settings hub cards match Game Boy style
- **WHEN** the user opens the first-level Settings screen
- **THEN** the "Credentials" and "Sources" cards are rendered in frame grey on the body grey background with no drop shadow, flat corners, and readable dark text and chevron

# retroachievements Specification

## Purpose

Lets the user browse RetroAchievements games by platform, inspect game details and achievement sets with icons and badges, track an achievement full-screen alongside its community comments, and keep local favorite games and achievements on the device.

## Requirements

### Requirement: RetroAchievements screen requires sign-in
When opened while signed out, the RetroAchievements screen SHALL explain that sign-in with a username and Web API key in Settings is required, offer an "Open Settings" button, and make no network request. Tapping "Open Settings" from the signed-out screen or an invalid-credentials error SHALL open Settings → Credentials with Settings beneath it on the back stack.

#### Scenario: Signed out empty state
- **WHEN** the user opens RetroAchievements without saved RetroAchievements credentials
- **THEN** the screen explains that sign-in is required, shows an "Open Settings" button, and makes no network request

#### Scenario: Open Settings from empty state
- **WHEN** the user taps "Open Settings" on the signed-out RetroAchievements screen
- **THEN** the Credentials screen under Settings is shown, pressing Back opens the first-level Settings screen, and pressing Back again returns to Apps

### Requirement: Search and Favorites options
While signed in, the RetroAchievements screen SHALL show two selectable options: "Search" and "Favorites", defaulting to "Search". Switching between them SHALL preserve the current search query and selected platform during the session.

#### Scenario: Default view is Search
- **WHEN** a signed-in user opens the RetroAchievements screen
- **THEN** both "Search" and "Favorites" options are visible and "Search" is selected

#### Scenario: Switch to Favorites and back
- **WHEN** the user selects a platform and types a query in "Search", switches to "Favorites", and switches back to "Search"
- **THEN** the previously selected platform and search query remain intact

### Requirement: Platform selection and cached game catalog
In "Search", the user SHALL select a gaming platform from the list of RetroAchievements consoles before searching games. The console list and each selected platform's game list (games with achievements) SHALL be fetched from RetroAchievements and cached locally on the device so subsequent searches on that platform work without refetching. The user SHALL be able to manually refresh a platform's game list.

#### Scenario: First selection of a platform caches its games
- **WHEN** the user chooses "SNES" in the platform selector for the first time
- **THEN** the app fetches the SNES game list from RetroAchievements, caches it locally, and makes it searchable

#### Scenario: Re-selecting a cached platform avoids network wait
- **WHEN** the user switches to a platform whose game list is already cached locally
- **THEN** the cached games are available to search immediately without requiring a network call

#### Scenario: Refresh platform game list
- **WHEN** the user triggers a refresh for the currently selected platform
- **THEN** the app re-fetches that platform's game list from RetroAchievements and updates the local cache

#### Scenario: Network error loading consoles or games
- **WHEN** loading consoles or an uncached platform's game list fails because the device is offline or RetroAchievements returns an error
- **THEN** an error message is shown with a "Retry" action and the app does not crash

### Requirement: Search matching games and show platform
Once a platform is selected and its games are loaded, typing in the search field SHALL filter the platform's games by title ignoring letter case. Each result row SHALL display the game's icon, title, and platform name. Clicking a result SHALL open the Game Details screen for that game.

#### Scenario: Matching search results
- **WHEN** "SNES" is selected and the user types "zelda"
- **THEN** only SNES games whose titles contain "zelda" (case-insensitive) are listed, each showing its icon, title and "SNES"

#### Scenario: No matching games
- **WHEN** the user types a query that matches no games on the selected platform
- **THEN** an empty-results message is shown

#### Scenario: Open game from search
- **WHEN** the user taps a game in the search results
- **THEN** the Game Details screen opens for that game

### Requirement: Game details and achievement list
The Game Details screen SHALL show a back arrow in its top bar (with drawer swipe disabled), load the game's details and achievements together with the signed-in user's unlock status, and display the game's icon, title, platform, progress summary, and a list of its achievements. Each achievement row SHALL show its badge image, title, points, and whether the user has unlocked it.

#### Scenario: Game details loaded
- **WHEN** the user opens a game from Search or Favorites
- **THEN** the Game Details screen displays the game's icon, title, platform, earned/total achievement summary, and all achievements with their badges, titles, points and unlock state

#### Scenario: Game with no achievements
- **WHEN** the loaded game has zero achievements
- **THEN** the screen shows the game metadata and a message stating the game has no achievements

#### Scenario: Error loading game details
- **WHEN** fetching game details fails due to no network, rate limiting or server error
- **THEN** an error message and a "Retry" button are shown

#### Scenario: Drawer swipe disabled on Game Details
- **WHEN** the user swipes from the start edge on the Game Details screen
- **THEN** the navigation drawer does not open

### Requirement: Expand achievement to show description and actions
Tapping an achievement row on the Game Details screen SHALL reveal that achievement's description alongside a Track icon button and a Favorite icon button. Tapping the same achievement again SHALL collapse it.

#### Scenario: Expand achievement
- **WHEN** the user taps an achievement row in the Game Details list
- **THEN** the achievement's description, a Track icon button and a Favorite icon button become visible

#### Scenario: Collapse achievement
- **WHEN** the user taps an already-expanded achievement row
- **THEN** the description and action icons collapse back into the compact row

### Requirement: Full-screen achievement tracking with scrollable comments
Tapping the Track icon on an achievement SHALL open a full-screen tracking view with no navigation drawer and drawer swipe disabled. The view SHALL display the achievement's badge, title, full description, and a scrollable list of community comments fetched for that achievement, plus a back button to exit tracking mode. System Back SHALL also exit tracking mode. While tracking mode is open, the screen SHALL stay awake.

#### Scenario: Enter tracking mode
- **WHEN** the user taps the Track icon on an achievement
- **THEN** the full-screen tracking view opens showing the achievement badge, title, description, a back button, and the achievement's scrollable comments

#### Scenario: Exit tracking mode
- **WHEN** the user taps the tracking view's back button or presses system Back
- **THEN** tracking mode closes and returns to the previous screen

#### Scenario: Achievement with no comments
- **WHEN** tracking mode loads an achievement that has no community comments
- **THEN** the view shows the title and description along with an empty-comments message

#### Scenario: Comments rendered as plain text
- **WHEN** an achievement comment contains HTML-like markup or links
- **THEN** it is rendered as plain text without HTML or WebView execution

#### Scenario: Error loading comments
- **WHEN** loading comments fails due to a network or server error
- **THEN** the achievement title and description remain visible and the comments section shows an error message with a "Retry" button

### Requirement: Local favorite games
The Game Details screen SHALL provide a Favorite toggle icon to add or remove the game in the user's local on-device Favorites list. Favorite games SHALL persist across app restarts.

#### Scenario: Mark game as favorite
- **WHEN** the user taps the Favorite icon on a game that is not yet favorited
- **THEN** the icon switches to its favorited state and the game appears under Favorites

#### Scenario: Remove game from favorites
- **WHEN** the user taps the Favorite icon on an already-favorited game
- **THEN** the icon switches to its unfavorited state and the game is removed from Favorites

### Requirement: Local favorite achievements
Each achievement's Favorite icon SHALL add or remove that achievement in the user's local on-device Favorite Achievements list, storing the achievement and parent game details needed to display and revisit it. Favorite achievements SHALL persist across app restarts.

#### Scenario: Mark achievement as favorite
- **WHEN** the user taps the Favorite icon on an expanded achievement
- **THEN** the icon switches to its favorited state and the achievement appears in Favorites

#### Scenario: Unfavorite achievement
- **WHEN** the user taps the Favorite icon on an already-favorited achievement
- **THEN** the icon switches to its unfavorited state and the achievement is removed from Favorites

### Requirement: Favorites view shows favorite games and achievements
Selecting "Favorites" on the RetroAchievements screen SHALL display the user's locally saved favorite games and locally saved favorite achievements. Tapping a favorite game SHALL open its Game Details screen. Tapping a favorite achievement SHALL open its Game Details screen, and each favorite achievement entry SHALL also offer direct actions to track it or remove it from favorites.

#### Scenario: Open favorite game
- **WHEN** the user opens "Favorites" with a favorited game and taps it
- **THEN** the Game Details screen opens for that game

#### Scenario: Track favorite achievement
- **WHEN** the user taps the Track action on a favorited achievement under "Favorites"
- **THEN** the full-screen tracking view opens for that achievement

#### Scenario: Empty favorites
- **WHEN** the user opens "Favorites" with no favorited games or achievements
- **THEN** an empty-state message explains how to favorite games and achievements

### Requirement: HTTPS image loading without credentials
Game icons and achievement badges SHALL be loaded over HTTPS from `media.retroachievements.org` without attaching RetroAchievements or GitHub credentials. When an image cannot be loaded or the device is offline, a fallback placeholder SHALL be shown without failing the screen.

#### Scenario: Image unavailable offline
- **WHEN** a game icon or achievement badge fails to load
- **THEN** a placeholder is shown and all text content remains usable

### Requirement: RetroAchievements state survives configuration changes
Selected tab ("Search" or "Favorites"), chosen platform, search query, Game Details state, expanded achievement selection, and the full-screen tracking view SHALL survive configuration changes such as screen rotation.

#### Scenario: Rotate during tracking mode
- **WHEN** the user is in full-screen achievement tracking mode and rotates the device
- **THEN** the tracking view stays open showing the same achievement and comments

### Requirement: Existing app data survives the RetroAchievements database upgrade
Updating the app from a version without RetroAchievements tables SHALL preserve every saved source, its order, tags, pre-release setting, release panel, and release assets unchanged.

#### Scenario: Upgrade with existing sources and panels
- **WHEN** a device with saved sources, panels and release assets updates to the version with RetroAchievements
- **THEN** all existing sources, panels and assets remain intact and RetroAchievements starts with empty favorites and cache

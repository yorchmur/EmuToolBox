# Proposal

## Why

EmuToolBox looks like a stock Material app, and on Android 12+ its colours come from the wallpaper. For an app built around emulators, the user wants a retro-console look based on the original Nintendo Game Boy: a light grey body, a mid-grey screen frame, red A/B buttons and the green screen.

## What Changes

- One fixed Game Boy palette, used on every Android version from 10 to 17. Wallpaper (dynamic) colours and the system dark mode no longer change how the app looks.
- Screen backgrounds, the top app bar and the navigation drawer use the light grey of the Game Boy body.
- Panels on the Apps screen use a darker grey, like the frame around the Game Boy screen, but light enough for dark text.
- Main actions become filled buttons in Game Boy red, like the A/B buttons: "Details", "Refresh", "Add", "Accept" and "Download". Secondary actions ("Cancel", "Web") become filled dark grey, like Start/Select. In the delete dialog, the confirm button uses red text and dismiss uses grey.
- The "Name" and "Source" text fields on the Add/Edit source screen get a Game Boy screen-green fill with dark green text. The fill stays in every state: focused, unfocused, error and disabled.
- A flatter, squarer look: panels lose their drop shadow and get small corner radii. Buttons and text fields get squarer corners. The system font stays.
- Every text and icon colour pair meets WCAG AA contrast. The error colour stays clearly different from the accent red.
- The window background before the first frame matches the body grey, so there is no white flash on launch. System bar icons stay dark and readable.
- The launcher icon uses the Game Boy palette in place of navy `#1E3A5F`. The gamepad shape stays and the monochrome (themed icon) layer still works.

No behaviour changes. Every existing requirement in `app-shell`, `release-details`, `source-management` and `update-checking` still holds, including signs that differ by icon and text, not colour alone.

## Capabilities

### New Capabilities

- `visual-theme`: how the app looks. Covers the fixed palette and its independence from wallpaper and dark mode, the colour role of each surface and control, the text-field fill, the shape language, contrast and disabled-state rules, the launch window background and the launcher icon.

### Modified Capabilities

_None._

## Impact

- **Theme**: `ui/theme/Theme.kt` drops dynamic colour and dark-mode switching. It defines the Game Boy colour scheme and shapes, and may add small `ui/theme` files for the palette and shared button/text-field styles.
- **Screens**: `updates/AppsScreen.kt` (panel card style, Details and Refresh buttons), `details/DetailsScreen.kt` (Web and Download buttons), `sources/AddSourceScreen.kt` (text field colours, Cancel and Accept buttons), `sources/SettingsScreen.kt` (Add button, dialog buttons), `shell/AppShell.kt` (drawer colours, if the scheme does not already cover them).
- **Resources**: `res/values/themes.xml` (window background, light system bars), `res/values/colors.xml`, `res/drawable/ic_launcher_foreground.xml`.
- **Tests**: the existing instrumented tests use `EmuToolBoxTheme` and must still pass. No new dependencies, no data or network changes.

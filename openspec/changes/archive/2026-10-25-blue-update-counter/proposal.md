# Proposal

## Why

The update counter on the Apps screen is filled with the same red as the main action buttons. The user wants it in the dark blue of the lettering on the original Game Boy (the "A", "B", "START" and "SELECT" labels), so the counter no longer looks like one of the red buttons next to it.

## What Changes

- When one or more updates are available, the update counter in the Apps screen top bar is filled dark blue with light text, instead of red.
- At 0 updates the counter stays as it is now: frame grey with muted dark text.
- The palette gets one new colour, the Game Boy lettering blue. It is clearly different from the accent red and from the error brown.
- Nothing else changes colour. The panel's "update available" sign stays red, and so do the main action buttons and the delete-dialog confirm action.
- The counter's number, its spoken description ("N updates available") and its position do not change.

This reverses one choice from the `gameboy-theme` change, where the counter was made red to look like the power LED.

## Capabilities

### New Capabilities

_None._

### Modified Capabilities

- `visual-theme`: adds a requirement for the update counter's colour (dark blue above 0, frame grey at 0), and adds the counter to the contrast scenarios.

## Impact

- **Theme**: `ui/theme/Palette.kt` gets the new blue constant.
- **Screen**: `updates/AppsScreen.kt`, the `UpdateCounter` composable only.
- **Tests**: `PaletteContrastTest` gets the new colour pairs. Existing instrumented tests in `AppsScreenTest` and `EditSourceTest` check the counter by tag and description, which do not change.
- No new dependencies, no data, network or behaviour changes.

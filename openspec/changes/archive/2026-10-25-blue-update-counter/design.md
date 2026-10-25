# Design

## Context

See proposal.md for why. Today `UpdateCounter` in `updates/AppsScreen.kt` is a Material3 `Badge` that reads `colorScheme.primary` / `onPrimary` (`GameBoy.ButtonRed` / `White`) above 0 and `surfaceVariant` / `onSurfaceVariant` (`Frame` / `InkMuted`) at 0. The `GameBoy` object in `ui/theme/Palette.kt` has no blue. `Theme.kt` assigns every colour-scheme slot on purpose, so no Material default leaks in, and its KDoc says screens use scheme roles, not palette constants.

## Goals / Non-Goals

**Goals:**
- One new palette colour, used only by the counter above 0.
- Contrast for the new pairs is checked by `PaletteContrastTest`, like every other pair.

**Non-Goals:**
- Changing the panel's update-available sign, buttons, or any other use of `primary`.
- Changing the counter's shape, size, text, description or test tag.
- Restyling the launcher icon (the spec's "previous navy" there is unrelated).

## Decisions

### The blue: `0xFF2B2F7A`

A dark indigo in the family of the DMG's button lettering and "Nintendo GAME BOY" text. Measured with the WCAG 2.1 formula used by `PaletteContrastTest`:

| Pair | Ratio | Needed |
| --- | --- | --- |
| White on blue (counter number) | 11.73:1 | 4.5:1 |
| Blue on body grey (counter edge against the top bar) | 6.87:1 | 3:1 |

Hue is what separates it from `ButtonRed` (`0xFF8A1745`, crimson) and `Error` (`0xFF6B2700`, brown); all three are dark, so lightness alone would not. Alternatives: `0xFF2E3192` is brighter and more saturated but reads closer to a stock Material blue; `0xFF23296E` is darker and starts to look black on the small badge. `0xFF2B2F7A` sits between them.

### Name it for what it is: `GameBoy.ButtonLetterBlue`

The palette names colours after the console part they come from (`ButtonRed`, `StartSelectGrey`, `ScreenGreen`), with a KDoc saying what the app uses them for. The new constant follows that: "Dark blue of the button lettering: the update counter."

### Read the constant directly in `UpdateCounter`, not through a scheme role

Every scheme slot is already assigned and read by Material components. Putting the blue in `tertiary`, `secondary` or similar would recolour up-to-date signs, secondary buttons or text-field parts. A custom `CompositionLocal` or extended scheme is more machinery than one badge needs. So `UpdateCounter` uses `GameBoy.ButtonLetterBlue` / `GameBoy.White` above 0 and keeps the scheme roles at 0. This is the one place a screen reads a palette constant; the `GameBoy` KDoc ("Screens use colour scheme roles, not these constants") gets a short exception note so the rule and the code agree.

Alternative considered: add the blue as `inversePrimary` (currently `ScreenGreen`, used only by snackbars' action text in Material3). Rejected: it would silently change snackbar action colour, and the name says nothing about a counter.

### Verification

`PaletteContrastTest` gets the two pairs above. For the visual check, an instrumented test can capture the counter node (`captureToImage()`) and assert the centre-left pixel of the fill is the blue at count 2 and the frame grey at count 0. The fill pixel must be sampled away from the digit; sampling near the badge's left edge, inside its horizontal padding, does that.

## Risks / Trade-offs

- [The counter no longer matches the red update-available sign it counts] → Accepted by the user; the signs still carry their own icon and text, and the counter has its own spoken description.
- [Pixel sampling in an instrumented test can be flaky across densities] → Sample one pixel inside the padding, compare with a small per-channel tolerance; if it still proves flaky on a device, drop the pixel test and keep the manual check in tasks.
- [A screen now reads a palette constant directly] → Limited to `UpdateCounter` and documented in the `GameBoy` KDoc.

# Design

## Context

- All colour comes from `EmuToolBoxTheme` in `ui/theme/Theme.kt`. It calls `dynamicLight/DarkColorScheme` on Android 12+ and follows `isSystemInDarkTheme()`. Screens read `MaterialTheme.colorScheme` roles and never use colour literals. Changing the scheme therefore re-colours most of the app, but not the button *styles*.
- Buttons mix four Material styles. "Details", "Cancel" and "Web" are `OutlinedButton`; "Add", "Accept", "Download" and the empty-state button are `Button`; "Refresh" is `FilledTonalButton`; the delete dialog uses `TextButton`. A scheme alone cannot make "Details" filled red and "Cancel" filled grey, so the call sites have to change.
- Signs use roles: update-available uses `primary`, up-to-date uses `tertiary`, not-checked uses `onSurfaceVariant`, failure uses `error`. The update counter uses `error` when it is above 0.
- `res/values/themes.xml` extends the platform `Theme.Material.Light.NoActionBar` and sets no window background. `MainActivity` calls `enableEdgeToEdge()`.
- The launcher icon is an adaptive icon. Its background is `@color/ic_launcher_background` (`#1E3A5F`), its foreground is a white gamepad with navy details, and the same foreground is the monochrome layer.

## Goals / Non-Goals

**Goals:**
- Keep every Game Boy colour decision in `ui/theme`, so screens name a role or a shared style, not a hex value.
- Turn the A/B vs Start/Select split into two reusable button styles, so a new screen gets it right by picking a style.

**Non-Goals:**
- A dark palette, a user theme picker, or a custom/pixel font.
- Pixel-art graphics, scanline effects, sounds or animation.
- Re-laying out any screen. Only colours, elevation and corner shapes change.

## Decisions

### 1. Palette and role mapping

Hex values were checked with the WCAG 2.1 relative-luminance formula.

| Game Boy part | Hex | Material roles |
|---|---|---|
| Body (light grey) | `#C8C6C1` | `background`, `surface`, `surfaceContainer*` used by the top bar, drawer and dialog |
| Screen frame (mid grey) | `#A8A6AE` | `surfaceVariant`, card container |
| Ink | `#1C1C22` | `onBackground`, `onSurface` |
| Ink (muted) | `#2E2E36` | `onSurfaceVariant` |
| A/B button red | `#8A1745` | `primary`; `onPrimary` = `#FFFFFF` |
| Start/Select grey | `#5A5A66` | `secondary`; `onSecondary` = `#FFFFFF` |
| Screen green | `#9BBC0F` | text-field container only |
| Screen darkest green | `#0F380F` | text-field input and label text |
| Screen dark green | `#1E4A1E` | `tertiary` (up-to-date sign), text-field placeholder |
| Error (rust brown) | `#6B2700` | `error`; `onError` = `#FFFFFF` |

Measured contrast:

| Pair | Ratio | Needed |
|---|---|---|
| ink on body | 9.93 | 4.5 |
| ink on frame | 7.05 | 4.5 |
| muted ink on frame | 5.60 | 4.5 |
| white on red | 9.17 | 4.5 |
| white on Start/Select grey | 6.80 | 4.5 |
| red icon on frame | 3.81 | 3 |
| dark green icon on frame | 4.25 | 3 |
| error on frame / body / green | 4.56 / 6.42 / 5.01 | 4.5 |
| darkest green on screen green | 6.02 | 4.5 |
| dark green placeholder on screen green | 4.67 | 4.5 |
| red on body (red dialog text) | 5.37 | 4.5 |
| grey button boundary on body | 3.98 | 3 |

- Why rust brown for `error`: a red error next to a red "Details" button would look like an action. Brown keeps the "something is wrong" warmth, is clearly a different hue from the crimson, and passes on all three backgrounds. Signs also differ by icon and text, so the `update-checking` rule still holds.
- The counter badge uses `error` today. With this palette it becomes brown when above 0. That is acceptable, but the badge reads better as a "red light". The badge switches to `primary`/`onPrimary` (red, 9.17:1), so a non-zero count looks like the Game Boy power LED.
- Alternative considered: the classic DMG frame `#5F5F73`. With it, panel text has to be light and coloured sign icons fail 3:1. The prompt asks for "not too dark", so a lighter frame grey keeps dark text and every sign colour.

### 2. Always-light scheme, no dynamic colour

`EmuToolBoxTheme` drops the `darkTheme` and `dynamicColor` parameters and always passes one `lightColorScheme(...)` built from the table above. No current caller passes either parameter (`MainActivity` and three instrumented tests call `EmuToolBoxTheme { }`), so removing them is safe. Keeping the parameters but ignoring them would leave a misleading API.

### 3. Shared button styles in `ui/theme`

A small `ui/theme/Buttons.kt` adds `PrimaryActionButton` (filled, `primary` container) and `SecondaryActionButton` (filled, `secondary` container). Both are thin wrappers over `Button` with `ButtonDefaults.buttonColors(...)`. Disabled colours stay at the Material defaults (onSurface at 12% for the container, 38% for content), which never show red or grey-fill. Call sites:
- `PrimaryActionButton`: Details, Refresh (replacing `FilledTonalButton` and keeping its progress indicator), Add, Accept, Download, and the empty-state "open Settings" button.
- `SecondaryActionButton`: Cancel, Web.
- Delete dialog: confirm is a `TextButton` with `contentColor = primary`; dismiss is a `TextButton` with `contentColor = onSurfaceVariant`.

Alternative considered: changing the button colours only through the scheme. It cannot turn an `OutlinedButton` into a filled one, and it would colour every outlined button the same. Wrappers keep the intent ("main" vs "secondary") visible at the call site.

### 4. Text fields

`ui/theme/TextFields.kt` exposes `gameBoyTextFieldColors()`, which returns `OutlinedTextFieldDefaults.colors(...)`. It sets the container to screen green for focused, unfocused, error and disabled states. Text, label and cursor use darkest green; the placeholder uses dark green. The focused outline is darkest green and the error outline and label use `error`. `supportingText` sits below the field on the body grey, so the error message is 6.42:1. The two `OutlinedTextField`s in `AddSourceScreen` pass these colours. `OutlinedTextField` is kept over `TextField` so the error outline stays visible on green.

### 5. Shapes and flat panels

`MaterialTheme(shapes = Shapes(extraSmall = 2dp, small = 4dp, medium = 6dp, large = 8dp, extraLarge = 8dp))`. Buttons default to a full pill shape (`ButtonDefaults.shape`), so the wrappers in Decision 3 pass `MaterialTheme.shapes.small`. Panels switch from `ElevatedCard` to `Card` with `CardDefaults.cardColors(containerColor = surfaceVariant)`, 0dp elevation and the `medium` shape. The drawer sheet (`ModalDrawerSheet`) already uses `surfaceContainerLow` and its own shape. The drawer's container and shape are set to the body grey and `large`, and the selected item's indicator uses the frame grey.

### 6. Launch window and system bars

`themes.xml` sets `android:windowBackground` to `@color/gb_body` (`#C8C6C1`), which moves to `colors.xml`. It also sets `android:windowLightStatusBar` and `android:windowLightNavigationBar` to true. Both exist from API 27, below `minSdk` 29, so no version qualifier is needed. `enableEdgeToEdge()` is called with `SystemBarStyle.light(...)` scrims, so Compose keeps dark bar icons whatever the system dark mode is. Without this, `enableEdgeToEdge`'s default `auto` style would switch to light icons in dark mode and they would disappear on the grey.

### 7. Launcher icon

- `ic_launcher_background` becomes the body grey `#C8C6C1`.
- The gamepad body changes from white to the frame grey `#A8A6AE`.
- The D-pad becomes ink `#1C1C22`.
- The two face-button circles become the red `#8A1745`.
- The paths stay as they are. The monochrome layer keeps the same drawable, because the launcher tints monochrome by alpha, not colour, so the silhouette is unchanged.

## Risks / Trade-offs

- [Users who rely on system dark mode get a light app] → Chosen by the user; recorded as a non-goal. The palette is mid-tone, not stark white, so it is less glaring than stock light.
- [Material components not touched here (snackbar, progress indicator, dialog) pick odd defaults from the new scheme] → Every `colorScheme` slot that `lightColorScheme` would otherwise default is set explicitly, including `inverseSurface`/`inverseOnSurface` for the snackbar and `surfaceContainer*` for the drawer and dialog. Then each screen is checked by eye on an emulator (Task 5).
- [Exact hexes drift during implementation and break contrast] → The contrast table is the acceptance list. A JVM unit test computes the ratios for the pairs in the table from the palette constants and fails below the threshold.
- [Instrumented tests depend on the button node type] → Tests find buttons by text and test tag, not by component type. Switching from `OutlinedButton` to `Button` keeps both, so the existing tests are expected to pass unchanged.

## Migration Plan

No data or settings migration. To roll back, revert the theme files, the call sites and the icon resources.

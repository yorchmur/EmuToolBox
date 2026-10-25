# Tasks

## 1. Palette

- [x] 1.1 Add `GameBoy.ButtonLetterBlue = Color(0xFF2B2F7A)` to `ui/theme/Palette.kt` with a KDoc ("Dark blue of the button lettering: the update counter."), and add a note to the `GameBoy` object KDoc that the update counter is the one place a screen reads a constant directly; verify the module compiles (`./gradlew :app:compileDebugKotlin`)
- [x] 1.2 Add "white on lettering blue" (4.5) and "lettering blue on body" (3.0) to `PaletteContrastTest`; verify `./gradlew :app:testDebugUnitTest --tests "*PaletteContrastTest"` passes

## 2. Update counter

- [x] 2.1 In `UpdateCounter` (`updates/AppsScreen.kt`), use `GameBoy.ButtonLetterBlue` / `GameBoy.White` when the count is above 0 and keep `surfaceVariant` / `onSurfaceVariant` at 0; leave the shape, text, test tag and content description unchanged; verify the existing `AppsScreenTest` and `EditSourceTest` counter tests still pass (`./gradlew :app:connectedDebugAndroidTest`)
- [x] 2.2 Add an instrumented test in `AppsScreenTest` that captures the `update_counter` node with `captureToImage()` and checks a fill pixel inside the left padding is the lettering blue at count 2 and the frame grey at count 0 (small per-channel tolerance); verify it passes on a device or emulator, or, if it proves flaky, remove it and record the manual check in 3.1 instead

## 3. Integration check

- [x] 3.1 On a device or emulator, open the Apps screen with at least one update available and confirm the counter is dark blue with a white number, clearly different from the red "Refresh" button and from the red update-available sign on the panel; then reach 0 updates and confirm the counter is frame grey
- [x] 3.2 Bump `versionCode` by 1 in `app/build.gradle.kts` in the same commit as the change, per `CLAUDE.md`; verify the diff shows only that line changed in the build file

## Workflow follow-up

- Archive the change after review; archiving merges the `visual-theme` delta into the main spec.

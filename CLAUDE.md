# EmuToolBox

## Rules

- **Bump the build version on every commit.** Before creating any git commit, increment `versionCode` by 1 in `app/build.gradle.kts` (`defaultConfig`) and include that change in the same commit.
- **Bump the patch version on every commit.** Before creating any git commit, increment the third number of `versionName` in `app/build.gradle.kts` (`defaultConfig`) by 1 (e.g. `0.0.1` → `0.0.2`) and include that change in the same commit. Leave the first two numbers alone unless asked.

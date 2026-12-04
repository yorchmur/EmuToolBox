---
name: "Release"
description: "Build the signed release APK and publish it as a GitHub release"
allowed-tools: Bash(git:*), PowerShell, Read, Edit, Write, AskUserQuestion
category: "Workflow"
tags: ["release", "github", "apk"]
---

Build the signed release APK and publish it on GitHub as release `v<versionName>`, using
`scripts/release.ps1`. The script does the checks, the build, the signature check and the
upload; this command gets the repository ready and writes the release notes.

**Input**: optional flags after `/release`: `draft`, `prerelease`, `dry-run`. Anything else is
treated as extra points for the release notes.

**Steps**

1. **Check the starting state**
   - `git status --short --untracked-files=no`. If tracked files have uncommitted changes, show
     them and ask whether to commit them as part of this release or stop. Never commit unrelated
     work without the user's yes.
   - Read `versionName` and `versionCode` from `app/build.gradle.kts`.
   - Find the last release tag: `git describe --tags --abbrev=0` (none means this is the first).
   - If the last tag already equals `v<versionName>`, the version has not moved since that release.
     Bump `versionCode` by 1 and the patch number of `versionName` by 1, as CLAUDE.md requires for
     every commit, and commit that bump as "Release <new versionName>".
   - If any commit was made, push `main` to `origin` (the user asked for a release, which
     includes publishing the commits it is built from).

2. **Write the release notes**
   - List the commits since the last tag: `git log --oneline <last-tag>..HEAD` (all commits if
     there is no tag).
   - Write short, user-facing notes in Markdown: a "What's new in <version>" list of the visible
     changes, grouped and in plain words, without version-bump or archive-only commits. Add an
     "Install" line: download `EmuToolBox-<version>.apk` and open it on an Android 10+ device.
     Include any extra points the user passed.
   - Save them to a notes file in your scratchpad directory, not in the repository. The script
     appends the APK's SHA-256 itself.

3. **Run the script**
   - From the repository root, in PowerShell:
     `./scripts/release.ps1 -NotesFile <notes file>`, adding `-Draft`, `-Prerelease` or `-DryRun`
     for the matching flags. It runs for a few minutes because of the Gradle build; give it a
     10-minute timeout.
   - If it fails, show the `release:` line it printed and fix the cause when it is in reach
     (for example, push when it says HEAD is not on origin/main). Ask before anything that
     changes signing, deletes a tag or replaces an existing release. If it says the GitHub CLI
     is not signed in, ask the user to run `gh auth login` in their terminal.

4. **Report**
   - Give the release URL, the APK name and size, and the SHA-256 the script printed.
   - Remind the user once that the release keystore (the `release.storeFile` path in
     `local.properties`) and `local.properties` itself must stay backed up: every update must be signed with the same key.

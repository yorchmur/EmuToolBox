---
name: builder
description: >-
  Build one or more OpenSpec changes end to end: apply, verify, sync, archive,
  and commit — one branch per change — then write a detailed report. Use when
  the user invokes "builder" or "/builder", or asks to run the OpenSpec build
  factory on one or more changes.
---

# Builder

A development factory driven by OpenSpec. For each change it is given, it runs the OpenSpec
skills in order — **apply → verify → sync → archive** — on a branch of its own, fixes every
critical issue and warning that verification finds before syncing, commits once the archive is
done, then moves to the next change. When every change is done it writes a detailed report of
the changes and the test results.

**Input**: One or more OpenSpec change names, separated by spaces or commas (e.g. `builder add-foo fix-bar`). They are processed in the order given. If no change name is given, ask the user. Optional flag: `--connected` also runs the instrumented tests on an attached emulator (see step 4). If anything else is provided that is not a change name, ask what it means.

## Steps

1. **Resolve the changes**
   - Run `openspec list --json`. If `root` is null, stop and show the message — this skill never initialises OpenSpec.
   - Match each requested name against the active changes (exact name first, then a unique fragment). If an argument matches nothing, matches several, or names an already archived change, show the active changes and ask the user to pick. If no argument was provided, call `ask_question` (`is_multi_select: true`) listing the active changes.
   - Run `openspec validate "<name>"` for each one. A change that fails validation is not built: show the errors and ask whether to drop it from the run or stop.
   - Run `openspec status --change "<name>" --json` for each one. A change whose planning artifacts (`proposal`, `specs`, `design`, `tasks`) are not all done is not ready to build: say which are missing and ask whether to drop it or stop. This skill does not write planning artifacts.
   - Restate the final ordered list before starting.

2. **Check the starting state**
   - Run `git status --short --untracked-files=no`. If tracked files have uncommitted changes, show them and stop: the builder commits everything on each change's branch, so it must start clean. Never stash, reset, or commit the user's unrelated work.
   - Note the starting branch and commit (`git rev-parse --abbrev-ref HEAD`, `git rev-parse HEAD`) for the report.
   - Note `versionName` and `versionCode` from `app/build.gradle.kts`.
   - Record the start time.

3. **For each change, in order — create its branch**
   - Branch name = the change name. Run `git switch -c "<change-name>"` from the current `HEAD`: the first change branches from the starting commit, and every later change branches from the previous change's commit, so later changes build on earlier ones.
   - If a branch of that name already exists, ask whether to use a suffixed name (`<change-name>-2`) or stop. Never delete or reset an existing branch.

4. **Apply**
   - Read and follow the `openspec-apply-change` skill for `<change-name>` until every task in `tasks.md` is checked off. Starting this workflow is the go-ahead: do not stop to ask between tasks; ask only where the apply skill itself is blocked on a real decision.
   - Then build and test. Gradle needs the JDK from Android Studio (PowerShell):
     ```powershell
     $env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
     .\gradlew.bat assembleDebug testDebugUnitTest lintDebug --console=plain
     ```
     (Allow up to 10 minutes; let it run as a background task with `NotificationTimeoutSeconds` if it takes longer.)
   - With `--connected` only: also run `.\gradlew.bat connectedDebugAndroidTest` against the `Medium_Phone_API_37.0` emulator (Android 17, Google Play, x86_64), never a physical phone — the instrumented run reinstalls and then uninstalls the app, which wipes its data.
     - Find its serial with `adb -s <serial> emu avd name` for each attached `emulator-*` and set `$env:ANDROID_SERIAL` to it.
     - If it is not running, start it in the background with `& "$env:LOCALAPPDATA\Android\Sdk\emulator\emulator.exe" -avd Medium_Phone_API_37.0` and wait for `adb -s <serial> shell getprop sys.boot_completed` to return `1`.
     - Use another emulator only if the change asks for one, and name it in the report. If it cannot be started, skip the run and say so in the report.
   - Build or test failures are part of the work: fix them and re-run until green. If a failure is outside this change (it fails on the starting commit too), record it and carry on.
   - Collect the test results from `app/build/test-results/testDebugUnitTest/*.xml` (tests, failures, errors, skipped per suite) and the lint result (`app/build/reports/lint-results-debug.*`: error and warning counts) for the report.

5. **Verify — and fix until clean**
   - Read and follow the `openspec-verify-change` skill for `<change-name>`.
   - Every **CRITICAL** and every **WARNING** must be fixed before syncing. Fix each in the code (or, when the issue is that the code is right and a task description is stale, in the change's own artifacts — say which). **SUGGESTION** items are optional: fix the cheap ones, record the rest for the report.
   - After fixing, re-run the build and tests from step 4, then run verify again. Repeat until it reports zero critical issues and zero warnings, with no skipped checks.
   - If the third verify round still reports critical issues or warnings, stop the run: leave the branch as it is (uncommitted), and ask the user how to proceed. Do not sync or archive a change that has not verified clean.
   - Keep, for the report, every issue each round found and how it was fixed.

6. **Sync**
   - Read and follow the `openspec-sync-specs` skill for `<change-name>` to merge its delta specs into `openspec/specs/`. If it reports a blocking condition, stop the run and show it.
   - Note which main specs were created or modified.

7. **Archive**
   - Read and follow the `openspec-archive-change` skill for `<change-name>`. The specs were synced in step 6, so when handling sync state, choose "Archive now" — do not sync again. If it warns about incomplete artifacts or tasks, that contradicts the clean verify: stop and show it rather than archiving anyway.
   - Note the archive folder (`openspec/changes/archive/<date>-<change-name>/`).

8. **Commit**
   - As `CLAUDE.md` / `GEMINI.md` requires for every commit: in `app/build.gradle.kts` (`defaultConfig`), increment `versionCode` by 1 and the third number of `versionName` by 1.
   - Run `git add -A`, then check `git status --short` — nothing should be staged that is not part of this change (no secrets, `local.properties`, keystores, or stray temp files such as `.serena/*.tmp`). Unstage anything that does not belong and mention it.
   - One commit per change. Message: a short imperative summary of what the change delivers (from its proposal), a blank line, a few lines on what was done, then `OpenSpec change: <change-name> (archived)`.
   - Do not push and do not merge. Record the commit SHA and the new version.

9. **Next change**
   - Only once the commit exists, start the next change at step 3 (its branch is cut from this commit). If any step stopped a change, do not start the later ones — they may depend on it; list them as not started.

10. **Report**
    - Write `build/reports/builder/builder-<YYYY-MM-DD-HHmm>.md` (`build/` is git-ignored) with:
      - **Run summary** — start and end time, starting branch and commit, the ordered changes and the outcome of each (committed / stopped at `<step>` / not started).
      - **Per change**
        - Branch, commit SHA, version before → after.
        - What it delivers (two or three lines from the proposal) and the tasks completed (`N/M`).
        - Files changed: `git diff --stat <parent>..<commit>`, grouped into code, tests, resources, specs.
        - Verify: each round with its CRITICAL / WARNING / SUGGESTION counts, every critical and warning with the fix applied, and the suggestions left open.
        - Sync: main specs created or modified.
        - Archive: the archive folder.
        - Tests: a table per test suite (tests, passed, failed, errors, skipped), totals, the duration, lint errors and warnings, the instrumented run (results, or skipped and why), and any failure carried on as pre-existing, with its evidence.
      - **Branches** — the chain of branches created, and confirmation that nothing was pushed or merged.
      - **Follow-ups** — open suggestions, pre-existing failures, anything stopped.
    - Show the report path as a clickable link and give a short summary in chat: one line per change and the overall test totals.

## Guardrails

- Never push, merge, rebase, force anything, or delete a branch. The branches are left for the user to review and merge.
- Never sync or archive a change that has open critical issues or warnings.
- Never skip a failing test, weaken an assertion, or delete a test to get green. If a test is wrong, fix it and say why in the report.
- Report results as they were: a skipped check or a failing test is reported as such, never as passed.
- One change at a time: do not start the next change's branch until the previous change is committed.

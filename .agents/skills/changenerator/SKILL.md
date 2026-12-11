---
name: changenerator
description: >-
  Turn a prompt file in openspec/Prompts/ into a reviewed OpenSpec change after
  analyzing it against the codebase and clarifying open questions with the user.
  Use when the user invokes "changenerator" or "/changenerator", or asks to
  convert a file in openspec/Prompts/ into an OpenSpec change.
---

# Changenerator

Turn a raw idea sitting in `openspec/Prompts/` into a proper OpenSpec change, after
reviewing it against this project and pinning down the details with the user.

**Input**: A prompt file identifier — a filename, a number prefix (`2`), or a fragment of the name (e.g. `changenerator 2`). If no argument is given, ask the user.

## Steps

1. **Pick the prompt file**
   - List the files in `openspec/Prompts/` (e.g. `Get-ChildItem openspec/Prompts`) and match the argument against the filenames.
   - If there is no argument, no match, or an ambiguous match, list the files and ask the user which one to use.
   - Read the prompt file. If the file is empty, say so and stop — there is nothing to propose.

2. **Understand what it touches**
   - Read `openspec/config.yaml` for project context and conventions.
   - List `openspec/specs/` and read the specs the idea plausibly touches.
   - List `openspec/changes/` — if a pending change already covers this, say so and ask whether to extend that change using the `openspec-update-change` skill instead of creating a new one.
   - Read the relevant code in `app/src/main/` (Kotlin/Java sources, resources, `AndroidManifest.xml`, and `app/build.gradle.kts`) far enough to know what actually has to change. Trace the real flow; do not guess from filenames.

3. **Review the idea — four lenses**

   The prompt file is a brief statement of intent, not a design. Find what it does not say. For each
   lens, report only concerns that are real for *this* codebase, with the file or spec that makes
   them real. No generic checklists.
   - **Architecture** — where the change belongs across UI, ViewModel, repository, storage, or service layers; persistence/config migration impact; whether it duplicates something already here.
   - **Functionality** — edge cases, existing behaviour it would break, specs it contradicts, Android lifecycle/API-level constraints, or assumptions about external formats/files/emulators that are not guaranteed.
   - **Usability** — user-facing effects in the Android app (navigation, feedback, error states, empty/missing values, long-running operations).
   - **Security** — trust boundaries, storage/URI permissions, input validation, network/cleartext rules, data exposure, or destructive file operations.

   Be honest about the empty case: a lens with nothing real to flag gets one line saying so.

4. **Decide: one change or several**

   Judge the prompt by what it asks for, not its length. Split into separate changes when the
   requirements are independently shippable and touch different capabilities or specs — a reviewer
   should be able to reject one without blocking the others. Keep it as one change when the parts
   only make sense together, share a migration, or would leave the system inconsistent if shipped
   apart.

   State the call with its reason. If splitting, name each proposed change (`kebab-case`), say
   which requirements and specs it owns, and note any ordering between them. Confirm the split
   with the user in step 5 — it is theirs to overrule.

5. **Ask the user the open questions**

   Use `ask_question` for the decisions that change the shape of the work — scope boundaries,
   behaviour choices the prompt leaves open, and concerns from step 3 that need a call. Put the
   recommended option first prefixed with `(Recommended)`. Ask only what materially changes the
   change; decide routine details yourself and state the assumption.

   Stop here until answered.

6. **Propose the change(s)**

   For each change decided in step 4, read and follow the `openspec-propose` skill with a
   description that carries the relevant prompt text, the user's answers, the assumptions you
   made, and the concerns worth encoding as requirements. One invocation per change, in
   dependency order. Do not re-implement the propose workflow — it owns artifact creation.

7. **File the prompt with the change**

   Once the change(s) exist, move the prompt file out of `openspec/Prompts/` into a `prompts/`
   folder inside the change folder: `openspec/changes/<change-name>/prompts/<file>.md`
   (create the directory first with `New-Item -ItemType Directory -Force`, then `Move-Item`).
   If step 4 split the prompt into several changes, place it in the first change of the
   dependency order and name that change in the output so the others point back to it.
   If no change was created, leave the prompt file where it is.

## Output

- Which prompt file was used
- The four-lens review (short — a few bullets per lens, or "nothing to flag")
- The one-change-or-several call and why
- The decisions the user made and the assumptions you took
- Whatever `openspec-propose` reports for each change: name, artifacts, next step

## Guardrails

- Never edit application code. This skill produces planning artifacts only.
- Do not edit or delete the prompt file — the only change to it is the step 7 move.
- Read specs and code before reviewing — a review from filenames alone is worthless.

---
name: "Changenerator"
description: "Turn a prompt file in openspec/Prompts/ into a reviewed OpenSpec change"
allowed-tools: Bash(openspec:*), Bash(mv:*), Bash(mkdir:*), Read, Glob, Grep, AskUserQuestion, Skill
category: "Workflow"
tags: ["workflow", "openspec", "review"]
---

Turn a raw idea sitting in `openspec/Prompts/` into a proper OpenSpec change, after
reviewing it against this project and pinning down the details with the user.

**Input**: The argument after `/changenerator` names the prompt file — a filename, a
number prefix (`2`), or a fragment of the name. No argument means ask.

**Steps**

1. **Pick the prompt file**
   - `ls openspec/Prompts/` and match the argument against the filenames.
   - No argument, no match, or an ambiguous match → list the files and ask the user which one.
   - Read it. If the file is empty, say so and stop — there is nothing to propose.

2. **Understand what it touches**
   - Read `openspec/config.yaml` for project context and conventions.
   - `ls openspec/specs/` and read the specs the idea plausibly touches.
   - `ls openspec/changes/` — if a pending change already covers this, say so and ask whether
     to extend that change (`/openspec-update-change`) instead of creating a new one.
   - Read the code the idea lands in (`poc/src/**`, `poc/public/index.html`) far enough to know
     what actually has to change. Trace the real flow; do not guess from filenames.

3. **Review the idea — four lenses**

   The prompt file is one line of intent, not a design. Find what it does not say. For each
   lens, report only concerns that are real for *this* codebase, with the file or spec that
   makes them real. No generic checklists.
   - **Architecture** — where the change belongs; the device-facing Data API vs. the operations
     platform; DB schema/migration impact; whether it duplicates something already here.
   - **Functionality** — edge cases, existing behaviour it would break, specs it contradicts,
     what the reverse-engineered payload schema does or does not guarantee.
   - **Usability** — operator-facing effects in the web platform; what breaks if a value is
     missing or wrong.
   - **Security** — trust boundaries, input validation, authorization, data exposure, retention.

   Be honest about the empty case: a lens with nothing real to flag gets one line saying so.

4. **Decide: one change or several**

   Judge the prompt by what it asks for, not its length. Split into separate changes when the
   requirements are independently shippable and touch different capabilities or specs — a
   reviewer should be able to reject one without blocking the others. Keep it as one change
   when the parts only make sense together, share a migration, or would leave the system
   inconsistent if shipped apart.

   State the call with its reason. If splitting, name each proposed change (kebab-case), say
   which requirements and specs it owns, and note any ordering between them. Confirm the split
   with the user in step 5 — it is theirs to overrule.

5. **Ask the user the open questions**

   Use `AskUserQuestion` for the decisions that change the shape of the work — scope
   boundaries, behaviour choices the prompt leaves open, concerns from step 3 that need a call.
   Give a recommended option first. Ask only what materially changes the change; decide the
   routine details yourself and state the assumption.

   Stop here until answered.

6. **Propose the change(s)**

   For each change decided in step 4, invoke the `openspec-propose` skill with a description
   that carries the relevant prompt text, the user's answers, the assumptions you made, and the
   concerns worth encoding as requirements. One invocation per change, in dependency order.
   Do not re-implement the propose workflow — it owns artifact creation.

7. **File the prompt with the change**

   Once the change(s) exist, move the prompt file out of `openspec/Prompts/` into a `prompts/`
   folder inside the change folder: `openspec/changes/<change-name>/prompts/<file>.md`
   (`mkdir -p` it first). If step 4 split the prompt into several changes, it goes in the first
   change of the dependency order; name that change in the output so the others point back to it.
   If no change was created, leave the prompt file where it is.

**Output**

- Which prompt file was used
- The four-lens review (short — a few bullets per lens, or "nothing to flag")
- The one-change-or-several call and why
- The decisions the user made and the assumptions you took
- Whatever `openspec-propose` reports for each change: name, artifacts, next step

**Guardrails**
- Never edit code. This command produces planning artifacts only.
- Do not edit or delete the prompt file — the only change to it is the step 7 move.
- Read specs and code before reviewing — a review from filenames alone is worthless.

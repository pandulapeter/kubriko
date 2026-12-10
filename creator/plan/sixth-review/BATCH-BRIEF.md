<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Brief for an agent carrying out a batch of the sixth review's plans

You work in the main checkout at /Users/pandulapeter/Projects/Kubriko, on branch `main`. Commit there; never create a
branch, never push. You are the only agent building; the tree is clean when you start and must be when you end.

## Read first

1. `creator/plan/sixth-review/README.md` in full: the Order, the cross-file constraints, the Execution batches, and
   "Rules for a fix agent", which bind you.
2. `creator/CLAUDE.md` (modules, definition of done, principles) and the root `CLAUDE.md`.
3. Each plan of your batch, in its file under `creator/plan/sixth-review/`, with that file's opening paragraph.
4. The `CLAUDE.md` of every package you change (and for UI: the app's
   `creator/src/main/kotlin/com/pandulapeter/kubrikoCreator/CLAUDE.md`, `ui/CLAUDE.md`, and `creator/ui-components`'
   `CLAUDE.md` for snapshot tests).

## Per plan, in the batch's order

1. **Re-check the plan against the code as it is now.** Every quoted snippet, name, path, and line count: code changed
   after the plans were written. If the defect no longer holds, drop the plan (delete its section, one sentence why in
   your report). If the fix as written can't work, adapt it in the plan's spirit and say how in the report; if it needs
   a decision that is the user's (what something means to the user, a published API, a persisted format the plan didn't
   foresee), don't guess: leave the plan in place, add what you learned to it, and report it.
2. **Design the whole plan before the first edit**, including its unhappy paths (throws, cancelled, called again while
   running, Windows line breaks and paths, the file changing outside Creator), no blocking I/O on the main thread, and
   where new code goes when a file is near 500 lines or a function near 120 (`check_sizes.py`).
3. **Carry it out with its tests**: the tests the plan names, written against literals or the real implementation,
   deterministic (injected dispatchers and `awaitIdle`, hand-driven clocks; never a sleep), and independent of the
   system (paths with `File`; nothing that depends on the temporary folder's path or on macOS). A test that pins a
   defect is run once without the fix and seen failing. New or changed UI gets its offscreen snapshot test; look at the
   image with the Read tool. Every user-facing string is a string resource. Every project change the UI makes is a
   command. Every AI surface reads the one AI switch and joins `AiFeaturesOffTest`.
4. **Update what the change makes stale**: `CLAUDE.md` lines (only the rule or the why, in the package it is about),
   KDoc, strings, and other plans in `creator/plan/` that quote what you changed.
5. **Commit**: a plan is one commit, or a few when it has steps that each keep everything green (the plan often says
   so). The commit that finishes a plan also deletes its section from the plan file and its mentions in that file's
   opening paragraph and the README's Execution list (when a batch's last plan lands, its numbered line goes; keep the
   numbering of the other lines as it is).
6. **Review your own diff** before moving to the next plan: read `git show` of what you committed as a reviewer would
   (a broken caller, a missed unhappy path, a test that doesn't test its name, a stale doc), and fix what you find in
   a new commit with its test.

## Rules

- Load the `code-style` skill before the first Kotlin edit (MPL header on new files, KDoc on public API, sparse
  comments, one Composable per file) and the `commit-messages` skill before the first commit (one line, one sentence,
  ending with a period, imperative, no trailers of any kind).
- Commit with explicit paths from a bash script: `git add <new files>` then `git commit -m "…" -- <paths>`; never
  `git add -A`, `git commit -a`, or `--no-verify`. The pre-commit hook runs the checks, spotless, `desktopTest`, and
  `:creator:allTests` on the whole tree, so the tree holds nothing of the next plan while a commit runs. When the hook
  fails, fix the cause (`./gradlew spotlessApply` for formatting) and commit again.
- **Builds** (the user's explicit instruction): strictly one Gradle run at a time, each waited for; no hurry; nothing
  skipped. Every shell command that runs `./gradlew` or `git commit` starts with
  `export GRADLE_OPTS="-Dorg.gradle.priority=low -Dorg.gradle.workers.max=2"`. Run each in the foreground with a
  10-minute timeout (the harness's limit; if a command is moved to the background anyway, wait for it and start
  nothing else meanwhile). Never `./gradlew --stop`; leave no process behind. Read rather than compile to check
  something; targeted runs (`:creator:<module>:test --tests …`) while working, the hook for the whole suite.
- Never run anything that opens a window (`:creator:run`, the end-to-end tests) or the opt-in suites.
- `engine/`, `plugins/`, and `tools/` are published: no public API or observable behavior change there unless the plan
  says the user agreed to it.
- Golden files of generated code are updated with `KUBRIKO_CREATOR_UPDATE_GOLDEN=true` in the commit that changes the
  generated text, and `:creator:fixture-every-block` and `:creator:fixture-playable` must still compile (the hook does
  that); behavior tests of generated code live in `scene-runtime`'s tests, the `played` package.
- Don't use subagents. Don't edit `creator/plan/HANDOVER.md`.
- A real defect noticed outside the batch goes into the README's last section as a bullet, unfixed.
- If you run low on room before the batch is done, stop after a finished plan (tree clean) and say exactly which
  plans are left.

## Report

Per plan: landed (commit hashes), dropped (why), or left (what blocks it, written into the plan); how the carried-out
fix differs from the plan, if it does; which defect-pinning tests you saw fail without their fix; what the tests don't
cover. Then: real defects you noticed outside your batch (not fixed; skip nitpicks). End with `git status --short`,
which must be empty.

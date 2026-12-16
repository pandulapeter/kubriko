<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Sixth review: what is left

A review of Kubriko Creator (`creator/` and this folder) started at commit `d987efa4c` on 2026-12-09, under the
`codebase-review` skill: bugs, improvements, optimizations, and unintuitive UI, with liberty to rename and rearrange.
Its fixes are the commits after `d987efa4c` on `main`. This folder holds only what is not done yet; delete each item
as it lands, and the folder with its last one.

The reviewers' findings are all fixed, carried out as plans, or dropped; what is left is step 3 of the Order. Paths are under
`creator/src/main/kotlin/com/pandulapeter/kubrikoCreator/` for the app (`ui/…`, the root package), and under the named
module otherwise.

## Order

1. **The fixes and the regression read** are done: every simple finding was fixed, dropped, or moved to a plan, and what
   two reads of `d987efa4c..HEAD` found was fixed or planned the same way.
2. **The plans** for the complex findings are all carried out, the last batch on 2026-12-16, and their files are gone.
   The last reports said what is near the 500-line limit: `ui/WorkspaceScreen.kt` 497 lines, `ui/WorkspaceToolbar.kt`
   490, `WorkspaceController.kt` 499, `ui/texts/CommandProblemTexts.kt` 498 (a new `CommandProblem` probably means
   splitting it), `AssistantChat.kt` 496, `AcpAgent.kt` 487, `BlockTypesController.kt` 487, `CommandExecutor.kt` 469,
   `SceneView.kt` 459, `SceneEditingController.kt` 425.
3. **What is left:** one agent verifies the bullets under "Seen while carrying out the plans", as a fix agent
   does; one read-only agent reads `git diff 056d40aec..HEAD -- creator engine plugins tools` for a change that breaks a
   caller, a documented usage, or another change, and what it finds is fixed; then this folder is deleted, and the
   memory note `sixth-review.md` and `../HANDOVER.md` say so.
4. **The decisions** the plans asked for were taken by the user on 2026-12-10 and carried out with them.

## Rules for a fix agent

- One build at a time on this Mac, and never while the user says the machine is busy: one agent, one Gradle run,
  waited for, with a timeout (25 minutes at most). Never `./gradlew --stop`. Leave no background process behind.
  Every Gradle run, a commit's hook included, has `GRADLE_OPTS="-Dorg.gradle.priority=low -Dorg.gradle.workers.max=2"`
  exported in its shell command, so Android Studio stays usable beside it; there is no hurry, and nothing is skipped.
- Per finding: verify it against the code as it is now; load `code-style` before the first edit and read the
  `CLAUDE.md` of every package changed; fix it with the test its logic needs (a test that pins a defect is run once
  without the fix and seen failing, which only the report says); update the `CLAUDE.md` lines, KDoc, and strings the
  fix makes stale. A finding that does not hold is dropped with one sentence why.
- A fix that turns out bigger than local and obvious (it changes threading, timing, lifecycle, a persisted format, or
  a contract between modules, has several reasonable designs, or runs well past a screen) is reverted from the tree
  and moved to the matching plan file here with what was learned.
- One finding, one commit, by the `commit-messages` skill, staging its paths by name (`git commit -- <paths>`, from a
  bash script: zsh does not split an unquoted variable holding several paths). The pre-commit hook compiles and tests
  the whole tree, so the tree holds nothing of the next finding while a commit runs. Never `--no-verify`, never push.
- A UI test that holds a drag, or leaves an animation or an auto-scroll loop running, drives the clock by hand
  (`mainClock.autoAdvance = false`), or `waitForIdle` never returns. Nothing that opens a window runs on this Mac.
- `engine/`, `plugins/`, and `tools/` are published: no public API change there.
- The agents that carry out the plans run on Opus (the user's instruction, 2026-12-10).

## Seen while carrying out the plans, unverified

Verified and fixed, planned, or dropped by one agent after the last batch, as a fix agent does.

- Creator's own writes that `OwnWrites` doesn't record count as the agent's, for a turn's Undo and for the run gate, which
  then asks more than it needs to (verified by reading): the build files `KubrikoBuildFiles.sync` changes after
  `BlockTypeBatchWriter.write`, `gradle.properties` and the application ID `SetProjectSettings` writes, `ConvertToCode`'s
  serialization file, and what `SetTarget` and `UpgradeProject` change. Recording them as they are isn't enough, so this
  is bigger than local: the watcher must still report these files, and a recorded stamp hides them from it; and they are
  edited in place, so an agent's own edit of the same file would pass the gate as the user's, and Undo would leave it.
  The same gap is open today for a definition an agent edited and the user then changed through Creator: its last writer
  is the user, so the gate doesn't ask about the agent's part (read in the code, not reproduced by a test yet).
  Recommended: `OwnWrites` keeps the content hash before and after each such edit, apart from the stamps. The gate trusts
  a file only when that chain starts at the baseline's hash, has no gap, ends at the file as it is now, and holds no
  agent's write; Undo treats the synced build files as it treats generated code, unless the user wrote in the chain.
  `commands/CLAUDE.md` says the synced build files aren't recorded, which changes with it.
- M10's last step still waits for a measurement: `CreatorBenchmarkTest` gained the step "Regenerate the code alone after
  a Block is added to an Actor type", which is opt-in and was never run. Run it under the benchmark's switch (not on the
  user's Mac while it is busy); only if walking the sources each batch shows there, the file watcher tells the store
  whether a source file changed instead.
- A page or document created where another one was moved away from (`hero` moved to `cast/hero`, then a new `hero`), and
  deleted while it is open, shows the one moved instead of closing, since its writes never take the old move back, as a
  sprite's do (`MovedFiles.forget` in `ReplaceFiles`): forget it in `ScreenplayStore`'s and `DocumentStore`'s writes too.
- A sprite just made in the sidebar (`CreateSprite`, `ImportSpriteFrames`) is opened before its file is written and
  scanned, so the sprite editor says for a moment that it can't be read: show the progress while the sprite was never
  found yet and its command still runs.
- `EveryBlockTypes` doesn't reach every part of `ProjectShape`: emptying `countedTypes`, `timedFamilies`, `actedOn`, or
  `pluginManagers` leaves `GeneratedTypeCodeTest` green (only emptying `watches` fails it), so a type whose cached code
  should change with one of those would go unnoticed: add types to the fixture that make each of them matter.

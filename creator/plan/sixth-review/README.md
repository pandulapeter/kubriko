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

The reviewers' findings that were simple are fixed, and their lists are gone from this file; the complex ones are the
plans beside it, each verified against the code when it was written. Paths are under
`creator/src/main/kotlin/com/pandulapeter/kubrikoCreator/` for the app (`ui/…`, the root package), and under the named
module otherwise.

## Order

1. **The fixes and the regression read** are done: every simple finding was fixed, dropped, or moved to a plan, and what
   two reads of `d987efa4c..HEAD` found was fixed or planned the same way.
2. **The plans** for the complex findings are written, verified against the code, and challenged (each says so
   under its header): `workspace-and-shell.md`, `editors.md`, `assistant-and-commands.md`, and
   `generated-code-and-store.md` here, each opening with the order its plans go in. They are carried out now, by the
   `codebase-review` skill's execution (section 4), a few plans per agent in the batches under Execution, one building
   agent at a time by the rules below, re-checking each quoted snippet first, since fixes changed code after the plans
   were written.
   Across the files: S5 and S9 build on `AppQuit`, `QuittingScreen`, and `ui/PrimaryModifier.kt`. Several files the plans add to are at or near the 500-line limit
   (`ui/WorkspaceScreen.kt`, `WorkspaceController.kt`, `BlockTypesController.kt`, `CommandExecutor.kt`, and the Scene
   runtime's `SceneView.kt`); the plans say where the new code goes.
3. **The decisions** the plans asked for were taken by the user on 2026-12-10 and are written into the plans, each
   stating only the design chosen.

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

## Execution

The batches go one after the other, each to one agent, in this order; within a batch, in the order listed. The high
severity plans come first, then each area after what it depends on. Each batch keeps to one area,
and the cross-file constraints above hold across them.

9. **Leaving a project and the assistant's state:** S5, S4, S16.
10. **Menus:** S9, S21.
11. **The window and the system:** S29, S12, S7, S28.
12. **Editing values and Blocks:** T5, T23, T6, T7.
13. **Renaming:** T13, T17, E9.
14. **The sidebar:** S17, S18, S22.
15. **The Scene editor:** E5, E4, E6, E20.
16. **The sprite editor:** E12, E21.
17. **The Scene editor's classes:** W6, W8, W20, W10.
18. **The console:** S24, S11, W19.
19. **Templates, upgrades, and Gradle:** I1, W9, S10, I21.
20. **The agent:** A5, A7, A10, A11.
21. **Conversations and streaming:** A15, A16.

## Seen while carrying out the plans, unverified

Verified and fixed, planned, or dropped by one agent after the last batch, as a fix agent does.

- Creator's own writes that `OwnWrites` doesn't record (build files synced by `KubrikoBuildFiles.sync`,
  `gradle.properties` written by `SetProjectSettings`, `ConvertToCode`'s serialization file) count as the agent's, for a
  turn's Undo and for the run gate, which then asks more than it needs to: record them as Creator's or the user's.
- While a turn runs, the user's own edits leave the open Scene waiting too, with a note saying the assistant changed
  the code (`needsApproval` is true for the whole turn): the user's own changes load as they always did, or the note
  says what is true.
- The run gate's untested corners: regenerated code written with the union of its batch's writers, and the
  `CenterNotice` Reload label of a Scene waiting with no classes loaded (no snapshot).
- A conversation forgotten (`AssistantTurns.forget`) while one of its turns is still in `begin`'s checkpoint and health
  check gets that turn added afterwards, and nothing drops it: its checkpoints' contents stay until the project closes.
- M10 left its last step undone, since it waits for a measurement: `CreatorBenchmarkTest` gained the step "Regenerate
  the code alone after a Block is added to an Actor type", which is opt-in and was never run. Run it under the
  benchmark's switch (not on the user's Mac while it is busy); only if walking the sources each batch shows there, the
  file watcher tells the store whether a source file changed instead. `GeneratedTypeCodeTest`'s whole-project
  comparison takes about 29 seconds in every `:creator:allTests`: see whether it can check the same with less.
- Discarding a generated support file's changes while a definition file is unreadable or the project is read-only is
  dropped without a word, as a type's is: say why nothing happened.
- `assertNoFrameAllocates` fails now and then in a whole `:creator:scene-runtime:test` run, the pre-commit hook's
  included (1 to 24 bytes a frame, in `FrameTimeTest` and `ScenesTest`; at `df2b47b15`, before batch 8, too), never
  when the `played` package runs alone. Likely cause: the engine's `ActorCuller` walks `visibleActors` and
  `dynamicActors` with `for (actor in actors)`, which allocates the persistent vector's iterator on every cull (every
  100 ms of game time, so every frame of `aHitchMovesActorsNoFurtherThanATenthOfASecond`'s 250 ms ones, which measured
  exactly 24 bytes a frame) unless C2's escape analysis removes it, which a busy machine compiles late. Walk them
  without an iterator, and see whether the flake goes.

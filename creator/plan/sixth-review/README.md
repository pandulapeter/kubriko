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
   under its header): `assistant-and-commands.md` is what is left of them, opening with the order its plans go in.
   Batches 1 to 19 of Execution are carried out; the rest go on in the order listed, as the user asked on 2026-12-15,
   asking the user whether to continue about every half hour. A batch goes to one fresh agent on Opus, whose whole brief is
   `BATCH-BRIEF.md` here plus the batch's line and what the batches before it changed under its plans (the last
   reports said: `ui/WorkspaceScreen.kt` 497 lines, `ui/WorkspaceToolbar.kt` 490,
   `WorkspaceController.kt` 499, `ui/texts/CommandProblemTexts.kt` 498 (a new `CommandProblem` probably means splitting
   it), `AssistantChat.kt` 496, `BlockTypesController.kt` 487, `CommandExecutor.kt` 469,
   `SceneView.kt` 459, `SceneEditingController.kt` 425); one building agent at a time, by the rules below.
   Several files the plans add to are at or near the 500-line limit
   (`ui/WorkspaceScreen.kt`, `WorkspaceController.kt`, `BlockTypesController.kt`, and `CommandExecutor.kt`); the plans say where the new code goes.
3. **After the last batch:** one agent verifies the bullets under "Seen while carrying out the plans", as a fix agent
   does; one read-only agent reads `git diff 056d40aec..HEAD -- creator engine plugins tools` for a change that breaks a
   caller, a documented usage, or another change, and what it finds is fixed; then this folder is deleted, and the
   memory note `sixth-review.md` and `../HANDOVER.md` say so.
4. **The decisions** the plans asked for were taken by the user on 2026-12-10 and are written into the plans, each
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
- `AssistantController.isWorking` lags one main-thread dispatch behind a chat's `isBusy` (`stateIn`), so a turn
  starting in that instant lets the user leave without `AssistantBusyDialog` (`stopAll` still stops it).
- The engine's `MetadataManager` boxes two `Long`s a tick for its public runtime `StateFlow`s, and
  `ParticleEmitter.Mode.Continuous(() -> Float)` boxes a `Float` a call: both are public API, so removing either is
  the user's decision (a primitive-returning `fun interface` beside the lambda, as the root `CLAUDE.md` asks of new
  providers).
- Commands beside `EditBlock`, `EditText`, `SetActorValues`, and `SetActorsValues` still merge two choices in a row in one
  field into one undo step, since only those ask `TypedEdits.isTyping`: `EditProperty` (a switch's initial value),
  `SetLocalValue`, `EditParameter`, `SetAppearance` (the shape, the sprite), `SetSceneValues`, and perhaps
  `SetProjectSettings` and the custom Events' details. Give each the same `isTyped`, by what is found to merge.
- The custom Events editor (`useOf`) looks for senders among the types only, so an Event that only one of the project's
  shared custom Blocks sends, or only Kotlin (`send<Name>`, `queue<Name>`), reads "Nothing sends it yet", and the health
  check counts Kotlin but may miss a shared custom Block the same way (`CustomEventChecks`): count both.
- A page or document created where another one was moved away from (`hero` moved to `cast/hero`, then a new `hero`), and
  deleted while it is open, shows the one moved instead of closing, since its writes never take the old move back, as a
  sprite's do (`MovedFiles.forget` in `ReplaceFiles`): forget it in `ScreenplayStore`'s and `DocumentStore`'s writes too.
- A sprite just made in the sidebar (`CreateSprite`, `ImportSpriteFrames`) is opened before its file is written and
  scanned, so the sprite editor says for a moment that it can't be read: show the progress while the sprite was never
  found yet and its command still runs.
- When Gradle never confirms a cancelled operation, a closing project's lock is released only after the connection's
  30-second wait (`ToolingOutcome.STOP_TIMEOUT`), while `AppController` waits only 5 seconds beyond the project's own
  close steps, so opening the same project again in between may say that it is open elsewhere: check, and make the two
  waits agree or the message say what is true.

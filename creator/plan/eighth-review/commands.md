<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# commands (creator/commands: `commands/**`, `context`)

Paths are from `creator/commands/src/main/kotlin/com/pandulapeter/kubrikoCreator/`. "Measured" means run by a scratch
harness (`scratchpad/commands/{Bench,Prof,Last}.kt`, `run.sh`) against the classes already compiled in
`creator/*/build`, with real files, the fake type repository, and test dispatchers. No Gradle, no repository change. The
project measured: 500 Actor types, 5,000 Blocks, 10 Scenes of 2,000 Actors, 2,000 Kotlin files of 120 lines, on this Mac.
Neither inheritance nor custom Blocks were in it.

### commands-1 Deleting a folder of Actor types rewrites and keeps every Scene once per type
severity: high · kind: performance · effort: M · verified (measured)
where: commands/folders/DeleteFolder.kt:72,78 (`CompositeCommand.apply(context, CompositeCommand.Input(deletes + folders))`), each delete then commands/DeletingWithUsages.kt:59 (`add(Invocation(ReplaceScenes, ReplaceScenes.Input(it)))`), whose inverse holds the whole text of each Scene (commands/ReplaceScenes.kt:41-47); commands/HistoryBudget.kt `withinBudget` keeps the newest step however large.
scenario: a folder of 50 types whose Actors are in the 10 Scenes. One `DeleteFolder` took 10.0-10.7 s holding the change lock (0.6 s without Scenes or Kotlin files, 4.3-5.1 s with the Scenes only), its undo 2.9 s, and the single undo step reports 263,890,200 retained bytes, against a 64 MiB budget for the whole history: 50 copies of all 10 Scenes. It grows as types x Scenes, so 50 types over 100 such Scenes would hold about 2.6 GB (extrapolated), enough to run Creator out of memory. The other time goes to each part scanning every Kotlin file with a regex (`ProjectReferences.fileNaming`, 61% of samples with the Kotlin files there) and rebuilding the inheritance and relations (`DeleteActorType.validate`).
fix: make the clean-up take all the subjects at once: `deleteWithUsages(subjects, deletes)` computing one `projectReferences(subjects)`, one `ReplaceScenes`, one `ReplaceTypes`, one `ReplaceCustomEvents`, then the bare deletes; `usagesOfDeleting(subjects)` and `InheritanceAfterDeleting` already take several. The smallest step that bounds the memory alone: when `CompositeCommand` builds its inverse, keep for each Scene only the content of the earliest part. Tests: deleting a folder of N types writes each Scene once (count through `sceneWriteText`) and its `retainedBytes` doesn't grow with N; `DeletingEveryThingTest` and `EveryWriteCommandTest` keep the round trip.
Not measured: folders of sprites and sounds, which go through the same per-part path.

### commands-2 Undoing the rename of a type or Scene also renames references that were there before the rename
severity: medium · kind: bug · effort: S-M · verified (reproduced)
where: commands/actorTypes/RenameActorType.kt:42 (`inverse = Invocation(RenameActorType, Input(actorType = input.newName, newName = input.actorType))`); the same in commands/scenes/RenameScene.kt:60 and, for Scenes, commands/folders/FolderRelocation.kt:71 (`back(false)`). By reading only: commands/managerTypes/RenameManagerType.kt:46. The failure path has it too, commands/actorTypes/TypeRenaming.kt:44-45,54, whose comment "only references this rename made point to the new one" isn't true then.
scenario: Player's Blocks name a type "Ghost" that doesn't exist (an agent's or hand edit, a merge). The user renames Bat to Ghost, a natural way to fix that finding, then presses Undo. The Block now adds "Bat", not "Ghost": the undo silently changed what the game does. Reproduced for RenameActorType, RenameScene, and RenameFolder of Scenes ("new/one" became "old/one"). Nothing reports it, since the reference now resolves. Creator's own rule is that an undo puts back what was replaced rather than an inverse worked out by hand (commands/CLAUDE.md).
fix: keep the types and custom Events the rename changed (`keepingTypes`, `ReplaceCustomEvents`), as RenameState, RenameTimer, and the resource renames do, with a moves-only rename as the first part of the inverse (`RenameResource.movesOnly` is the pattern), and use the same in the failure path. Test: in `EveryReferenceTest`, before each rename add a reference to the new, missing name, and expect the undo to leave every type and file as it was.

### commands-3 Moving many Actors, and editing pages, isn't counted in the history's memory budget
severity: medium · kind: performance · effort: S · verified (zero count measured; totals calculated)
where: commands/WriteCommand.kt:70 (`public fun retainedBytes(input: I): Long = 0`), not overridden by SetActorsState, SetActorsValues, RestoreActors, EditPage, EditDocument, ReplaceTypes, though their inputs hold every Actor's saved state or a whole text (commands/scenes/SetActorsState.kt:32, commands/scenes/RemoveActors.kt:32, commands/screenplay/EditDocument.kt:47).
scenario: five moves of 2,000 selected Actors each count 0 bytes, while the revert of each holds 154,000 characters of state. With 5,000 Actors and 200 steps that is roughly 75-150 MB (depending on string encoding) for the smallest possible states, more with Properties, and the 64 MiB limit never acts.
fix: count the states' and texts' lengths in those commands. Because a new command silently inherits 0, drop the default so the compiler asks, or add a check to `EveryWriteCommandTest`, which already has every command's inverse: a step whose serialized input is over some size must report a comparable `retainedBytes`.

### commands-4 Typing in one field pushes every earlier change out of what the AI is told
severity: medium · kind: bug · effort: S · verified (reproduced)
where: commands/CommandExecutor.kt:216 (`changeLog.record(...)` for every applied change, before the undo merge); commands/ChangeLog.kt:43 (`CAPACITY = 200`); context/ChangesSummary.kt (20 shown).
scenario: the user deletes the type Bat, then types 205 characters into a field. Undo merges them into one step (2 steps in all), but the next message tells the agent "186 earlier changes; edit_property at Player; edit_property at Player; ..." twenty times. The deletion isn't named at all. Twenty keystrokes are enough to hide it behind the count. By reading: `AssistantTurns.keepEnded` takes a turn's changes from the same log, so when more than 200 changes are made during a turn its Undo reports fewer than it reverted.
fix: when a record has the same command, target, origin, and step as the newest one, replace that one with the new revision instead of adding (`since(revision)` still returns it, as its revision is the newer). Since `forgotten` is computed from revision numbers, count dropped records rather than the difference. Test: the scenario above names `delete_actor_type at Bat` and lists `edit_property at Player` once.

### commands-5 Every pause in editing reads every hand-written Kotlin file again
severity: low · kind: performance · effort: M · verified (measured)
where: context/HealthFindings.kt:24 (`handWrittenKotlin().values`) and :26 (`SceneEditorLookupChecks.of(types) { handWrittenKotlin() + ... }`), run 500 ms after each change by the workspace's `ProjectHealth`.
scenario: 2,000 Kotlin files cost 65-85 ms per check with the disk cache warm, of 96-173 ms for the whole check, and are read a second time when a Manager type has a Kotlin parent. It is off the main thread, so the user feels no stall here; a slow or network disk, or a virus scanner, makes it worse. The rest is modest: `HealthChecks.of` 15-23 ms, relations 1-9 ms, Scene counts 1-5 ms.
fix: keep each file's text by its size and time, as `FileCheckpoints.known` does, and read it once per check. Test: a second check with nothing changed reads no file.

### commands-6 The check of a turn's mistakes builds the project's family again for every type, under the change lock
severity: low · kind: performance · effort: S · verified (measured)
where: context/ProjectMistakes.kt:74 (`val scope = scopeOf(type)`), :83 (`validateFamilyCustomBlocks(scope.actorTypeNames.mapNotNull { blockTypes?.actorType(it) }, type.name)`), :92 (`validateBlocks(event, listOf(index), scope)` per Block).
scenario: 124-170 ms for 500 types once warm, 140-339 ms the first time, at a turn's start and each check, during which a user's change waits. The code is quadratic in types, so it grows about fourfold when they double, and inheritance and custom Blocks, which weren't in the measured project, can only add.
fix: build the family once per check and pass it (`BlockScope.of` takes one already), and validate an Event's Blocks with one list of scopes. Test: the mistakes of `EveryBlockTypes` stay the same.

### commands-7 Each kept turn holds two full maps of the project's paths
severity: low · kind: performance · effort: S · verified (measured; the total is calculated)
where: commands/AssistantTurns.kt:62-63 (`Turn.before`, `after`), :76 (`overlapping`), :424 (`UNDOABLE_TURNS = 20`, per conversation).
scenario: 40 checkpoints of 2,010 files hold 9.4 MB, so a conversation with 20 undoable turns holds that much. Five open conversations are harmless; 50 would hold about 470 MB. Closing a conversation frees its turns (`AssistantChat.close`), except those that an overlapping turn of another conversation still refers to.
fix: once a turn ends, keep only the entries of the files that changed, and clear `overlapping`, which is read last when it ends. Alternatively reuse the path strings of `known`. Test: a turn that changed one file of many keeps one entry.

## What adding a command requires

The command's object, its entry in `CommandRegistry`, its title in the app's `CommandTitles.kt`, and an invocation in
`EveryWriteCommandTest`. None is found by the compiler, but a test fails for each (`everyCommandClassIsRegistered`,
`CommandTitlesTest`, `everyWriteCommandIsHereOrHasNoUndo`); a tool also needs its group in `CommandRegistryTest`. The
only silent omission found is `retainedBytes` (commands-3). New kinds of names are held by exhaustive `when`s.

## Checked and found solid

Read, not run, unless said:

- `CommandExecutor`: one change at a time, no change cut short, closing waits for those requested.
- History: 200 steps, merging while typing (run: 205 keystrokes were one step), dropping steps whose files changed outside.
- `CompositeCommand`'s rollback, and `SceneStore` writing all Scenes or none.
- A turn's Undo with a user editing at once: files the user or another conversation changed are left alone, and a file is
  put back only if it is still as the turn left it.
- `KeyedCache` and the revisions its keys are read from.
- Deletes: usages and clean-up come from the same list of names, with exhaustive `when`s.
- Undo of resource, state, timer, routine, and custom Event renames puts back what was replaced, so commands-2 doesn't apply.
- Validating `EditBlock` takes under 1 ms at 500 types, and moving 2,000 Actors 32-60 ms once warm (both run).

## Not covered

Git commands (`commands/git`), project commands (upgrade, targets), the files of custom Blocks written in Kotlin,
`RestoreMarkdown`/`RestorePage`, and most Manager type commands weren't read closely. I didn't do a systematic pass for
validation gaps that let an invalid model through; none was found in what was read, which isn't evidence that there are none.

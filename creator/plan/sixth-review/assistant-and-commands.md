<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Sixth review: the assistant, the MCP server, and commands

Plans verified against `main` after `6cf9e992e`. Paths are under `creator/`; `commands/…` means
`commands/src/main/kotlin/com/pandulapeter/kubrikoCreator/commands/…`, and the same for the other modules. Order: C1
before A1 (A1's run gate reuses C1's write attribution), C1 before A12 (both change `AssistantTurns`), C4 and C12 in
either order (both touch `EditProperty.apply`: C4 its Scene step and inverse, C12 its local `put`), C9's `targetOfPath`
in a file of its own, since C1 may delete `TurnFiles.kt`. A1 and A12 hold checkpoints only to compare
them; whichever of them lands after I5 (`generated-code-and-store.md`) uses its `forComparing()` copies, and I5, if it
lands after them, converts their holders. A16 stands alone and goes last. C13 and C9 both add to `Applied` and to
`CompositeCommand`'s merge, so whichever lands second merges both.

## C1: Undoing an assistant turn leaves every file the user changed through Creator during the turn as the user left it

**Challenged:** amended — custom Events are written by the write loop, not inside `apply`; the steps' writer is named;
the batch's writers reach the store through a defaulted `BlockTypeRepository.writingAs` instead of new parameters on
every write (so the fakes keep compiling); the controller's line budget; and the limits that stay as today.
**Kind:** bug  ·  **Severity:** high
**Files:** `core/…/project/OwnWrites.kt`, `core/…/actors/store/BlockTypesController.kt`, `core/…/actors/store/BlockTypeStore.kt`,
`core/…/actors/store/NamedDefinitionFiles.kt`, `core/…/actors/store/ConvertedTypes.kt`, `commands/…/commands/CommandExecutor.kt`,
`commands/…/commands/AssistantTurns.kt`, `commands/…/commands/TurnFiles.kt`, `workspace/…/workspace/GradleWorkspaceOpener.kt`,
`commands/src/test/…/commands/TurnUndoTest.kt`, `core/src/test/…/project/OwnWritesTest.kt`, `core/src/test/…/actors/store/BlockTypesControllerTest.kt`,
`commands/…/commands/CLAUDE.md`, `ai/…/ai/assistant/CLAUDE.md`

### Problem

Undoing a turn (`AssistantTurns.undo`) restores every file that differs between the turn's two checkpoints, except
`othersFiles`, which `filesOthersChanged` works out from the change log: one `CommandTarget` per `ChangeRecord`, turned
into paths by `filesChangedBy` (`commands/…/commands/TurnFiles.kt`):

```kotlin
is CommandTarget.BlockType -> if (target.name == ProjectCustomBlocks.TYPE_NAME) blockTypes?.projectBlocks?.value?.forEach { … }
is CommandTarget.Scene, CommandTarget.VersionControl, CommandTarget.Game -> Unit
```

plus `mentionPathsOf`, which maps a type to its definition file only while it exists. A change the user makes during the
turn that writes more than its one target is reverted by the turn's Undo:

- `RenameActorType` (target: the new name) also deletes the old definition and rewrites every Scene with its Actors,
  every type referring to it, and the pages mentioning it. Undoing the turn brings back the old definition next to the new
  one and reverts the Scenes and the other types to the old name.
- `DeleteActorType`: the deleted type no longer exists, so `mentionPathsOf` names nothing and Undo brings the type back.
- Any Scene-only change: `CommandTarget.Scene` adds no path at all, so the user's Scene edits are reverted.

Also, `ChangeLog` keeps 200 records (`ChangeLog.CAPACITY`), so the user's changes beyond that during one long turn are
forgotten too (`theUsersChangesDuringTheTurnStayHoweverManyFollowIt` only covers changes after the turn ended). Only
`TurnUndoTest.whatTheUserChangedMeanwhileStays` covers this, with a one-file change.

### Fix

Record who made each of Creator's own writes, and decide the turn's files from that instead of from targets.

1. `OwnWrites` (shared by every store of a workspace, made in `GradleWorkspaceOpener.open`) gains a writer:
   `@Volatile var writer: String?` (the conversation ID of `AiStepOrigin`, or the constants `USER` and `OUTSIDE_CLIENT`
   for the user and outside MCP clients, or null for Creator's own background work), and `record(file, writers =
   setOfNotNull(writer))` keeps, per file, the newest generation of each writer (`ConcurrentHashMap<File, Map<String, Long>>`).
   New: `writersSince(generation): Map<File, Set<String>>`.
2. `CommandExecutor.applyChange` and `stepHistory` set `context.scenes.ownWrites.writer` before applying and reset it in
   a `finally`; both run under the change lock, so no other change writes meanwhile. `applyChange`'s writer follows
   its caller (the conversation, `OUTSIDE_CLIENT` for `isByAi` without an origin, `USER` otherwise); `stepHistory`'s is
   `USER`, since only the user steps the history (`EditorHistory.step`; an AI's Undo is `AssistantTurns.undo`, whose
   `restore` records nothing). Scenes, pages, documents, sprites, and resources are written inside `apply`, so they are
   attributed right. Custom Events and the project's custom Blocks are not: `ProjectDefinitions` queues them on the
   controller like types, so they take step 3's path.
3. Block types, custom Events, and the project's custom Blocks are written later, by `BlockTypesController`'s write
   loop, on the IO dispatcher, while another change may hold the lock and have set `writer`. So `BlockTypesController`
   takes a `currentWriter: () -> String?` (wired to `ownWrites::writer` in `GradleWorkspaceOpener`; default `{ null }`),
   read in `queue`; each queued `PendingWrite` carries the writers that queued it (a coalesced write in
   `withoutOverwrittenSaves` unions them, and `unwrittenPartOf` keeps them on a retry). `BlockTypeBatchWriter` runs each
   write inside `repository.writingAs(write.writers) { … }`, a new `BlockTypeRepository` member defaulting to running
   the block, which `BlockTypeStore` overrides with an `OwnWrites` thread-local that `record` reads before the volatile
   `writer` (the batch is blocking code on one thread). That covers the definition files the store writes and deletes,
   `NamedDefinitionFiles`, and `ConvertedTypes` without a parameter on each of their functions. `record`'s fallback to the
   volatile `writer` from another thread then reaches only regenerated code, which step 4 leaves out. Keep
   `BlockTypesController.kt` (484 of 500 lines) within its limit: the writer capture lives in `PendingWrite` and the batch
   writer, and the controller gains only the constructor parameter and one line in `queue`; M4
   (`generated-code-and-store.md`) moves `reportFailure` out of it, so whichever lands second rechecks the count.
4. `AssistantTurns.filesOthersChanged` becomes: the files whose writers since `before.ownWritesGeneration` include anyone
   but this conversation (null writers count as someone else, so a file is kept when in doubt), plus
   `filesOtherTurnsEdited()`. Drop the `unnamed`/`CommandTarget.Project` special case and the change log from it, so the
   cap no longer matters. Generated code (`codeLocation.directoryOf("generated")`) is left out of both sides: it follows
   its definitions, regenerated by `reloadTypes` after `restore`.
5. `end`'s `known` (files a command already recorded) becomes every file `ownWrites` saw written since the turn began, plus
   other turns' edits minus this turn's own, so `filesChangedBy` is only left for `CommandTarget.Project` in its other caller,
   if any remains (otherwise delete it with `TurnFiles.kt`).

Files the user changes outside Creator (another editor) during a turn still look like the agent's; that limit stays and
goes into `ai/assistant/CLAUDE.md` beside the Undo rule. Two more stay as today: Creator's own automatic commands
(`FollowKotlinWords`, dispatched by `KotlinWordFollower` as the user's) count as the user's, so types it rewrote after the
agent renamed a word stay on Undo; and the build files `KubrikoBuildFiles.sync` brings in line after a batch aren't
recorded at all, so they count as the agent's. Both CLAUDE.md files gain one line on the writer attribution.

### Tests

`TurnUndoTest`: `aTypeTheUserRenamedDuringTheTurnStaysRenamed` (a Scene holds a Bat; the user renames Bat to Racket while
the agent changes Ball; after Undo, `Racket.json` exists, `Bat.json` doesn't, the Scene names Racket, and Ball is as
before), `aTypeTheUserDeletedDuringTheTurnStaysDeleted`, `aSceneTheUserEditedDuringTheTurnStays`,
`theUsersChangesStayBeyondTheChangeLogsCapacity` (250 user changes during the turn). `OwnWritesTest`:
`writesAreAttributedToTheirWriters` and `aWriteInsideWritingAsIgnoresTheCurrentWriter` (another thread's `writer` set
meanwhile). `BlockTypesControllerTest`: `aCoalescedWriteCarriesEveryWriterThatQueuedIt`, and
`aCustomEventTheUserSavedDuringTheTurnStays` in `TurnUndoTest`.

## A1: Creator asks the user before the assistant runs code that changed since the user last ran it or allowed it to

**Challenged:** amended — `RunApprovals` belongs to `CommandExecutor` (it needs the change lock, which `CommandContext`
doesn't have) and the gate runs in `call`; a file the user wrote and the agent then edited by hand is asked about, and
regenerated code following the user's own edits isn't; the Scene gate sits in `SceneEditingController`, where every
build-and-load starts (opening a Scene, W11's re-open, the game module choice), not only behind `markSceneOutdated`;
Reload after it doesn't force a clean build; `needsApproval` clears when a turn ends having changed nothing; it fails
closed; the user's Play takes its checkpoint before the build; checkpoints are held as I5 allows.
**Kind:** bug (security)  ·  **Severity:** high
**Files:** `commands/…/commands/RunApprovals.kt` (new), `commands/…/commands/CommandExecutor.kt`, `commands/…/commands/ActionCommand.kt`,
`commands/…/commands/game/StartGame.kt`, `commands/…/commands/WriteCommand.kt`, `commands/…/commands/screenplay/AddPageImage.kt`,
`commands/…/commands/CommandProblem.kt`, `core/…/project/OwnWrites.kt`, `ai/…/ai/assistant/ClaudeAgentOptions.kt`, `ai/…/ai/assistant/PermissionHandler.kt`,
`scene-runtime/…/sceneRuntime/SceneEditingController.kt`, `workspace/…/workspace/WorkspaceController.kt` (Play and the Scene's and web player's gates' wiring),
`workspace/…/workspace/WebPlayer.kt`, `workspace/…/workspace/WorkspaceStatus.kt`, `src/main/kotlin/…/ui/texts/WorkspaceStatusTexts.kt`,
`src/main/kotlin/…/ui/scenes/SceneEditorPane.kt`, `src/main/kotlin/…/ui/texts/CommandProblemTexts.kt`, `src/main/kotlin/…/ui/assistant/RunApprovalCard.kt` (new),
`src/main/kotlin/…/ui/assistant/AssistantTranscriptList.kt`, `src/main/composeResources/values/strings.xml`, tests below,
`ai/…/ai/assistant/CLAUDE.md`, `commands/…/commands/CLAUDE.md`, `commands/…/commands/game/CLAUDE.md`

### Problem

An agent can write code and run it without the user being asked once:

- Edits of Kotlin files and of `.kubriko/` (whose Kotlin Blocks are verbatim Kotlin) are allowed without a question
  (`UndoableEdits.covers`), since a turn's Undo puts them back.
- Claude Agent is started with every tool of Creator's server allowed (`ai/…/ai/assistant/ClaudeAgentOptions.kt`):
  `val allowedTools = listOf("mcp__${McpToolServer.SERVER_NAME}")`, `start_game` included.
- Every other agent asks, and `PermissionHandler.allowingCreatorTools` allows any Creator tool whose kind isn't in
  `changingKinds`; the Claude ACP adapter (and the fallback of others) reports MCP tools as kind `other`, so `start_game`
  passes. This contradicts `ai/assistant/CLAUDE.md` ("allowed without asking when their kind … runs nothing").
- With a Scene open, a changed source marks it outdated (`ProjectChanges` → `SceneEditingController.markOutdated`), which
  rebuilds and loads the project's classes into Creator's own process.

The project's text reaches the model as instructions (the digest in the system prompt, pages, and code comments), so a
cloned project can steer an agent into writing and running anything. Separately, `add_page_image`'s `file` copies any image
on the computer into the project without a question, while the agent's own Read tools ask outside the project
(`add_resource`, named by the finding, is no longer a tool: it has no `description`).

### Fix

Creator gates running itself, for every agent: `start_game` asks once before it runs code an agent changed since the
user last played or allowed a run, the open Scene and the web player wait for the user instead of loading such code by
themselves, and an image file outside the project is refused to an AI. `build` stays ungated: it runs only the build
scripts, which `UndoableEdits` already asks about. Per-tool `allowedTools` and a flag in `allowingCreatorTools` would
depend on each agent asking, which an agent in an auto-approve mode doesn't, so the gate is Creator's own.

1. `RunApprovals` (commands, beside `UserQuestions`), made and owned by `CommandExecutor` beside `turns` and given its
   change lock (`CommandContext` is built before the executor and has no lock to give), reached as
   `CommandExecutor.runApprovals`; built on C1's writers:
   - `baseline: FileCheckpoint?`: the checkpoint of the last approval, else the `before` of the first turn of this
     session (`AssistantTurns.begin` hands it over), else null (no agent has worked, nothing to ask). It only compares,
     so it holds I5's comparison-only copy (`FileCheckpoint.forComparing()`), never a turn's own checkpoint, and a
     replaced baseline is released.
   - `suspend fun approve(origin: AiStepOrigin?): Boolean`: true at once for `origin == null` (outside clients, whose own
     permission prompts cover their tools) or when nothing but the user changed since `baseline`: take a checkpoint
     (under the change lock, on `ioDispatcher`, as `AssistantTurns.checkpoint` does), take `baseline.changesUntil(now)`
     without screenplay pages (`PageNaming.nameOf`) and without the files Creator alone wrote for the user: every writer
     since `baseline.ownWritesGeneration` is `USER` or null (Creator's background work, which is how code regenerated
     after the user's own edit is written), **and** the file is still as Creator last wrote it (a new public
     `OwnWrites.isAsLastWritten(file)`, comparing its `FileStamp`). Without that second test, a file the user changed
     through Creator and the agent then edited with its own tools, which `OwnWrites` never sees, would pass for the
     user's. A checkpoint that can't be taken (`IOException`) asks rather than allows. Otherwise publish a pending
     request (`StateFlow<List<RunRequest>>`, a `RunRequest(id, origin, changedCount)`), await the user's answer like
     `UserQuestions.ask` (a cancelled caller takes its request away), and on Run make `now` the new baseline.
   - `suspend fun approveCurrent()`: the user's own Play (the workspace's Play paths: desktop, web, and Android) and the
     Scene gate's Reload take a checkpoint off the main thread and make it the baseline. Play takes it before it starts
     the build, so an agent still writing can't slip code in between.
   - `val needsApproval: StateFlow<Boolean>`: true while a turn of an in-app conversation runs or once one of its write
     tools was applied; when a turn ends, `AssistantTurns.end` (which takes a checkpoint anyway) sets it back to false
     if nothing but the user changed since `baseline`, by `approve`'s rule. Cheap to read, for the Scene view.
2. `ActionCommand` gains `val runsProjectCode: Boolean = false`, true for `StartGame` only (`play` has no description, so
   it is no tool; `press_keys`, `wait`, and `take_screenshot` use a game already started). `CommandExecutor.call` runs
   `runApprovals.approve(origin)` before such a command's `run`, outside the change lock; refused, it returns
   `CommandOutcome.Rejected(Rejection(CommandProblem.RUN_DECLINED))`, whose English tells the agent the user didn't allow
   running the changed code and to ask what to change. `add_page_image`'s `screenshot` needs a running game, so it needs
   no gate of its own.
3. The Scene view: every build-and-load of the Scene editor goes through `SceneEditingController.startLoading`, reached
   from `markOutdated` (sources changed, and `GameModuleChoice`'s callback), from `open` while `isLoadingOutdated`, from
   `reload`, and from W11's re-open of a failed Scene (fix-3). The controller takes `mayLoadChangedCode: () -> Boolean`
   (scene-runtime gets a lambda, wired by `WorkspaceController` to `!runApprovals.needsApproval.value`). While it says
   no: `markOutdated` only notes `isLoadingOutdated` and marks the open Scene outdated with a new
   `SceneEditingState.Open.isWaitingForApproval`; `open` shows a Scene with the classes already loaded when there are
   some (outdated and waiting, as above) and otherwise a new `SceneProblem.WAITING_FOR_APPROVAL` state with the same
   Reload; W11's re-open waits likewise. Reload in the waiting state calls `approveCurrent()` and then runs the normal
   update (`markOutdated`'s path), not `reload()`'s clean build. The outdated note gets a string of its own for this
   case, saying the assistant changed code and Reload runs it. Classes loaded when the project opens (`prepare`) are
   ungated: no turn has run yet, so `baseline` is null.
4. The panel shows a pending `RunRequest` as a card of its own (`RunApprovalCard`, built like `QuestionCard` from the
   shared components): a line saying the assistant wants to start the game with code it changed, how many files, and Run
   and Don't run buttons. Strings: `assistant_run_request`, `assistant_run_request_files` (plural), `assistant_run_allow`,
   `assistant_run_decline`, `scene_outdated_by_assistant`.
5. `add_page_image`: `WriteCommand` gains `suspend fun validateCall(context, input): Rejection? = null`, which
   `CommandExecutor.call` runs for tool calls only, before `execute`; `AddPageImage` refuses a `file` outside the project
   folder (canonical, resolved on `ioDispatcher`, so a link can't lead out) with `PAGE_IMAGE_OUTSIDE_PROJECT`, whose
   English says to copy it in with the agent's own tools first. The UI's own image picking keeps working, since it
   dispatches without `call`. Both new problems get their lines in `CommandProblemTexts.kt`.
6. Leave `allowedTools` and `allowingCreatorTools` as they are (the gate is Creator's own, so they no longer decide
   anything about running), and correct `ai/assistant/CLAUDE.md`'s line about them; `commands/game/CLAUDE.md` gains the
   gate's rule.
7. The web player: a game playing in the browser is built again and its page reloaded after every change
   (`WebPlayer.onCodeChanged`), which runs code an agent changed as the Scene view's load does. `WebPlayer` takes
   `mayLoadChangedCode: () -> Boolean`, wired by `WorkspaceController` as the Scene gate is; while it says no, a
   settled change isn't built: the console says once that the assistant changed code and the game is built again once
   the user allows it (a new `WorkspaceStatus.WEB_GAME_WAITING_FOR_APPROVAL`, with its line in `WorkspaceStatusTexts.kt`
   and its string), and the change stays pending in the conflated channel. `WorkspaceController` sends it again
   (`onCodeChanged`) when `needsApproval` turns false, whether by Run on a request, the Scene's Reload, or a turn that
   ends having changed nothing but the user's files; Stop and Play approves through Play's own `approveCurrent()`.

### Tests

`RunApprovalsTest`: `nothingIsAskedBeforeAnyTurn`, `aRunAfterAnAgentChangedCodeIsAskedOnce`,
`theUsersOwnChangesAreNeverAskedAbout` (code regenerated after them included),
`aFileTheUserWroteAndTheAgentThenEditedIsAskedAbout`, `playingTheGameApprovesWhatChanged`, `aDeclinedRunIsRejected`,
`aCancelledRunTakesItsRequestAway`, `outsideClientsAreNeverAsked`, `aTurnThatChangedNothingNeedsNoApproval`,
`aCheckpointThatCantBeTakenAsks`. `AddPageImageTest`: `aToolCallCantCopyAnImageFromOutsideTheProject`,
`theUserCanAddOneFromAnywhere`. `SceneEditingControllerTest`: `aSceneWaitsForReloadAfterTheAssistantChangedCode`,
`aSceneOpenedWhileWaitingKeepsTheLoadedClasses`, `reloadWhileWaitingApprovesAndUpdatesWithoutACleanBuild`.
`WebPlayerTest`: `aChangeWaitingForApprovalIsNotBuilt` (the console says so once) and `itIsBuiltOnceAllowed`. A snapshot of
`RunApprovalCard` beside `QuestionCardTest`, and one of the waiting Scene header.

## C4: Renaming a Property onto a value left over in the Scenes is undone with that value back

**Challenged:** amended — `changeSceneStates` reports only the Actors it changed, and `withValueRenamed` leaves an Actor
holding only the leftover unchanged, so the restoring steps never covered it (the second test would fail): the rename
now drops every leftover under the new name, and only the states that held one are restored; `EditPropertyTest` is new.
**Kind:** bug  ·  **Severity:** medium
**Files:** `commands/…/commands/actorTypes/EditProperty.kt`, `core/…/scenes/StateValueRenaming.kt`,
`commands/src/test/…/commands/actorTypes/EditPropertyTest.kt` (new; the rename cases live in `PropertyCommandsTest` today)

### Problem

`RemoveProperty` keeps a removed Property's values in the Scenes, so its undo brings them back. Renaming another
Property onto that name (`EditProperty.apply`) runs `withValueRenamed` (`core/…/scenes/StateValueRenaming.kt`):

```kotlin
JsonObject(entries.filter { it.key != newName }.associate { (key, value) -> (if (key == oldName) newName else key) to value })
```

which drops the leftover value, and an Actor holding only the leftover keeps it as the renamed Property's value. The
inverse is `EditProperty` back, which renames again: the dropped value never returns, and the Actor that kept the leftover
now holds it under the old name. `EditProperty` ignores what `changeSceneStates` returns: the replaced states.

This is a case of `01-proof-and-foundations.md` → "Undo that can't be wrong", whose matrix test should pin it; it is
planned here since it loses data today and the fix is local. `RenameTimer` and `RenameActorType`, which the finding also
named, were not shown to lose anything (timers aren't in Scenes); the roadmap's matrix test settles them.

### Fix

`SceneStore.changeStates` returns only the Actors whose state the change altered, and `withValueRenamed` returns an
Actor holding the leftover but not the old name as it is, so that Actor is in no restoring step and the rename back
moves its leftover onto the old name. A leftover kept as the renamed Property's value is wrong anyway: it is a removed
Property's, possibly of another kind, which keeps the Actor from loading (why `AddProperty` drops mismatched ones).

1. `withValueRenamed(oldName, newName)` drops a value under `newName` from every state holding one, whether or not it
   holds `oldName`, then renames `oldName` as now (its KDoc says so). It has no other caller. Every Actor holding a
   leftover is then changed, so `changeSceneStates` reports its state as it was.
2. `EditProperty.apply` keeps `replaced = context.changeSceneStates(…)`, filtered to the states that held `newName`
   (`Json.parseToJsonElement(state).jsonObject`), the only ones the rename back can't rebuild. When none did, the inverse
   stays the plain `EditProperty` back, so an ordinary rename's undo is unchanged. Otherwise, as `AddProperty.apply`
   does, it returns `CompositeCommand(listOf(EditProperty back (isRestoring = true)) + one SetActorsState(isRestoring =
   true) per Scene)`, the states restored after the rename back so they win; its redo (the composite's inverse) sets the
   states as the rename back left them, then renames forward again, dropping the leftovers again.

Mention the case in the roadmap item when it lands, so the matrix covers it.

### Tests

`EditPropertyTest.renamingOntoALeftoverValueIsUndoneWithTheLeftoverBack` (an Actor holding both values: after the
rename it holds the renamed value only; after Undo both, as before), `anActorHoldingOnlyTheLeftoverGetsItBackOnUndo`
(after the rename it holds neither, after Undo the leftover under its name and nothing under the old one), and
`aRenameWithoutLeftoversIsUndoneByTheRenameBackAlone` (the inverse is a plain `EditProperty`).

## C3: The undo history is held to a byte budget as well as to 200 steps

**Challenged:** amended — the sprite editor's redo side (`SaveSprite`'s unpacked frames) and the other inputs holding
file bytes are counted; the redoable steps play no part in `record`.
**Kind:** performance  ·  **Severity:** medium
**Files:** `commands/…/commands/CommandExecutor.kt`, `commands/…/commands/WriteCommand.kt`, `commands/…/commands/Invocation.kt`,
`commands/…/commands/ReplaceFiles.kt`, `commands/…/commands/ReplaceScenes.kt`, `commands/…/commands/CompositeCommand.kt`,
`commands/…/commands/resources/SaveSprite.kt`, `commands/…/commands/RemoveCreatedFile.kt`, `commands/…/commands/screenplay/KeepPageImages.kt`,
`commands/…/commands/screenplay/RestoreMarkdown.kt`, `commands/src/test/…/commands/CommandExecutorTest.kt`, `commands/…/commands/CLAUDE.md`

### Problem

`CommandExecutor.record` keeps `(undoable + entry).takeLast(HISTORY_SIZE)` with `HISTORY_SIZE = 200`, whatever the steps
hold. Steps holding whole files: every sprite change through `editSpriteImage` (each `draw_pixels`, `edit_sprite`, and
each save of the sprite editor) keeps the whole previous PNG in a `ReplaceFiles` inverse, and its redo the new one;
`ReplaceScenes` keeps whole Scene texts, `RestoreMarkdown` whole pages. The redo side holds the step's own input: small
for a tool (`draw_pixels`' pixels), but the sprite editor's `SaveSprite` keeps every frame unpacked
(`SaveSprite.Input.frames`, four bytes a pixel, up to 4096 × 4096), larger than the PNG. `RemoveCreatedFile` and
`KeepPageImages` keep file bytes in their inputs too. On a large sprite sheet or Scene, 200 steps reach hundreds of
megabytes. (The sprite editor's strokes themselves are local until saved, so it is one step per save, not per stroke.)
Type definitions are shared with the model and cost little.

### Fix

`WriteCommand` gains `fun retainedBytes(input: I): Long = 0`; `ReplaceFiles` sums its byte arrays, `ReplaceScenes` and
`RestoreMarkdown` their texts (`length * 2L`), `SaveSprite` its frames' pixels times four, `RemoveCreatedFile` and
`KeepPageImages` their bytes, `CompositeCommand` its parts; `Invocation.retainedBytes` and
`HistoryEntry.retainedBytes` (revert plus reapply, computed once per entry) add them up. `record` then drops the oldest
undoable steps while they exceed `HISTORY_BYTES = 64 MiB`, always keeping the newest (`record` starts a new history
without redoable steps, so only the undoable count there). A merged entry is counted from its merged revert. Note the
budget in `commands/CLAUDE.md`, with the rule that a command whose input holds file contents counts them.

### Tests

`CommandExecutorTest.theHistoryDropsItsOldestStepsBeyondItsByteBudget` (sprite edits with a large image through
`edit_sprite` and through `SaveSprite`, `HISTORY_BYTES` set by tests through an internal property, since a public
constructor can't take an internal parameter) and `theNewestStepIsKeptHoweverLarge`.

## A5: A resumed conversation hears the project's digest as it is now

**Challenged:** amended — `withProject` is reached through `Assistant`'s `systemPrompt: (String?) -> String?`, so the
resumed wording needs that lambda to take the flag, which the two test lambdas building an `Assistant` must follow; the
first-prompt fallback of agents without a `_meta` system prompt is unaffected and said so.
**Kind:** bug  ·  **Severity:** medium
**Files:** `ai/…/ai/assistant/Assistant.kt`, `ai/…/ai/assistant/AssistantController.kt`, `ai/…/ai/assistant/AssistantSystemPrompt.kt`,
`ai/src/test/…/ai/assistant/AssistantTest.kt`, `ai/src/test/…/ai/assistant/AssistantControllerTest.kt`,
`ai/src/test/…/ai/assistant/ClaudeAgentLiveTest.kt`, `ai/src/test/…/ai/assistant/ClaudeAgentTest.kt`

### Problem

`Assistant.resumeConversation` builds its system prompt with `systemPrompt(null)`:

```kotlin
val prompt = listOfNotNull(systemPrompt(null), rules).joinToString("\n\n").ifEmpty { null }
```

The system prompt isn't part of a conversation's history: the agent's process builds it again from the `_meta` of
`session/load`. So a conversation continued from an earlier run, or reopened in this one, knows nothing of the project but
what its old messages say, while new ones get `openProject.digest()`. `AssistantChat.connect` also starts `seenRevision` at
the current revision, so changes made since its last turn aren't summarized either; a fresh digest covers that.

### Fix

`resumeConversation` takes `projectContext: String?` like `newConversation`, and `AssistantController.resume` passes
`openProject.digest()` (no last-conversation note: the conversation has its own history). `AssistantSystemPrompt.withProject`
takes `isResumed: Boolean = false` and then says "The project as it is now, as this conversation goes on from an earlier
time" instead of "as it was when this conversation started". `Assistant`'s `systemPrompt` becomes
`(projectContext: String?, isResumed: Boolean) -> String?`, called with `false` by `newConversation` and `true` by
`resumeConversation`; `AppGraph` and `LiveSession` pass `AssistantSystemPrompt::withProject` unchanged (a reference to
a function with a defaulted parameter fits either shape), while `ClaudeAgentLiveTest`'s `{ AssistantSystemPrompt.text }`
and `AssistantTest`'s `{ projectContext -> … }` take the second parameter. On resume only the `_meta` reaches the agent
(`openingOf(…).meta`): an agent that takes the system prompt as its first prompt's lead text has it in its history
already and gets nothing new, as today. `seenRevision` stays as it is.

### Tests

`AssistantTest.aResumedConversationHearsTheDigestAsItIsNow` (the `_meta` of `loadedSessionParameters` holds the digest;
update `anAgentAdvertisingAnAppendedSystemPromptGetsItWithItsFileToolsOffThroughEveryConversationsMeta`, whose expectation
changes), an `AssistantControllerTest` case that `resume` passes the digest, and a `ClaudeAgentTest` case for the
resumed wording of `withProject`.

## A7: An agent that never answers `initialize` fails after a while, and closing the agent stops it while it starts

**Challenged:** amended — a process stopped by `close()` ends `connect` through its `info == null` path, which throws
`AgentStartException` and sets `Failed` before `connected()` ever checks `isClosed`, so that path checks it itself; a
`close()` between the launch and storing the channel is caught as `connected()` catches one for `connection`; the timeout
wraps the `select` alone, inside the `try`, with an outcome that tells it from an exit; a prompt's restart maps the
timeout too.
**Kind:** bug  ·  **Severity:** medium
**Files:** `ai/…/ai/assistant/AcpAgent.kt`, `ai/…/ai/assistant/AgentStartException.kt`, `ai/…/ai/assistant/FailureReason.kt`,
`ai/…/ai/assistant/AssistantChat.kt`, `src/main/kotlin/…/ui/assistant/AssistantTranscriptList.kt`, `src/main/composeResources/values/strings.xml`,
`ai/src/test/…/ai/assistant/AcpAgentTest.kt`, `ai/src/testFixtures/…/ai/assistant/FakeAgent.kt`

### Problem

`AcpAgent.connect` waits for `initialize` or the process's exit with no time limit:

```kotlin
select<AgentInfo?> {
    initializing.onAwait { it }
    exit.onAwait { null }
}
```

and `connection` is set only after `connect` returns, so `close()` (quitting, or `AssistantHost.replace` with a new agent)
finds no connection and leaves the starting process running; `connected()` then holds the lifecycle lock until it ends,
so every conversation of that agent waits too. Closing the chat does cancel the caller, which shuts the process down, but
nothing else does, and the chat shows Starting for as long as the agent hangs.

### Fix

1. Keep the starting channel in `@Volatile private var starting: AgentChannel?`, set right after `launcher.launch` and
   cleared when `connect` returns or fails; `close()` stops it too (`channel.stop()`, as for `connection`). Stored
   before checking, as `connected()` does for `connection`: right after setting it, `connect` stops it and throws
   `AgentClosedException` if `isClosed`, so a `close()` that ran between the launch and the store isn't missed. The
   stopped process ends the `select` through `exit`, which today leads to `info == null`, `AgentState.Failed`, and an
   `AgentStartException`, before `connected()`'s own `isClosed` check is reached; so that path checks `isClosed` first
   and, when set, shuts down and throws `AgentClosedException`, leaving the state `Stopped` as `close()` set it.
2. Add `initializeTimeout: Duration = INITIALIZE_TIMEOUT` to the constructor (3 minutes, since `npx` agents download
   themselves before answering). Inside the existing `try`, the `select` alone runs in `withTimeoutOrNull` and returns a
   private outcome (answered with the info, exited, or null for timed out), so the timeout's own cancellation never
   reaches the `catch (CancellationException)` that shuts the connection scope down (after which `exit.await()` would
   throw). On timeout, shut down as for `info == null` (the `EXIT_WAIT` for `exit` then finds it still running, and
   `shutDown` stops it) and throw `AgentStartException(exitCode = null, errorOutput, isTimedOut = true)`.
3. `AssistantChat.connect` maps `isTimedOut` to a new `FailureReason.AGENT_NOT_ANSWERING`, shown with
   `assistant_failure_agent_not_answering` ("The agent didn't answer when it started. Try again, or choose another agent.")
   beside `AGENT_NOT_STARTED`'s mapping in `AssistantTranscriptList`, and the prompt's `catch (AgentStartException)`
   (a restart after a crash) records the same reason in the transcript. Retry already restarts a failed chat.

### Tests

`AcpAgentTest.anAgentThatNeverAnswersInitializeFailsAfterTheTimeout` (a `FakeAgent` option that never answers
`initialize`, a short timeout; the channel is stopped and the state is `Failed`) and
`closingWhileStartingStopsTheProcess` (the launcher's channel is stopped, the call throws `AgentClosedException`, and
the state stays `Stopped`); an `AssistantChatTest` case for the failure reason.

## A12: Turn tracking walks and checks the project as rarely as it can, and keeps a bounded number of turns undoable

**Challenged:** amended — joined to I5's release instead of a `heldCheckpoints()` I5 never uses; a checkpoint shared by
two holders (`lastChecked` and a turn's `before`, the look shared by `newPageMistakes` and `end`) is never released
under the one that still needs its content.
**Kind:** performance  ·  **Severity:** medium
**Files:** `commands/…/commands/AssistantTurns.kt`, `ai/…/ai/assistant/AssistantChat.kt`, `ai/…/ai/assistant/OpenProjectAccess.kt`,
`commands/src/test/…/commands/TurnUndoTest.kt`, `ai/src/test/…/ai/assistant/AssistantChatTest.kt`, `ai/…/ai/assistant/CLAUDE.md`

### Problem

Each turn walks the project three times (`checkpoint()` in `begin`, in `newPageMistakes`, and in `end`) and runs the
whole health check twice (`mistakes()` in `begin` and in `newFileMistakes`: `rescanFiles`, `reloadTypes`, and every
type's mistakes), each under the change lock, so the user's edits wait, and `begin` delays the prompt being sent:

```kotlin
public suspend fun begin(conversationId: String, revision: Int) {
    val before = checkpoint() ?: return
    …
    turn.mistakes = mistakes()
}
```

And turns are forgotten only when kept, undone, or their conversation ends (`3a5ad25a7`), so a long conversation in
which the user never presses Keep or Undo holds every turn's checkpoints (a map of every project file's hash, twice per
turn), each still offered for Undo.

### Fix

1. Remember the last health check with the checkpoint it was made at (`lastChecked: Pair<FileCheckpoint, List<ProjectMistake>>`,
   set by `newFileMistakes` and `begin`). `begin` reuses its list when `lastChecked.first.changesUntil(before)` is empty
   (consecutive turns with nothing changed between, the common case) and checks again only otherwise. `lastChecked` only
   compares, so once I5 lands it keeps a comparison-only copy (`forComparing()`), never the turn's `before` itself, which
   releasing it would otherwise free while the turn still needs it for Undo.
2. `newMistakes` takes one checkpoint, kept on the `Turn` (`lastLook`), and hands it to both `newPageMistakes` and `end`
   when `end` follows with no change in between (`ownWrites.generation` and `changeLog.revision` as they were, and no
   further prompt sent for mistakes, which `trackingTurn` decides: `end` follows at once when the mistakes are empty);
   otherwise `end` takes its own and releases `lastLook` (I5). A `lastLook` that becomes the turn's `after` is not released
   then, since `pageBefore` reads content from `after`.
3. Keep at most `UNDOABLE_TURNS = 20` turns per conversation: when a turn ends beyond that, the oldest is forgotten and
   reported, so `AssistantChat` marks its `TurnReview` `NOT_UNDONE` (whose card already says its changes stay).
   `AssistantTurns.end` returns the forgotten revisions; `OpenProjectAccess.endTurn` passes them on. A forgotten turn's
   checkpoints are released as `keep` releases them (I5, `generated-code-and-store.md`); other turns' `overlapping` sets
   still reach it, but only for its `editedPaths`, which they need, never for its checkpoints.
4. While here: `turns` is a plain `HashMap`; it is only used from the chat's scope today, so leave it, but say so in its
   KDoc.

### Tests

`TurnUndoTest.aTurnBeginsWithoutCheckingWhenNothingChangedSinceTheLastCheck` (a counting `projectMistakes` seam, or the
reload count of the fake block types), `onlyTheNewestTurnsOfAConversationStayUndoable`,
`aTurnEndingRightAfterItsMistakesWereCheckedWalksTheProjectOnce`, and, once I5 is in,
`keepingTheTurnAfterTheLastCheckStillLetsTheNextTurnBeUndone`;
`AssistantChatTest.aForgottenTurnIsNoLongerOffered`.

## A10: An outside MCP client working in another folder is told which project Creator has open, instead of changing it

**Challenged:** sound
**Kind:** bug  ·  **Severity:** medium
**Files:** `ai/…/mcp/McpToolServer.kt`, `ai/src/test/…/mcp/McpToolServerTest.kt`, `ai/…/mcp/CLAUDE.md`

### Problem

`McpToolServer.runTool` runs every call on whatever project is open (`executor()?.call(…)`). Claude Code started in
`~/Projects/a` while Creator has `~/Projects/b` open edits `a`'s files with its own tools and `b` through Creator's
(`check_project`, `start_game`, renames), with nothing telling it so.

### Fix

For outside clients only (`conversationId == null`; in-app conversations are opened in the open project's folder):
before running a tool, if the session's client advertised `roots` (`server.sessions[sessionId]?.clientCapabilities?.roots`),
ask for them (`ServerSession.listRoots()`, in kotlin-sdk-server 0.16.0, with a 5 s timeout) once per session and open
project, cached until the client sends `notifications/roots/list_changed`. When no `file:` root contains the project's
canonical folder or lies inside it, return an `isError` result: "Kubriko Creator has the project at <path> open, not this
client's folder (<roots>). Open that project in Kubriko Creator, or work in its folder." A client without roots, or one
whose roots can't be listed in time, goes on as today. First confirm in a test that a server request reaches the client
during a call over this streamable HTTP transport; if it doesn't, list roots right after `initialized` instead.

### Tests

`McpToolServerTest` with the SDK's `Client` and real localhost: `aClientInAnotherFolderIsToldWhichProjectIsOpen`,
`aClientInsideTheProjectWorks`, `aClientWithoutRootsWorksOnTheOpenProject`.

## C9: Discarding files' changes drops only the undo steps that touch them

**Challenged:** amended — steps name targets with Event and Block indexes or Actor IDs, so they are matched by the
normalized targets their `contentHashes` keep, not by equality; `targetOf` goes to a file of its own, since C1 may
delete `TurnFiles.kt`; `CompositeCommand` merges the paths; the pruning lives outside `CommandExecutor.kt`, which
C1, A1, and C3 also grow.
**Kind:** UX  ·  **Severity:** low
**Files:** `commands/…/commands/git/DiscardChanges.kt`, `commands/…/commands/Applied.kt`, `commands/…/commands/CommandExecutor.kt`,
`commands/…/commands/CompositeCommand.kt`, `commands/…/commands/HistoryPruning.kt` (new), `commands/…/commands/PathTargets.kt` (new),
`commands/…/commands/AssistantTurns.kt` (`targetOf`), `commands/src/test/…/commands/git/DiscardChangesTest.kt`, `commands/…/commands/CLAUDE.md`

### Problem

An empty list is refused now (`8a9b4bfd0`). Left: `DiscardChanges.apply` returns `isRewritingFiles = true`, and
`applyChange` then clears the whole history (`if (applied.isRewritingFiles) _history.value = CommandHistory()`), so
discarding one file loses the undo steps of every other file.

### Fix

`Applied` gains `rewrittenPaths: Set<String>?` (null: everything, as today for `SetTarget`, `UpgradeProject`, and
`ConvertToCode`); `isRewritingFiles` stays the switch, and `CompositeCommand` merges its parts' paths (a union, null if
any part's is null). `DiscardChanges` sets it to its paths. `applyChange` then drops, from undoable and redoable, the
steps that touch a target of those paths, and, as `withoutNewestAndItsTargets` does, every step touching what a dropped
one touches (walking each list from its newest end). Matching is by normalized target, since steps name theirs with
Event and Block indexes (`BlockType(name, eventIndex)`) or Actor IDs (`Scene(name, actorIds)`): a step touches a path's
target when its `contentHashes` keys (already `BlockType(name)`, `Scene(name)`, `Page`, `Document`, `CustomEvent`) hold
it, or, for targets that aren't hashed, when `revert.targets(context) + reapply.targets(context)` hold the same
`CommandTarget.File`, or `CommandTarget.Project` (which may have written anything: `ReplaceFiles`, `SaveSprite`), so
every Project step goes with any discard. The pruning is a function of its own in `HistoryPruning.kt` beside
`withoutNewestAndItsTargets`'s rule, so `CommandExecutor.kt` (499 lines, at its limit since W1, which C1, A1, and C3 also grow) gains only the
call. Paths become targets through `targetOf`, moved out of `AssistantTurns` into a new `PathTargets.kt` as
`CommandContext.targetOfPath` (not `TurnFiles.kt`, which C1 may delete). A discarded file that no step names (generated
code, Kotlin) drops nothing.

### Tests

`DiscardChangesTest.discardingAFileKeepsTheStepsOfOtherFiles`, `stepsSharingADroppedStepsTargetsAreDroppedToo`, and
`aStepNamingAnEventOfTheDiscardedTypeIsDropped` (a step targeting `BlockType(name, eventIndex = 0)` and one targeting
`Scene(name, actorIds)` are dropped by discarding that type's and that Scene's files).

## A11: The in-app assistant's tools can't be shadowed by the user's own `kubriko-creator` server

**Challenged:** amended — AI connections write the same name into Codex's configuration (`AiClient.CODEX`) and the
config-file clients' (`AiClientsController`), and `ConversationToolServer` is shared by every in-app agent, so the
rename (when taken) applies to all of them, Codex's precedence, which no live test here can settle, is written down as
unsettled, and so is an agent that would then see the user's copy beside it; the second name's pattern and the hiding
are tested.
**Kind:** bug  ·  **Severity:** low
**Files:** `ai/…/ai/assistant/ConversationToolServer.kt`, `ai/…/ai/assistant/ClaudeAgentOptions.kt`, `ai/…/ai/assistant/CreatorToolName.kt`,
`ai/src/test/…/ai/assistant/LiveSession.kt` and `ClaudeAgentLiveTest.kt`, `ai/src/test/…/ai/assistant/CreatorToolNameTest.kt`,
`ai/…/ai/assistant/CLAUDE.md`

### Problem

Connecting Claude Code in AI connections runs `claude mcp add --scope user … kubriko-creator <outside url>`
(`ai/…/mcp/clients/AiClient.kt`), and the in-app Claude Agent loads the user's settings (`settingSources: ["user", "project",
"local"]` in `@agentclientprotocol/claude-agent-acp` 0.99.0) while getting its own server under the same name
(`ConversationToolServer.of`). The adapter puts the session's servers last in `options.mcpServers`, but which of the two
Claude Code itself keeps is unverified. If the user's wins, the conversation's calls carry no `AiStepOrigin`, so its
turns can't tell its changes apart and Undo misses them, and they fail while the outside server is off.

### Fix

1. Settle it with the opt-in real-agent test: a scratch config folder with a user-scope `kubriko-creator` pointing to a
   decoy, then a conversation whose tool call must arrive on the conversation's address. Creator's AI connections write
   `kubriko-creator` into Codex's `~/.codex/config.toml` too, and every in-app agent gets its server from the shared
   `ConversationToolServer`, but there is no Codex live test here, so Codex's precedence stays unsettled.
2. If the conversation's server wins, write that into `ai/assistant/CLAUDE.md`, with Codex's case as unsettled, and stop.
3. If not: name the in-app server `kubriko-creator-chat` for every agent (`ConversationToolServer`,
   `CreatorToolName`'s pattern accepting both names, so tool titles and `PermissionHandler.allowingCreatorTools` keep
   recognizing either; `ClaudeAgentOptions.allowedTools`), and add `disallowedTools: ["mcp__kubriko-creator"]` to Claude
   Agent's `_meta.claudeCode.options`, so the user's copy isn't offered twice. The outside server's own name, which AI
   connections register and look for (`AiClient`, `AiClientsController`), stays `kubriko-creator`. An agent with no way
   to hide the user's copy (Codex, unless its live test finds one) then sees both, and a call to the outside copy
   carries no origin, so its turn's Undo misses it: `ai/assistant/CLAUDE.md` says so beside the Undo rule.

### Tests

The live test of step 1 (skipped without its switch, as the others there; with step 3 taken, it also asserts no
`mcp__kubriko-creator__` tool is offered); `CreatorToolNameTest` for both names, including that
`kubriko-creator-chat_read_console` isn't read as the outside server's, if step 3 is taken.

## C12: Putting several types back is one model update

**Challenged:** amended — `EditProperty` has no `put` loop: each change after the first reads the types the earlier
ones put, so batching it unchanged would compute later changes from stale definitions and lose earlier ones; it now
reads through what it has changed. `put` delegates to `putAll` so `BlockTypesController.kt` (484 lines) barely grows;
a name given twice keeps its last definition.
**Kind:** performance  ·  **Severity:** low
**Files:** `core/…/actors/store/BlockTypes.kt`, `core/…/actors/store/BlockTypesController.kt`, `commands/…/commands/ReplaceTypes.kt`,
`commands/…/commands/actorTypes/EditProperty.kt`, `commands/…/commands/actorTypes/SetCarriedActor.kt`,
`commands/…/commands/actorTypes/FollowKotlinWords.kt`, `core/src/test/…/actors/store/BlockTypesControllerTest.kt`, the shared fake of `BlockTypes` in core's test fixtures

### Problem

`ReplaceTypes.apply` calls `put` per definition, and each `BlockTypesController.put` runs `setTypes`: a filter, a sort
of every type, two `filterIsInstance`, the folders, and four `StateFlow` emissions. Replacing k of n types costs k sorts of n
on the main thread, and the intermediate states are observable.

### Fix

`BlockTypes.putAll(definitions: Collection<BlockTypeDefinition>)` with the default `definitions.forEach(::put)`;
`BlockTypesController` overrides it with one `setTypes`, the folders noted once, one `queue(PendingWrite.Save(…))` per
definition, and the project's custom Blocks (`ProjectCustomBlocks.TYPE_NAME`, which `ReplaceTypes` may hold) split off to
`putProjectBlocks` as `put` does; a name given twice keeps its last definition (`associateBy`). The controller's `put`
becomes `putAll(listOf(definition))`, so the file (484 of 500 lines, which C1 and M5 also touch) grows by a few lines
only; M4 moves `reportFailure` out, and whichever lands later rechecks the count.

Callers:
- `ReplaceTypes`, `SetCarriedActor`, and `FollowKotlinWords` put lists computed before any put: swap the loop for
  `putAll`.
- `EditProperty.apply` puts through its local `put(type, changed)`, and each later change reads the store again
  (`renameInDescendants`' `requireActorType`, `typesWithProject()`), seeing what earlier puts changed: the edited type
  itself comes back through `typesWithProject()` already holding its replaced Property. So `put` collects into a
  `LinkedHashMap` of changed types instead, every change is made on `changed[name] ?: type`, and one `putAll` runs before
  `changeSceneStates` (its failure path puts `previousTypes` back with one `putAll` too). The inherited-Property branch
  keeps its single `put`. C4 changes the same function's Scene step and inverse; either lands first.

### Tests

`BlockTypesControllerTest.puttingSeveralTypesUpdatesTheTypesOnce` (an undispatched collector counts one emission),
`puttingSeveralTypesWritesEachOfThem`, and `aNameGivenTwiceKeepsItsLastDefinition`; the existing `EditProperty` rename
tests (`PropertyCommandsTest`, `FamilyPropertyCommandsTest`, `RenamingFollowsReferencesTest`) stay green, which is what
catches a change computed from a stale type.

## A15: Saved conversations follow a project reached by another path, and the list stops growing for good

**Challenged:** amended — the key is worked out inside `save`, on the IO dispatcher, since `canonicalFile` reads the
disk and `AssistantController` builds the conversation on the main thread; entries under another spelling aren't looked
for (a canonicalization per saved entry per read); a conversation is created and resumed in the key's folder, so an
agent that keeps sessions by working directory finds it; `hasAny` stays as it is.
**Kind:** bug  ·  **Severity:** low
**Files:** `ai/…/ai/assistant/SavedConversationStore.kt`, `ai/…/ai/assistant/SavedConversation.kt`,
`ai/…/ai/assistant/AssistantController.kt`, `ai/src/test/…/ai/assistant/SavedConversationStoreTest.kt`,
`ai/src/test/…/ai/assistant/AssistantControllerTest.kt`, `ai/…/ai/assistant/CLAUDE.md`, and for the setting
`ai/…/ai/assistant/AssistantStorage.kt`, `src/main/kotlin/…/AppGraph.kt`, `src/main/kotlin/…/settings/CreatorSettings.kt`,
`src/main/kotlin/…/settings/CreatorSettingsStore.kt`, `src/main/kotlin/…/settings/CreatorSettingsController.kt`,
`src/main/kotlin/…/ui/settings/CreatorSettingsDialog.kt`, `src/main/kotlin/…/ui/AppContent.kt` (where the dialog is called), `src/main/composeResources/values/strings.xml`,
`src/test/…/settings/CreatorSettingsStoreTest.kt`, `src/test/…/settings/CreatorSettingsControllerTest.kt`,
`src/test/…/ui/settings/CreatorSettingsAiPagesTest.kt`, `src/test/…/ui/AiFeaturesOffTest.kt`

### Problem

`AssistantController.openChat` saves a conversation under `directory.absolutePath`, and `SavedConversationStore.of`,
`search`, and `remove` compare `SavedConversation.project` with `project.absolutePath`. The same project opened
through a symbolic link, a path with `..`, or (on macOS and Windows) other capital letters has none of its
conversations. The store keeps the newest 20 per project path and never drops a path, so `conversations.json` and the
`conversations/` texts of projects deleted or moved long ago stay forever, and every `of`, `hasAny`, and `save` reads
and decodes all of them.

### What was learned

- `RecentProjectsStore` keys by `absoluteFile.normalize().path` and keeps projects whose folder is gone on purpose (a
  drive that isn't mounted), so forgetting conversations because their folder is missing would contradict it, and
  would lose a project's memory while its drive is unplugged.
- The agent's own session is created and loaded with `workingDirectory.absolutePath` (`AcpAgent`), and a session that
  can't be loaded is a `ConversationLostException`. An agent that keeps its sessions by working directory would
  therefore lose a conversation found through another path, unless it is resumed in the folder it was made in.
- `hasAny(agentId)` (an agent "has worked before", which decides whether a conversation starts by itself) reads every
  project's conversations, so forgetting old ones can turn it false for an agent the user set up long ago.

### Fix

0. Check first, since the rest relies on both: that `canonicalFile` gives one spelling for a folder reached with other
   capital letters on macOS and Windows (the test below shows it; where it doesn't, the key folds case itself on those
   systems), and whether Claude Agent keeps its sessions by working directory (the opt-in real-agent test: a
   conversation made in a folder is loaded through a link to it). If it doesn't, step 4 is left out.
1. One key function in `SavedConversationStore` (`keyOf(project: File)`: the canonical path, falling back to
   `absoluteFile.normalize().path` when `canonicalFile` throws), used by `of`, `search`, and `remove`. `save` takes the
   project's folder and sets `SavedConversation.project` to its key itself, so the key is only ever worked out on the
   IO dispatcher (`AssistantController` builds the conversation on the main thread). Entries saved under another
   spelling are not looked for: they belong to projects opened through a link before this, and step 2 forgets them in
   time. No version field.
2. Forgetting: in `save`, after the per-project limit, keep the conversations of the most recently used project keys,
   as many as the user's setting says (50 by default), by each key's newest `updatedAt`, and forget the rest, texts
   included (`texts.delete`). By recency, never by whether the folder exists. The store reads the number at every
   save, from a `projectsKept: () -> Int` constructor parameter (default `{ DEFAULT_PROJECTS_KEPT }`, a public
   constant of 50 in its companion), and never keeps fewer than one, whatever it is given, so the conversation
   being saved is never the one forgotten.
5. **The setting.** The number is one of Creator's settings, so the user can keep more or fewer:
   - `CreatorSettings.conversationProjectsKept: Int` (`@SerialName("conversationProjectsKept")`, default
     `SavedConversationStore.DEFAULT_PROJECTS_KEPT`, which the app may read: it depends on `:creator:ai`, never the
     reverse), offered as `CreatorSettings.conversationProjectLimits = listOf(10, 25, 50, 100, 200)`, as the AI follow
     delays and the Scene grid sizes are. `CreatorSettingsStore.closestConversationProjectLimit` snaps a saved value
     that isn't offered (a zero or a negative one included) to the closest that is, in `normalized()` (which `load()` and the
     saves use) beside the other three, and `CreatorSettingsController.setConversationProjectsKept` snaps what it is given the same way.
   - The bounds: at least 10, so a user moving between a handful of projects never loses one's conversations to the
     others, and never zero, which would forget the project open now (turning AI features off is how to keep none);
     at most 200, since each project keeps up to 20 conversations and every `of`, `hasAny`, and `save` decodes them
     all, so 200 bounds `conversations.json` to about 4,000 entries.
   - Shown on Creator settings' AI page (`AiPage` in `ui/settings/CreatorSettingsDialog.kt`, beside the follow delay
     and Keep and Undo, the other assistant settings `CreatorSettings` holds; the Assistant page shows only the AI
     module's agent choices) as a `SettingsRow` holding the page's `SegmentedChoice` of the five numbers, enabled while
     AI features are on, as the rows above it. `CreatorSettingsDialog` gains `onConversationProjectsKeptChange`, wired
     in `ui/AppContent.kt` beside the dialog's other callbacks. Strings: `settings_conversation_projects`
     ("Projects whose conversations are kept") and `settings_conversation_projects_description` ("Conversations are
     kept for this many of the projects you used last, 20 each. Those of projects used longer ago are forgotten, their
     messages too, the next time a conversation is saved."). Lowering it forgets nothing at once: the next `save` keeps that many, which the
     description says, so nothing is forgotten without a word.
   - How it reaches the store: `AssistantStorage.default` takes `projectsKept: () -> Int` and hands it to
     `SavedConversationStore.default`, and `AppGraph.assistantController` passes
     `{ creatorSettings.settings.value.conversationProjectsKept }`. The `ai` module sees only a function, never the
     app's settings, so `PackageLayeringTest`'s layers hold.
3. `hasAny` stays as it is: an agent whose every conversation was forgotten is treated as one not set up, so its first
   conversation starts when the panel asks for one rather than by itself (`startIfSetUp`). The package's `CLAUDE.md`
   says so.
4. A conversation is created and resumed in the key's folder (`File(keyOf(directory))`, worked out on the IO
   dispatcher, handed to `newConversation` and `resumeConversation`), so an agent that keeps its sessions by working
   directory finds the session whichever way the project was opened.

### Tests

`SavedConversationStoreTest`: `aProjectOpenedThroughALinkHasItsConversations` (skipped with `Assume` where links can't
be made), `aProjectOpenedWithOtherCapitalLettersHasItsConversations` (skipped with `Assume` unless the folder exists
under its upper-cased path), `theLeastRecentlyUsedProjectsAreForgottenWithTheirTexts`, and
`aProjectWhoseFolderIsGoneKeepsItsConversations`, `loweringTheLimitForgetsAtTheNextSave` (nothing is deleted until a
save, then the oldest projects' entries and texts are), and `aLimitBelowOneStillKeepsTheProjectSaved`.
`AssistantControllerTest`: a conversation saved through one path is resumed through a link with the same working
directory. `CreatorSettingsStoreTest`: the setting survives a save and a load, a missing one reads 50, and one that
isn't offered (0, 37, 10,000) reads as the closest offered. `CreatorSettingsControllerTest`: setting it snaps and
saves it. `CreatorSettingsAiPagesTest`: picking a number on the AI page sends it; the `creator-settings-ai` snapshot
(`AiFeaturesOffTest`) shows the new row, disabled, and is looked at.

## A16: A message streaming in costs what it adds, not the whole conversation, for every chunk

**Challenged:** amended — narrowed to the copies in `AssistantTranscript.kt`: the UI reads a throttled transcript, so
its passes run once per period, not per chunk, and `AssistantTranscript` is a public data class whose
`copy(items = …)` would let a structure carried beside `items` disagree with them.
**Kind:** performance  ·  **Severity:** low
**Files:** `ai/…/ai/assistant/AssistantTranscript.kt`, `ai/src/test/…/ai/assistant/AssistantTranscriptTest.kt`

### Problem
Every chunk an agent streams makes a new `AssistantTranscript` in `AssistantChat`'s `_transcript.update`:

```kotlin
private fun List<TranscriptItem>.appending(text: String, textOf: (TranscriptItem) -> String?, create: (String) -> TranscriptItem): List<TranscriptItem> {
    val previous = lastOrNull()?.let(textOf) ?: return this + create(text)
    return dropLast(1) + create(previous + text)
}
```

`dropLast(1) + …` copies the item list twice and `previous + text` the whole message so far, so a long answer in a
long conversation costs the conversation's length for each of its hundreds of chunks. A tool call's progress does the
same through `withToolCall` (`items.map { … }`), after `toolCall(id)` has scanned the list for it (twice for a
`ToolCallUpdate`: once in `withUpdate`, once in `withToolCall`).

The UI's own passes over the list (`TranscriptStructure.kt`: `transcriptKeysOf`, `toolCallsOf`, and `shownItemsOf`)
are not part of this: the panel reads a throttled transcript (`throttled(TRANSCRIPT_PERIOD)` in `AssistantPanel`), so
they run once per period, however many chunks arrived.

Not measured: no profile shows this on a real conversation, and the copies are of references.

### Fix
The local part only, in `AssistantTranscript.kt`: `appending` copies the list once (`ArrayList(this)` with its last
item replaced), and `withToolCall` takes the previous call its caller already looked up, so a `ToolCallUpdate` scans
the list once. The growing text stays a `String` per item (a rope would reach every reader of `text`).

Carrying the structure in the transcript (its tool calls, an index of them, and a revision that a growing text keeps)
waits for a benchmark (`src/test/…/benchmark`) that shows a long conversation's chunks costing a frame.
`AssistantTranscript` is a public data class built from `items` alone in tests and changed through
`copy(items = …)` in many places, any of which would let such fields disagree with `items`, so that design would first
make it a plain class; and the transcript's list derives from the items it shows, not from `items`, so a revision of
`items` would be keyed together with whether the turns' reviews are shown.

### Tests
`AssistantTranscriptTest` passes unchanged: `streamedChunksJoinUntilSomethingElseComesBetween` covers `appending`, and
`toolCallUpdatesChangeOnlyWhatTheyName` a call that keeps its title and kind.

## C13: A composite change tells a part that changed nothing from one that can't be undone

**Challenged:** amended — the mark is a field, not a bare result, since an unchanged part still returns `result` and
`details`; a composite whose every part is unchanged is itself unchanged (its inverse would have no parts); and
`stepHistory` keeps a step whose command found nothing to change, where it drops one without an inverse.
**Kind:** bug (latent)  ·  **Severity:** low
**Files:** `commands/…/commands/CompositeCommand.kt`, `commands/…/commands/Applied.kt`, `commands/…/commands/CommandExecutor.kt`,
`commands/…/commands/actorTypes/SetCustomBlockKotlinBody.kt`, `commands/…/commands/resources/SetSpriteSheet.kt`,
`commands/…/commands/actorTypes/SetCarriedActor.kt`, `commands/…/commands/screenplay/KeepPageImages.kt`,
`commands/…/commands/screenplay/UnlinkMentions.kt`, `commands/src/test/…/commands/CompositeCommandTest.kt`,
`commands/src/test/…/commands/CommandExecutorTest.kt`, `commands/…/commands/CLAUDE.md`

### Problem

`CompositeCommand.rollBack` names every part without an inverse as one that stays (`CHANGE_PARTLY_UNDONE`), and
`apply` gives the whole composite no inverse when any part has none (`null in inverses`). A part that succeeded
without changing anything can return `Applied(inverse = null)`: `SetCustomBlockKotlinBody` does when the custom Block
is already written that way, and `SetSpriteSheet` when the sprite had no file before and has none after. Such a part
would be reported as "couldn't be put back" on a rollback, and would leave a composite that did change something
without an undo step.

Nothing builds a composite with either command as a part today (both are only dispatched alone), so no user can
reach this yet; it is a trap for the next composite.

### What was learned

Skipping the parts with neither an inverse nor `isRewritingFiles` is wrong: `Commit`, `StartVersionControl`,
`DiscardChangesMadeByHand`, and `FollowKotlinWords` return exactly that after changing something for good, and must
still be named.

### Fix

Chosen: 2, since it also removes the undo steps that do nothing.

1. **A no-op is its own inverse**, as `SetCarriedActor`, `KeepPageImages`, and `UnlinkMentions` already do
   (`Invocation(SetCustomBlockKotlinBody, input)`, and for `SetSpriteSheet` the same input). Nothing changes in
   `CompositeCommand` or `Applied`. Its cost: dispatched alone, a no-op then records an undo step that does nothing,
   unless `CommandExecutor` drops a step whose hashes are the same before and after.
2. **`Applied` says so**: `isUnchanged: Boolean = false` beside `isRewritingFiles` (a field, since an unchanged part
   still returns `result` and `details`: `UnlinkMentions` reports an empty `unlinked`), with `inverse = null`.
   `CompositeCommand` leaves such a part out of the rollback and the inverse, and is itself unchanged when every part
   is (an empty inverse list would fail `Input`'s `require`). `CommandExecutor.applyChange` already records no step
   without an inverse; `stepHistory` moves the entry to the other list as it is when the step it applied was
   unchanged, where it now drops it. `SetCarriedActor`, `KeepPageImages`, and `UnlinkMentions` use it too, and lose
   their undo steps that do nothing. `CommandExecutor.kt` (499 lines, at its limit since W1, which C1, A1, C3, and C9 also grow) gains one
   branch in `stepHistory`; C9 adds `rewrittenPaths` to the same `Applied` and the same merge in `CompositeCommand`, so
   whichever lands second merges both.

### Tests
- `CompositeCommandTest`: a composite of a change, a part that changed nothing, and a part that fails is rejected for
  the failure, not as `CHANGE_PARTLY_UNDONE`; a composite of a change and a part that changed nothing has the
  change's inverse; a part without an inverse that isn't marked unchanged is still named; a composite whose every part
  changed nothing is unchanged and records no step.
- `CommandExecutorTest`: undoing a step whose command finds nothing to change keeps it redoable.

## Dropped after verification

None. Narrowed: A1's `add_resource.file` (no longer a tool), C3's "a PNG per stroke" (the sprite editor saves once), C9
(the empty list was fixed in `8a9b4bfd0`), and C4's `RenameTimer` and `RenameActorType` (left to the roadmap's matrix test).

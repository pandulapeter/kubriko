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
either order (both touch `EditProperty`: C12 only swaps its `put` loop). A1 and A12 hold checkpoints only to compare
them; whichever of them lands after I5 (`generated-code-and-store.md`) uses its `forComparing()` copies, and I5, if it
lands after them, converts their holders.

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
`scene-runtime/…/sceneRuntime/SceneEditingController.kt`, `workspace/…/workspace/WorkspaceController.kt` (Play and the Scene gate's wiring),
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

**Decision:** Recommended: gate running in Creator itself, for every agent, before `start_game` runs code changed by an
agent since the user last played or allowed a run, and have the open Scene wait for a click on Reload instead of loading
such code by itself. `build` stays ungated (it runs only the build scripts, which `UndoableEdits` already asks about),
which differs from the README's "before a run or a build"; the user may choose to gate it too. The alternative, per-tool
`allowedTools` and a `runsProjectCode` flag in `allowingCreatorTools`, depends on each agent asking, which an agent in an
auto-approve mode doesn't, so it isn't recommended.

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

### Tests

`RunApprovalsTest`: `nothingIsAskedBeforeAnyTurn`, `aRunAfterAnAgentChangedCodeIsAskedOnce`,
`theUsersOwnChangesAreNeverAskedAbout` (code regenerated after them included),
`aFileTheUserWroteAndTheAgentThenEditedIsAskedAbout`, `playingTheGameApprovesWhatChanged`, `aDeclinedRunIsRejected`,
`aCancelledRunTakesItsRequestAway`, `outsideClientsAreNeverAsked`, `aTurnThatChangedNothingNeedsNoApproval`,
`aCheckpointThatCantBeTakenAsks`. `AddPageImageTest`: `aToolCallCantCopyAnImageFromOutsideTheProject`,
`theUserCanAddOneFromAnywhere`. `SceneEditingControllerTest`: `aSceneWaitsForReloadAfterTheAssistantChangedCode`,
`aSceneOpenedWhileWaitingKeepsTheLoadedClasses`, `reloadWhileWaitingApprovesAndUpdatesWithoutACleanBuild`. A snapshot of
`RunApprovalCard` beside `QuestionCardTest`, and one of the waiting Scene header.

## C4: Renaming a Property onto a value left over in the Scenes is undone with that value back

**Kind:** bug  ·  **Severity:** medium
**Files:** `commands/…/commands/actorTypes/EditProperty.kt`, `commands/src/test/…/commands/actorTypes/EditPropertyTest.kt`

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

Do what `AddProperty.apply` already does: keep `replaced = context.changeSceneStates(…)`, and when it isn't empty return
the inverse `CompositeCommand(listOf(EditProperty back (isRestoring = true)) + one SetActorsState(isRestoring = true) per
Scene)`, the states restored after the rename back so they win. Mention the case in the roadmap item when it lands, so
the matrix covers it.

### Tests

`EditPropertyTest.renamingOntoALeftoverValueIsUndoneWithTheLeftoverBack` and
`anActorHoldingOnlyTheLeftoverGetsItBackOnUndo`.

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

**Kind:** bug  ·  **Severity:** medium
**Files:** `ai/…/ai/assistant/Assistant.kt`, `ai/…/ai/assistant/AssistantController.kt`, `ai/…/ai/assistant/AssistantSystemPrompt.kt`,
`ai/src/test/…/ai/assistant/AssistantTest.kt`, `ai/src/test/…/ai/assistant/AssistantControllerTest.kt`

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
takes `isResumed: Boolean` and then says "The project as it is now, as this conversation goes on from an earlier time"
instead of "as it was when this conversation started". `seenRevision` stays as it is.

### Tests

`AssistantTest.aResumedConversationHearsTheDigestAsItIsNow` (the `_meta` of `loadedSessionParameters` holds the digest;
update `anAgentAdvertisingAnAppendedSystemPromptGetsItWithItsFileToolsOffThroughEveryConversationsMeta`, whose expectation
changes) and an `AssistantControllerTest` case that `resume` passes the digest.

## A7: An agent that never answers `initialize` fails after a while, and closing the agent stops it while it starts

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
   cleared when `connect` returns or fails; `close()` stops it too (`channel.stop()`, as for `connection`). The stopped
   process ends the `select` through `exit`, and `connected()` already throws `AgentClosedException` once `isClosed`.
2. Add `initializeTimeout: Duration = INITIALIZE_TIMEOUT` to the constructor (3 minutes, since `npx` agents download
   themselves before answering) and wrap the `select` in `withTimeoutOrNull`; on timeout, shut down as for `info == null`
   and throw `AgentStartException(exitCode = null, errorOutput, isTimedOut = true)`.
3. `AssistantChat.connect` maps `isTimedOut` to a new `FailureReason.AGENT_NOT_ANSWERING`, shown with
   `assistant_failure_agent_not_answering` ("The agent didn't answer when it started. Try again, or choose another agent.")
   beside `AGENT_NOT_STARTED`'s mapping. Retry already restarts a failed chat.

### Tests

`AcpAgentTest.anAgentThatNeverAnswersInitializeFailsAfterTheTimeout` (a `FakeAgent` option that never answers
`initialize`, a short timeout) and `closingWhileStartingStopsTheProcess` (the launcher's channel is stopped, the call
throws `AgentClosedException`); an `AssistantChatTest` case for the failure reason.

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

**Kind:** UX  ·  **Severity:** low
**Files:** `commands/…/commands/git/DiscardChanges.kt`, `commands/…/commands/Applied.kt`, `commands/…/commands/CommandExecutor.kt`,
`commands/…/commands/AssistantTurns.kt` (`targetOf`), `commands/src/test/…/commands/git/DiscardChangesTest.kt`, `commands/…/commands/CLAUDE.md`

### Problem

An empty list is refused now (`8a9b4bfd0`). Left: `DiscardChanges.apply` returns `isRewritingFiles = true`, and
`applyChange` then clears the whole history (`if (applied.isRewritingFiles) _history.value = CommandHistory()`), so
discarding one file loses the undo steps of every other file.

### Fix

`Applied` gains `rewrittenPaths: Set<String>?` (null: everything, as today for `SetTarget`, `UpgradeProject`, and
`ConvertToCode`). `DiscardChanges` sets it to its paths. `applyChange` then drops, from undoable and redoable, the steps
whose `revert` or `reapply` targets include a target of those paths, or `CommandTarget.Project` (which may have written
anything), and, as `withoutNewestAndItsTargets` does, every step touching what a dropped one touches. Paths become targets
through `targetOf`, moved out of `AssistantTurns` into `TurnFiles.kt` as `CommandContext.targetOfPath`. A discarded file
that no step names (generated code, Kotlin) drops nothing.

### Tests

`DiscardChangesTest.discardingAFileKeepsTheStepsOfOtherFiles` and `stepsSharingADroppedStepsTargetsAreDroppedToo`.

## A11: The in-app assistant's tools can't be shadowed by the user's own `kubriko-creator` server

**Kind:** bug  ·  **Severity:** low
**Files:** `ai/…/ai/assistant/ConversationToolServer.kt`, `ai/…/ai/assistant/ClaudeAgentOptions.kt`, `ai/…/ai/assistant/CreatorToolName.kt`,
`ai/src/test/…/ai/assistant/LiveSession.kt` and the live test beside it, `ai/…/ai/assistant/CLAUDE.md`

### Problem

Connecting Claude Code in AI connections runs `claude mcp add --scope user … kubriko-creator <outside url>`
(`ai/…/mcp/clients/AiClient.kt`), and the in-app Claude Agent loads the user's settings (`settingSources: ["user", "project",
"local"]` in `@agentclientprotocol/claude-agent-acp` 0.99.0) while getting its own server under the same name
(`ConversationToolServer.of`). The adapter puts the session's servers last in `options.mcpServers`, but which of the two
Claude Code itself keeps is unverified. If the user's wins, the conversation's calls carry no `AiStepOrigin`, so its
turns can't tell its changes apart and Undo misses them, and they fail while the outside server is off.

### Fix

1. Settle it with the opt-in real-agent test: a scratch config folder with a user-scope `kubriko-creator` pointing to a
   decoy, then a conversation whose tool call must arrive on the conversation's address.
2. If the conversation's server wins, write that into `ai/assistant/CLAUDE.md` and stop.
3. If not: name the in-app server `kubriko-creator-chat` (`ConversationToolServer`, `CreatorToolName`'s pattern accepting
   both names, `ClaudeAgentOptions.allowedTools`), and add `disallowedTools: ["mcp__kubriko-creator"]` to Claude Agent's
   `_meta.claudeCode.options`, so the user's copy isn't offered twice.

### Tests

The live test of step 1 (skipped without its switch, as the others there); `CreatorToolNameTest` for the second name if
step 3 is taken.

## C12: Putting several types back is one model update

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
definition, and the project's custom Blocks (`ProjectCustomBlocks.TYPE_NAME`) split off to `putProjectBlocks` as `put`
does. Use it in the four callers listed.

### Tests

`BlockTypesControllerTest.puttingSeveralTypesUpdatesTheTypesOnce` (an undispatched collector counts one emission) and
`puttingSeveralTypesWritesEachOfThem`.

## Dropped after verification

None. Narrowed: A1's `add_resource.file` (no longer a tool), C3's "a PNG per stroke" (the sprite editor saves once), C9
(the empty list was fixed in `8a9b4bfd0`), and C4's `RenameTimer` and `RenameActorType` (left to the roadmap's matrix test).

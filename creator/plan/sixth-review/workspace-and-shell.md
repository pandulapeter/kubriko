<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Sixth review: workspace, Scene runtime, and app shell

Plans for the complex findings of the sixth review (`README.md` → Order, step 3), verified against `main` after
`6cf9e992e`. Paths are under `creator/`; the app's are under `src/main/kotlin/com/pandulapeter/kubrikoCreator/`.
They run after the fix batches, which touch the same files (fix-5's S1 quit handler and S8 shortcut helper, fix-3's
W4, and fix-5's S5 quitting screen above all); each plan says what it waits for.

The plans are ordered by severity, data loss first, with these dependencies: W17, S2, and S3 after W1 (all change
the close sequence W1 moves into `WorkspaceClosing.kt`, since `WorkspaceController.kt` is at its 500-line limit); S11 after S24 (both change `ui/Console.kt`); S7 and S9 after S5 (all change
`KubrikoCreatorApp.kt`); S4 reads the `AssistantController.isWorking` S5 adds. S12 comes last, after S9 (both add to what
`KubrikoCreatorApp.kt` gives the window).
S18, S21, and S22 follow it, moved here from fix-6 with decisions to make first; S21's second half belongs to S9.
S28 follows, moved here from fix-7 with a decision of its own; it stands alone, and so do W19 and W20. S29, the last,
goes after S9.

## W1: Let a change that started finish, and refuse new ones, before a closing workspace cancels its scope

**Kind:** bug  ·  **Severity:** high
**Challenged:** amended — the closed check moved from `validate` inside `applyChange` (where it would reject the
already-dispatched changes queued on the lock, the very ones the plan means to keep) to the entry points; the AI step of
a change made before its turn was stopped now reads as made; the assistant's turn undo counts as in flight; the close
sequence moves out of `WorkspaceController.kt`, which is at its 500-line limit.
**Files:** `commands/src/main/kotlin/com/pandulapeter/kubrikoCreator/commands/CommandExecutor.kt`,
`commands/src/main/kotlin/com/pandulapeter/kubrikoCreator/commands/CommandProblem.kt` (and its strings),
`commands/src/main/kotlin/com/pandulapeter/kubrikoCreator/commands/CLAUDE.md`,
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/WorkspaceController.kt`,
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/CloseTimeouts.kt`,
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/WorkspaceClosing.kt` (new),
`commands/src/main/kotlin/com/pandulapeter/kubrikoCreator/commands/AssistantTurns.kt`,
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/CLAUDE.md`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/AppController.kt` (`CLOSING_TIMEOUT_IN_MILLISECONDS`),
`commands/src/test/.../commands/CommandExecutorTest.kt`, `workspace/src/test/.../workspace/WorkspaceControllerTest.kt`,
`src/test/kotlin/com/pandulapeter/kubrikoCreator/ClosingTimeoutTest.kt`

### Problem
`WorkspaceController.close()` waits for the game and for `BlockTypesController.awaitWritten()`, then cancels the scope
every dispatched command runs in (`scope = scope` of the `CommandExecutor`):

```kotlin
withTimeoutOrNull(CLOSE_GAME_TIMEOUT_IN_MILLISECONDS) { sessions.closeAndJoin() }
blockTypes?.let { withTimeoutOrNull(CLOSE_WRITE_TIMEOUT_IN_MILLISECONDS) { it.awaitWritten() } }
scope.cancel()
```

A command that is in `invocation.apply` then (a Scene write, a rename across Scenes, `CompositeCommand`, a git
commit) is cancelled at its next suspension point. `CompositeCommand.apply` catches `Exception`, which includes the
`CancellationException`, and rolls back with suspending calls that throw at once in the cancelled coroutine, so half
the parts stay on disk with no undo step and no console line. A command waiting for the change lock or for
`awaitLoaded()` is dropped silently, and its block-type change made in memory after `awaitWritten()` returned is
never written. The same cancellation reaches a write tool call when the user stops an assistant turn
(`CommandExecutor.call` runs in the MCP request's coroutine), with the same half-made result. A tool call arriving
after close still runs against the closed workspace.

### Fix
1. In `CommandExecutor.execute(invocation, origin, isByAi)` and in `step(...)`: once the change lock is held, run
   `applyChange` / `stepHistory` and the Scene delivery under `withContext(NonCancellable)`, then
   `currentCoroutineContext().ensureActive()` after the lock is released, so a cancelled caller still ends cancelled
   while the change it started is made whole (commands are bounded file and git work; JGit and blocking writes ignore
   cancellation anyway, so this only keeps rollback and history bookkeeping from being skipped). In `call`, check
   for cancellation only after `appliedTarget` is set, and leave `rejection` null when the change was made, so the
   AI step of a write made just before the user stopped the turn shows as made, not as "Stopped." (it is in the
   history and in the turn's undo either way).
2. Add to `CommandExecutor`: a `private var isClosed` (main thread, as the rest of its state) and a count of changes
   in flight (incremented in `launch`, `stepForUser`, and `call` for `WriteCommand`s before `awaitLoaded`, and around
   the locked part of `AssistantTurns.undo`, decremented in `finally`), held in a `MutableStateFlow<Int>`.
   `public suspend fun closeAndAwaitIdle()` sets `isClosed`, then `inFlight.first { it == 0 }`. The closed check
   belongs to the entry points, not to `applyChange`: `launch`, `stepForUser`, and `call` (write tools) refuse a new
   request with `Rejection(CommandProblem.PROJECT_CLOSED)` (new entry, "The project is being closed.") before counting
   it, and the public `validate` returns it for the UI's `dispatchIfValid` callers, while `applyChange` keeps calling
   `context.rejectChanges() ?: invocation.validate(context)` without it. A change dispatched before closing but still
   waiting for the lock or for `awaitLoaded()` is counted already, so it is applied, not refused.
   `CommandExecutor.kt` is at 464 lines: if this takes it past 500, move the in-flight bookkeeping into a small
   internal class beside it.
3. Move the close sequence out of `WorkspaceController.kt` (exactly 500 lines, the limit `check_sizes.py` holds it
   to) into an internal `WorkspaceClosing.kt` (`suspend fun closeWorkspace(...)` taking the collaborators it waits
   for), which W17 and S2 then extend there. Its first step:
   `withTimeoutOrNull(CLOSE_COMMANDS_TIMEOUT_IN_MILLISECONDS) { commands.closeAndAwaitIdle() }`, before the game is
   stopped, so a block-type change it makes is in memory before `awaitWritten()`. Add
   `CLOSE_COMMANDS_TIMEOUT_IN_MILLISECONDS = 5_000L` to `CloseTimeouts.kt` and add it to
   `AppController.CLOSING_TIMEOUT_IN_MILLISECONDS`, whose KDoc says it outlasts every bounded step. A change still
   running when that wait times out finishes after the scope is cancelled (it is `NonCancellable`); that is the
   accepted residue of a hung git or file call.
4. `workspace/CLAUDE.md` → Life and changes and `commands/CLAUDE.md` (`CommandExecutor` bullet): one sentence each on
   the order (commands, game, writes, scope) and that a started change is never cut short.

### Tests
- `CommandExecutorTest.aCompositeCommandCancelledMidwayIsStillMadeWhole`: a two-part composite whose first part
  suspends on a gate; cancel the caller, open the gate; both parts applied, one history entry.
- `CommandExecutorTest.closingRefusesNewChangesAndWaitsForTheRunningOne`,
  `CommandExecutorTest.aChangeQueuedBehindTheLockBeforeClosingIsStillApplied` (one change holds the lock on a gate, a
  second is dispatched, `closeAndAwaitIdle()` is called, the gate opens: both applied), and
  `CommandExecutorTest.aToolCallAfterClosingIsRejected`.
- `CommandExecutorTest.aWriteMadeBeforeItsTurnWasStoppedShowsAsMade`: cancel the calling coroutine while its write
  waits on a gate; the published `AiStep` has no rejection.
- `WorkspaceControllerTest.closingWaitsForADispatchedSceneChange`: dispatch a Scene change on a held I/O dispatcher,
  call `close()`, release; the Scene file holds the change.
- `ClosingTimeoutTest`: the closing timeout outlasts the sum, the new wait included.

## S2: Stop writing, and say so, when the project's folder is deleted or moved while it is open

**Kind:** bug  ·  **Severity:** high
**Challenged:** amended — closing a workspace whose folder is gone no longer waits the full write timeout for type
writes that can't land; the new state lives outside `WorkspaceController.kt` (at its 500-line limit) and is created
before `blockTypes`, whose `isReadOnly` lambda reads it; a folder that comes back asks for the queued writes at once.
**Files:** `core/src/main/kotlin/com/pandulapeter/kubrikoCreator/project/ProjectWatcher.kt`,
`core/src/main/kotlin/com/pandulapeter/kubrikoCreator/project/ProjectRoot.kt` (new),
`core/src/main/kotlin/com/pandulapeter/kubrikoCreator/project/ProjectProblem.kt` (and core's strings),
`core/src/main/kotlin/com/pandulapeter/kubrikoCreator/project/LocalProjectStore.kt`,
`core/src/main/kotlin/com/pandulapeter/kubrikoCreator/actors/store/BlockTypeStore.kt`,
`core/src/main/kotlin/com/pandulapeter/kubrikoCreator/actors/store/ConvertedTypes.kt`,
`core/src/main/kotlin/com/pandulapeter/kubrikoCreator/actors/store/BlockTypesController.kt` (`retryWritesNow`, 484 lines),
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/ProjectFolderPresence.kt` (new),
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/WorkspaceClosing.kt` (from W1),
`core/src/main/kotlin/com/pandulapeter/kubrikoCreator/scenes/SceneStore.kt`,
`core/src/main/kotlin/com/pandulapeter/kubrikoCreator/screenplay/ScreenplayStore.kt`,
`core/src/main/kotlin/com/pandulapeter/kubrikoCreator/screenplay/DocumentStore.kt`,
`core/src/main/kotlin/com/pandulapeter/kubrikoCreator/project/CLAUDE.md`,
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/WorkspaceFiles.kt`,
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/WorkspaceController.kt`,
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/GradleWorkspaceOpener.kt`,
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/CLAUDE.md`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/WorkspaceNotices.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/ProjectFolderGoneNotice.kt` (new),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/WorkspaceScreen.kt`, `src/main/composeResources/values/strings.xml`,
tests: `core/src/test/.../project/ProjectWatcherTest.kt`, `core/src/test/.../actors/store/BlockTypeStoreTest.kt`,
`workspace/src/test/.../workspace/WorkspaceControllerTest.kt`, `src/test/.../ui/WorkspaceScreenTest.kt`

### Problem
Nothing notices that the project's folder went away (moved to the Trash, renamed in Finder). The watcher's walk of a
missing root finds no files, so every area is reported changed and the types, Scenes, and pages are reloaded as if
deleted. Every write then creates the folders it needs again: `writeTextAtomically` and `JsonFileStore.update` call
`parentFile.mkdirs()`, and so do `BlockTypeStore` (`File(definitionsDirectory(kind), path).mkdirs()`,
`file.parentFile.mkdirs()`, `generatedDirectory.mkdirs()`), `ConvertedTypes` (`classFile.parentFile.mkdirs()`,
`directory.mkdirs()`), `SceneStore`, and `LocalProjectStore.keepFolderOutOfGit()`. The next edit, delayed type write,
or sidebar choice builds a ghost project at the old path holding only that change, while the real project lives on
elsewhere without it.

### Fix
1. `ProjectWatcher.start` takes a second callback, `onRootPresence: (isPresent: Boolean) -> Unit`. Each round first
   checks `rootDirectory.isDirectory` on the I/O dispatcher; when it is gone it reports `false` once and skips the
   snapshot and diff, keeping `previous`, so the round after the folder comes back (restored from the Trash, renamed
   back) diffs against the last real snapshot and reports `true`.
2. `ProjectRoot` (core, `project`): `fun requirePresent(root: File)` throwing `ProjectFolderGoneException`
   (an `IOException`) when `!root.isDirectory`. Call it before the first `mkdirs` or write in `BlockTypeStore`'s write,
   delete, and move paths, `ConvertedTypes`' writes, `SceneStore`'s writes, `ScreenplayStore`/`DocumentStore` writes,
   and `LocalProjectStore.write` (which then returns false). These run on I/O threads, so the check closes the second
   between a deletion and the watcher's next round; a failed type write is retried by `BlockTypesController` as any
   failed write, so it lands if the folder comes back.
3. `WorkspaceController`: `private val isFolderGone = MutableStateFlow(false)`, set by the watcher's callback
   (`WorkspaceFiles.startWatching` passes it through; `GradleWorkspaceOpener` wires it). `rejectChanges` becomes
   `{ folderGoneRejection() ?: formatRejection() }` with `Rejection(ProjectProblem.FOLDER_GONE, root path)`; expose
   `public val isFolderGone: StateFlow<Boolean>`. While gone, `onProjectChanged` is not called (step 1 already
   withholds it), and `BlockTypesController`'s `isReadOnly` lambda also returns true, so it regenerates nothing.
   `WorkspaceController.kt` is at its 500-line limit: keep the flag and its rejection in a small internal
   `ProjectFolderPresence` (workspace) that `WorkspaceController` creates before `blockTypes` (the `isReadOnly` lambda
   reads it), exposing it in one line. When the folder comes back, ask `BlockTypesController` to write now (a new
   `retryWritesNow()`, which cancels `retryJob` and sends a write request), rather than waiting up to the 30 s retry
   delay its failures have reached.
   Closing (W1's `WorkspaceClosing`) skips `awaitWritten()` while the folder is gone: those writes can't land, so the
   wait would only hold Locate and Close project for `CLOSE_WRITE_TIMEOUT_IN_MILLISECONDS`.
4. UI: `ProjectFolderGoneNotice` in `WorkspaceNotices`, styled as `ReadOnlyProjectNotice`: "The folder of this project
   is gone: <path>. Nothing is saved until it is back." with **Locate…** (a folder picker, through the same picker as
   Open; on a choice, `onOpenProject(chosen)`, which closes this workspace first) and **Close project**. It fades out
   when the folder comes back. Strings in `strings.xml`.
5. `core/.../project/CLAUDE.md` and `workspace/CLAUDE.md`: one line each (writes require the root; the watcher reports
   presence rather than a deletion of everything).

The pending type writes that never land when the user chooses Locate are lost; the notice says nothing is saved, and
the write delay keeps that to the last moment's change.

### Tests
- `ProjectWatcherTest.aRootThatIsGoneIsReportedOnceAndChangesNothing` and `.aRootThatComesBackIsDiffedAgainstTheLastSnapshot`.
- `BlockTypeStoreTest.aWriteAfterTheRootIsGoneFailsWithoutCreatingIt` (also for `LocalProjectStore`, `SceneStore`).
- `WorkspaceControllerTest.aGoneFolderRejectsChangesUntilItIsBack` and `.closingWithTheFolderGoneDoesNotWaitForWrites`.
- `WorkspaceScreenTest.theFolderGoneNoticeOffersLocateAndClose` (snapshot).

## S3: Keep two Kubriko Creators from opening one project, and from losing each other's settings

**Kind:** bug  ·  **Severity:** medium
**Challenged:** amended — the lock is taken before `prepare()` writes (it was "first" only inside `openWorkspace`,
after the format was prepared) and released at the end of the close sequence (`WorkspaceOpening` closes what it tracks
only for a failed opening); a lock that can't be taken at all no longer refuses the project; a settings save falls back
to this process's settings, not the defaults, when the file is missing or broken, and `_settings` no longer takes
fields back from the file.
**Files:** `core/src/main/kotlin/com/pandulapeter/kubrikoCreator/project/ProjectLock.kt` (new),
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/WorkspaceClosing.kt` (from W1),
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/ProjectProcesses.kt`,
`core/src/main/kotlin/com/pandulapeter/kubrikoCreator/project/ProjectProblem.kt`,
`core/src/main/kotlin/com/pandulapeter/kubrikoCreator/project/CLAUDE.md`,
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/GradleWorkspaceOpener.kt`,
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/WorkspaceOpening.kt` (tracking the lock),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/settings/CreatorSettingsController.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/settings/CreatorSettingsStore.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/settings/CLAUDE.md`, `src/main/composeResources/values/strings.xml`,
tests: `core/src/test/.../project/ProjectLockTest.kt` (new), `workspace/src/test/.../GradleWorkspaceOpenerTest.kt`,
`src/test/.../settings/CreatorSettingsControllerTest.kt`

### Problem
Nothing stops a second Kubriko Creator process (a second `:creator:run`, or the app started twice) from opening the
project another one has open: both run a `BlockTypesController` writing the same definitions and generated code from
their own memory, both regenerate, and each takes the other's writes for changes outside Creator. No `FileLock` exists
anywhere in Creator. Settings are lost the same way: `CreatorSettingsController.update` saves the whole snapshot this
process holds,

```kotlin
lastSave = scope.launch(ioDispatcher) { saves.withLock { store.save(_settings.value) } }
```

so the theme one window changed is written back over by the other's next change of anything.

### Fix
1. **Project lock:** `ProjectLock.acquire(root): ProjectLock?` opens `.kubriko/local/creator.lock` (the local folder
   already ignores itself in git; create it as `LocalProjectStore` does) and takes `FileChannel.tryLock()`, returning
   null when another process holds it; `close()` releases and closes the channel (the file stays). The OS releases it
   when a process dies, so no stale lock is ever left. A lock that can't be taken for another reason (an `IOException`:
   a read-only folder, a file system without locks) opens the project unlocked rather than refusing it.
   `GradleWorkspaceOpener.open` acquires it before anything else, before `projectFormat.prepare()` (which may write
   `project.json`) and `openBlockTypeStore`, which run before `openWorkspace` creates the `WorkspaceOpening`: so
   until `openWorkspace` tracks it, a `try`/`catch` around those steps closes it on failure, and then
   `opening.track(lock)` covers a failure inside. `WorkspaceOpening` closes what it tracks only for a failed opening,
   so the lock also needs releasing when the workspace closes: hand it to `WorkspaceController` (in
   `ProjectProcesses`, beside the connection it already closes) and close it as the last step of W1's
   `WorkspaceClosing`, after the scope is cancelled and the build connection closed, so the next opening of the
   same project, which `AppController.awaitClosing()` holds until then, finds it free. Null throws
   `ProjectInspectionException(ProjectProblem.OPEN_ELSEWHERE)`, "This project is open in another Kubriko Creator
   window. Close it there first.", shown on the Welcome screen as other opening failures are. An
   `OverlappingFileLockException` (this process holds it: the previous workspace of the same project outlived
   `CLOSING_TIMEOUT_IN_MILLISECONDS`) counts as held too.
2. **Settings:** `update(change)` keeps updating `_settings` at once from this process's own value, as now, and the
   save applies the same `change` to what the file holds when it is written:
   `JsonFileStore.update { current -> change(current ?: snapshot) }`, where `snapshot` is `_settings.value` when the
   save was started, so a missing or broken file keeps this process's settings rather than resetting the others to
   their defaults (add `CreatorSettingsStore.save(change: (CreatorSettings) -> CreatorSettings, fallback: CreatorSettings)`,
   normalizing what it read as `load()` does). `_settings` doesn't take back what the file held: settings another
   process changed are read only at start, which is acceptable. Two processes saving in the same instant can still
   interleave a read and a write; with saves only on a user's click that is accepted.

**Decision:** a per-project lock (recommended: two projects in two windows stays possible, and it needs no
inter-process channel) or a single instance with hand-off (a second launch sends its folder argument to the first
over a localhost socket and exits; more machinery, and it would also have to bring the window forward on every system).

### Tests
- `ProjectLockTest.aSecondLockOfTheSameProjectIsRefused` (two `FileChannel`s in one JVM throw
  `OverlappingFileLockException`; catch it as "held" too) and `.closingReleasesIt`.
- `GradleWorkspaceOpenerTest.aProjectOpenElsewhereIsRefused`, `.aFailedOpeningReleasesTheLock` (a failure in
  `prepare()` as well as one inside `openWorkspace`), and `WorkspaceControllerTest.closingReleasesTheLock`.
- `CreatorSettingsControllerTest.aSaveKeepsWhatAnotherProcessWroteToOtherSettings`: write a theme to the file behind the
  controller's back, change the grid size, read the file; and `.aSaveToADeletedFileKeepsThisProcessesSettings`.

## S5: Ask before leaving a project while the assistant is still working

**Kind:** UX  ·  **Severity:** medium
**Challenged:** amended — the assistant is asked before the sprite editor, not after: the sprite dialog's Discard drops
the draft at once (`state.discard()` before `proceed`), so a "Keep working" answered after it kept the project open with
the draft already gone; the turns are stopped only once both guards let the user leave; where the dialog is composed is
named.
**Files:** `src/main/kotlin/com/pandulapeter/kubrikoCreator/KubrikoCreatorApp.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/LeavingGuard.kt` (new),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/AssistantBusyDialog.kt` (new),
`ai/src/main/kotlin/com/pandulapeter/kubrikoCreator/ai/assistant/AssistantController.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/CLAUDE.md`, `src/main/composeResources/values/strings.xml`,
tests: `src/test/kotlin/com/pandulapeter/kubrikoCreator/LeavingGuardTest.kt` (new), `ai/src/test/.../AssistantControllerTest.kt`

**Waits for:** fix-5's S1 (the quit handler joins the same leaving path) and S5 quitting screen. Both landed: every quit goes
through `AppQuit` (`AppQuit.kt`), whose `leaving` parameter is where `LeavingGuard.leave` goes, and `QuittingScreen`
shows while `AppQuit.isQuitting`.

### Problem
Leaving a project (Close project, New project, Open, the window's close button) only asks the sprite editor
(`KubrikoCreatorApp.kt`):

```kotlin
private fun AppScreen.Workspace?.leaving(proceed: () -> Unit) = if (this == null) proceed() else controller.selection.leaving(proceed)
```

Then `graph.assistant.setProject(...)` calls `endChats()`, which closes every conversation mid-turn (since
`97544a878` it asks the agent to stop). A turn that was halfway through writing files is cut off without a word, and
what it already changed stays with no review.

### Fix
1. `AssistantController`: `public val isWorking: StateFlow<Boolean>`, true while any open chat `isBusy`
   (`chats.flatMapLatest { combine(it.map(AssistantChat::isBusy)) { it.any { busy -> busy } } }`, `false` for none).
2. `LeavingGuard` (app root package, a plain tested class, created once in `main` with `graph.assistant`):
   `fun leave(workspace: AppScreen.Workspace?, proceed: () -> Unit)` asks about the assistant first: if `isWorking`, it
   sets `pendingLeave: StateFlow<(() -> Unit)?>` instead of going on. Only then (at once when idle, or on `confirm()`)
   does it run the sprite editor's guard (`selection.leaving`), whose own dialog may still keep the project open;
   the order matters because that dialog's Discard drops the draft before it proceeds, while "Keep working" here loses
   nothing. Once the sprite guard proceeds, it stops the turns (`AssistantChat.stop()` on each busy chat, through a new
   `AssistantController.stopAll()`, so the quit path, which may never recompose into `setProject(null)`, stops them
   too) and runs `proceed`. `dismiss()` clears `pendingLeave`. `KubrikoCreatorApp.leaving` and the close request use
   it, and so does S1's quit handler; `AssistantBusyDialog` is composed in the window's content beside `AppContent`
   while `pendingLeave` is set.
3. `AssistantBusyDialog` (a `CreatorDialog`): "The assistant is still working", body "Leaving the project stops its
   turn; what it changed so far stays, and can be reviewed after reopening the project in Version control.", buttons
   **Stop and leave** and **Keep working** (default, Escape). Strings in `strings.xml`.
4. Only leaving the project asks; selecting another type or Scene (`SelectionController.leaving`) never does.

### Tests
- `LeavingGuardTest`: `leavingWhileIdleProceeds`, `leavingWhileWorkingWaitsForConfirm`, `dismissKeepsTheProject`,
  `theAssistantIsAskedBeforeTheSpriteGuard` (dismissing it never reaches the sprite guard), and
  `aSpriteGuardThatKeepsTheProjectLeavesTheTurnRunning` (no `stopAll`).
- `AssistantControllerTest.isWorkingFollowsTheBusyChats`.
- A snapshot of `AssistantBusyDialog`.

## W6: Release the Scene editor's classes once no view uses them, not after a fixed five seconds

**Kind:** bug  ·  **Severity:** medium
**Challenged:** amended — each role releases its own reference (today's "not the other role's" guards would leak or
double-close under counting); a view keeps the classes it retained; the count is thread-safe; a short grace after the
last release stays, since `kubriko.dispose()` doesn't wait for the project code still running on other threads.
**Files:** `scene-runtime/src/main/kotlin/com/pandulapeter/kubrikoCreator/sceneRuntime/SceneEditingController.kt`,
`scene-runtime/src/main/kotlin/com/pandulapeter/kubrikoCreator/sceneRuntime/LoadedEntryPoint.kt`,
`scene-runtime/src/main/kotlin/com/pandulapeter/kubrikoCreator/sceneRuntime/SceneEditingState.kt`,
`scene-runtime/src/main/kotlin/com/pandulapeter/kubrikoCreator/sceneRuntime/SceneClasses.kt` (new),
`scene-runtime/src/main/kotlin/com/pandulapeter/kubrikoCreator/sceneRuntime/CLAUDE.md`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/scenes/RememberSceneView.kt`,
tests: `scene-runtime/src/test/.../SceneEditingControllerTest.kt`, `scene-runtime/src/test/.../ClassLoaderReleaseTest.kt`,
`src/test/.../ui/scenes/` (the scene view's test)

### Problem
`SceneEditingController.release` closes a class loader (and deletes its copied jars) a fixed time after its classes
stop being the controller's:

```kotlin
// The editor leaves composition on the next frame, and may still load classes while it is torn down.
delay(RELEASE_DELAY_IN_MILLISECONDS)
actorTypes.release(loaded.loaded)
loaded.loaded.close()
```

`show()` releases the classes shown before as soon as newer ones load, but `rememberSceneView` keeps the old view on
screen until the new one is created and loaded off the main thread, and keeps it for good when that fails
(`onViewFailed(..., isShowingOlderClasses = true)` leaves the Scene "outdated" on the old view). After five seconds
the old view draws from a closed loader: any class it hasn't loaded yet (an Actor type placed for the first time, a
lambda first called) throws `NoClassDefFoundError`.

### Fix
1. `SceneClasses` (internal to scene-runtime, public type): wraps a `LoadedEntryPoint` with a reference count kept
   under a lock (the controller releases from `releaseScope`'s coroutines, views from the main thread);
   `retain(): Boolean` (false once closed), `release()`, closing it (`actorTypes.release` and `loaded.close()`) on the
   last release, on the I/O dispatcher it is given. The controller holds one reference for `loading` and one for
   `shown`, each role releasing its own whenever it lets go of a deferred: the `!== shown` / `!== loading` guards on
   today's `release(...)` calls (in `startLoading`, `show`, and `close`) go, since with two references a deferred held
   in both roles is released twice and closed only once both did. Cancel the deferred only when no role holds it any
   more (a shown deferred has finished, so cancelling it is a no-op either way).
2. `SceneEditingState.Open` gains `classes: SceneClasses` (its `entryPoint` stays for the view; the two
   `SceneEditingState.Open(` constructions in `RememberSceneViewTest` and `SceneEditorPaneTest` need one too).
   `rememberSceneView` calls `state.classes.retain()` before creating a view (skipping creation when it returns false:
   newer state is coming), and keeps the retained `SceneClasses` with the view it created (a small holder of both), so
   each disposal releases what that view retained rather than the `state`'s current classes: after
   `SceneView.dispose()` in each place a view is disposed: the `DisposableEffect`, the `createDisposingIfCancelled`
   dispose, and `disposeLeftOver`.
3. A view's `dispose()` is `kubriko.dispose()`, which cancels the instance's coroutines but doesn't wait for them, and
   project code may still run and load classes on other threads for a moment (the reason the delay exists). So the
   last release closes the loader after a short grace (keep `RELEASE_DELAY_IN_MILLISECONDS`, counted from the last
   release instead of from the controller's), which still fixes the finding: a loader is never closed while a view
   holds it, however long that view stays.
4. `dispose()` of the controller releases its own references; views still composed release theirs as they leave, so
   `releaseScope` stays only for the final close. Update `sceneRuntime/CLAUDE.md` ("released classes are closed a few
   seconds later" becomes "a few seconds after the controller and every view let go").

### Tests
- `SceneEditingControllerTest.classesAViewStillHoldsAreNotClosed` (retain, let the controller show newer classes,
  advance well past the grace: not closed) and `.classesAreClosedWhenTheLastHolderReleases` (a fake `EntryPointLoader`
  counting closes, on a test dispatcher whose time the test advances), and `.classesShownAndLoadingAreClosedOnce`.
- `RememberSceneViewTest`: a view whose creation fails leaves the older view's classes retained.
- `ClassLoaderReleaseTest`: the existing leak probe still finds the loader collected after the last release.

## S4: Show on the AI button when the assistant waits for the user or is working

**Kind:** UX  ·  **Severity:** medium
**Challenged:** amended — `ui/WorkspaceScreen.kt` is at its 500-line limit, so the combining of the flows lives in
`AssistantAttention.kt` (a `rememberAssistantAttention`) and the screen gains at most a line; the window's focus is
read from `LocalWindowInfo`; a test of the working pulse drives the clock by hand.
**Files:** `src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/WorkspaceToolbar.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/WorkspaceScreen.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/AssistantAttention.kt` (new),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/UserAttentionRequest.kt` (new),
`ai/src/main/kotlin/com/pandulapeter/kubrikoCreator/ai/assistant/AssistantController.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/CLAUDE.md`, `src/main/composeResources/values/strings.xml`,
tests: `src/test/.../ui/AssistantAttentionTest.kt` (new), `src/test/.../ui/WorkspaceToolbarTest.kt`,
`src/test/.../ui/AiFeaturesOffTest.kt`

### Problem
A permission request (`AssistantChat.permissionRequest`) or an `ask_user` question (`UserQuestions.pending`) is shown
only inside the AI panel. With the panel closed, nothing says the turn is waiting: the toolbar's AI toggle is tinted
only by the MCP server (`ui/WorkspaceToolbar.kt`, `PanelToggles`):

```kotlin
tint = if (isAiConnected) MaterialTheme.colorScheme.primary else LocalContentColor.current,
```

so a closed panel looks the same whether the assistant is working, waiting, or idle, and a user in another app never
learns a turn stopped for them.

### Fix
1. `AssistantAttention` (enum `NONE`, `WORKING`, `NEEDS_ANSWER`) and a pure `assistantAttentionOf(isWorking,
   hasPermissionRequest, hasQuestion)`; `@Composable rememberAssistantAttention(assistant, questions)` in the same file
   combines `assistant.isWorking` (added by S5; add it here if S5 has not landed), every chat's `permissionRequest`
   (`chats.flatMapLatest`), and `controller.commands.context.questions.pending` (which an outside MCP client's
   `ask_user` fills too). `WorkspaceScreen.kt` is exactly 500 lines, so it only passes the result into
   `WorkspaceToolbarOf` (fold another line there if needed); nothing else of this plan goes into that file.
2. `PanelToggles` takes it: `NEEDS_ANSWER` draws a small accent dot on the AI icon's corner (fading in with
   `CreatorMotion`) and the tooltip "The assistant is waiting for your answer"; `WORKING` a slow, calm pulse of the
   icon's alpha and "The assistant is working". The MCP tint stays, since it is the other half of the toggle's meaning.
3. `UserAttentionRequest`: when attention turns `NEEDS_ANSWER` while the window isn't focused
   (`LocalWindowInfo.current.isWindowFocused`), call
   `Taskbar.getTaskbar().requestUserAttention(true, false)` if `Taskbar.isTaskbarSupported()` and
   `isSupported(Taskbar.Feature.USER_ATTENTION)` (the Dock bounces once on macOS, the taskbar flashes on Windows).
4. Nothing shows while AI features are off (`LocalIsAiEnabled`); add the toggle to `AiFeaturesOffTest`.

### Tests
- `AssistantAttentionTest`: the three states, and a question winning over working.
- `WorkspaceToolbarTest.theAiToggleShowsADotWhileAnAnswerIsAwaited` (snapshot), and one with `WORKING` whose
  infinite pulse needs `mainClock.autoAdvance = false` (`README.md` → Rules for a fix agent).

## S7: Keep the window's place and size, and fit the first one to a small screen

**Kind:** UX  ·  **Severity:** medium
**Challenged:** amended — saving `position` and `size` whatever the placement would store a maximized or full screen
window's bounds as its own, so un-maximizing after a restart restored nothing; only a floating window's bounds are
saved now, with the maximized flag beside them, and an unspecified position is never saved.
**Files:** `src/main/kotlin/com/pandulapeter/kubrikoCreator/KubrikoCreatorApp.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/window/WindowBounds.kt` (new),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/settings/CreatorSettings.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/settings/CreatorSettingsController.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/window/CLAUDE.md`,
tests: `src/test/kotlin/com/pandulapeter/kubrikoCreator/window/WindowBoundsTest.kt` (new)

### Problem
`KubrikoCreatorApp.kt` opens every window at `rememberWindowState(width = 1280.dp, height = 820.dp)`, centered, and
never keeps where the user put it or whether it was maximized. On a 1366 × 768 screen, whose usable height is about
680 points after the menu bar and the Dock or taskbar, the bottom of the window (the console, the status) is off
screen.

### Fix
1. `CreatorSettings` gains `window: SavedWindow? = null` (`x`, `y`, `width`, `height` in dp, `isMaximized`);
   `CreatorSettingsController.setWindow(SavedWindow)`.
2. `WindowBounds` (pure, tested): `initialWindow(saved, screens: List<Rect>)`, where `screens` are the usable bounds
   (`GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices`, each configuration's `bounds` minus
   `Toolkit.getScreenInsets`). A saved window is used when at least 120 × 80 of it lies on a screen, with its size
   clamped to that screen; otherwise, and with none saved, the default is 1280 × 820 capped to 90 % of the primary
   usable area (never below the window's minimum 960 × 600), centered.
3. In `main`, read the screens before `application` (once, on the main thread, as the settings are), build the
   `WindowState` from `initialWindow` (`WindowPlacement.Maximized` when saved so, over the saved floating bounds), and
   save it with `snapshotFlow { windowState.placement, position, size }` debounced by 500 ms, and once more in the
   close request before `graph.shutdown()` (which already awaits `awaitSaves()`). Bounds are taken only while the
   placement is `Floating` and the position `isSpecified`; while `Maximized` only `isMaximized` changes, keeping the
   last floating bounds, and `Fullscreen` saves nothing (a window is never reopened in full screen).

### Tests
- `WindowBoundsTest`: `theDefaultFitsA1366By768Screen`, `aSavedWindowOnAScreenIsKept`,
  `aSavedWindowOnAScreenThatIsGoneFallsBackToTheDefault`, `aSavedWindowLargerThanItsScreenIsShrunk`, and (with the
  saving rule as a pure `savedWindowOf(previous, placement, position, size)`) `maximizingKeepsTheFloatingBounds` and
  `fullScreenSavesNothing`.

## S9: Give Creator a menu bar, shortcuts for Play and Stop, and shortcuts shown in tooltips

**Kind:** UX  ·  **Severity:** medium
**Files:** `src/main/kotlin/com/pandulapeter/kubrikoCreator/KubrikoCreatorApp.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/window/CreatorMenuBar.kt` (new),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/AppShortcuts.kt` (new),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/WorkspaceScreen.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/WorkspaceToolbar.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/WorkspaceHint.kt`,
`ui-components/src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/components/WithTooltip.kt`,
`ui-components/src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/components/IconActionButton.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/CLAUDE.md`, both modules' `strings.xml`,
tests: `src/test/.../ui/AppShortcutsTest.kt` (new), `src/test/.../ui/WorkspaceToolbarTest.kt`,
`src/test/.../ui/SearchShortcutsTest.kt`

**Challenged:** amended — the toolbar's Play, Stop, and panel toggles are text `Button`s with no tooltip, so they get a
`WithTooltip` rather than a parameter; the menu bar sits in the window's scope, outside the workspace's `uiState` and
`AppContent`'s settings state, so both are hoisted to it; one press runs an action once (a menu accelerator and the
key handler never both handle it), and the menu binds no accelerator a focused text field needs (undo, redo, find),
which would take them from every field on macOS and break T23; there is no about text, so `setAboutHandler` is left out.
**Waits for:** fix-5's S8 (`isPrimaryModifier`: Meta on macOS, Ctrl elsewhere) and S1 (`Desktop` handlers). Both landed:
`ui/PrimaryModifier.kt` (`isPrimaryModifier`, `KeyEvent.isPrimaryModifierPressed`) and `window/SystemQuit.kt`
(`handleSystemQuit`, beside which the preferences handler goes).

### Problem
Creator has no menu bar (no `MenuBar` anywhere), no Settings entry in the macOS app menu (no
`Desktop.setPreferencesHandler`), and only the undo and search shortcuts (`HistoryShortcuts.kt`,
`SearchShortcuts.kt`). Play, Stop, Close project, and Settings take the mouse, and nothing on screen names any
shortcut, so quick open (Cmd/Ctrl+P or Shift twice) is found only by accident.

### Fix
1. `AppShortcuts`: one table of `AppShortcut(key, isShift, action)` read through `isPrimaryModifier` and handled
   by one `onPreviewKeyEvent` on the workspace (beside `searchShortcuts`): Play (primary+R), Stop (primary+Shift+R),
   Settings (primary+comma), Close project (primary+W), and the existing undo, redo, filter, quick open, and find. Its `label(shortcut)` gives "⌘R" on macOS
   and "Ctrl+R" elsewhere. Play and Stop run only when their buttons are enabled (`SessionState.Idle` and not
   building, and a running session). Settings works on every screen, so its key is handled in `AppContent`, not only
   on the workspace.
2. `WithTooltip` and `IconActionButton` take an optional `shortcut: String?` shown after the label in a quieter
   color. The toolbar's Play and Stop (text `Button`s with no tooltip now) are wrapped in a `WithTooltip` naming their
   shortcut; the panel toggles have no shortcut in the table and stay as they are; the sidebar's filter passes its
   own. The workspace hint mentions quick open with its shortcut (fix-6's S22 and fix-7's S28 reword that hint too:
   build on what they left).
3. **Hoisting:** the menu bar is composed in the window's `FrameWindowScope` (`KubrikoCreatorApp.kt`), above
   `AppContent` and the workspace. `AppContent`'s `openSettings` moves up to the window (passed down, replacing
   `isShowingSettings`' local `remember`), and the workspace registers its actions (play, stop, undo, redo, quick open,
   find, the panels) in a small app-level `AppActions` holder through a `DisposableEffect` in `AppShortcuts.kt`,
   cleared when the workspace leaves; menu items whose action is missing are disabled. `ui/WorkspaceScreen.kt` is at
   its 500-line limit: it gains one call, everything else lives in `AppShortcuts.kt`.
4. **macOS:** `CreatorMenuBar` (`FrameWindowScope.MenuBar` from `androidx.compose.ui.window`, available on
   `SwingWindow`'s scope) with File (New project, Open…, Close project), Edit (Undo, Redo), View (Quick open, Find in
   project, the panels), and Run (Play, Stop); `System.setProperty("apple.laf.useScreenMenuBar", "true")` in `main`
   before AWT starts (before `AppGraph.create()`), so the bar is the system's and leaves the extended title bar alone.
   Each action is handled by one path only: items that take no key from a text field (Play, Stop, Close project,
   Settings, quick open) carry the table's `shortcut` as their accelerator, and `AppShortcuts`' key handler skips them
   while the system menu bar is in use; Undo, Redo, filter, and Find in project get no accelerator (a menu accelerator
   is handled outside Compose's focus chain, by the screen menu bar's key equivalent or Swing's window-wide binding,
   so it can take Cmd+Z from a focused text field or run beside it, undoing T23's rule) and show their keys in the item's text instead, their keys staying with `HistoryShortcuts` and
   `SearchShortcuts`. `Desktop.getDesktop().setPreferencesHandler` opens Settings; the About entry stays the system's
   (Creator has no about text).
5. **Windows and Linux:** an in-window `JMenuBar` would sit under the extended title bar, so the same entries go into
   a ⋮ menu button at the title bar's start (`MenuIconButton`), with the shortcuts shown beside each entry; there the
   key handler runs every shortcut.

**Decision:** the Windows and Linux menu as a title-bar menu button (recommended, keeps the extended title bar) or a
classic menu bar row under it.

### Tests
- `AppShortcutsTest`: every action has one shortcut, none collides with another or with the search and history ones,
  and labels read "⌘R" / "Ctrl+R"; with the system menu bar in use the key handler leaves the accelerated actions
  alone and still handles undo; Play does nothing while building.
- `WorkspaceToolbarTest.playsTooltipNamesItsShortcut` (snapshot of the tooltip).

## S10: Say what creating a project is doing, and for how long, instead of a bare spinner

**Kind:** UX  ·  **Severity:** medium
**Challenged:** amended — the Tooling API reports a download's bytes as a `StatusEvent` (`getProgress`/`getTotal`) whose
descriptor is a `FileDownloadOperationDescriptor`, not as a `FileDownloadProgressEvent` (which carries no byte counts);
the distribution's own download is reported that way too (`DistributionInstaller` forwards `FILE_DOWNLOAD`). Progress
lives in its own flow rather than in `AppScreen.CreatingProject`, so a late event can't overwrite the form a cancel came
back to; the fakes of the two `fun interface`s take the new parameter.
**Files:** `template/src/main/kotlin/com/pandulapeter/kubrikoCreator/template/ProjectCreator.kt`,
`template/src/main/kotlin/com/pandulapeter/kubrikoCreator/template/ProjectGenerator.kt`,
`template/src/main/kotlin/com/pandulapeter/kubrikoCreator/template/WrapperInstaller.kt`,
`template/src/main/kotlin/com/pandulapeter/kubrikoCreator/template/GradleWrapperInstaller.kt`,
`template/src/main/kotlin/com/pandulapeter/kubrikoCreator/template/CreationStep.kt` (new),
`template/src/main/kotlin/com/pandulapeter/kubrikoCreator/template/CLAUDE.md`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/AppController.kt`, `src/main/kotlin/com/pandulapeter/kubrikoCreator/AppScreen.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/CreatingProjectScreen.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/AppContent.kt`,
`ui-components/src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/components/ProgressScreen.kt`,
both modules' `strings.xml`, tests: `template/src/test/.../ProjectGeneratorTest.kt`,
`src/test/.../AppControllerCreationTest.kt`, `src/test/.../ui/CreatingProjectScreenTest.kt`

### Problem
Creating a project shows `ProgressScreen` with "Creating <name>" and a spinner (`ui/CreatingProjectScreen.kt`), while
`ProjectGenerator.create` checks Maven Central, writes the template, generates code, runs Gradle's `wrapper` task
(`GradleWrapperInstaller`, which downloads a Gradle distribution on a first run: minutes on a slow line), and commits.
Nothing says which step runs, that a download is under way, or how long it has taken, so a first creation looks hung.
Opening shows the same bare spinner (`AppContent`, `AppScreen.Opening`), which mostly matters while it waits up to
`CLOSING_TIMEOUT_IN_MILLISECONDS` for the previous project to close.

### Fix
1. `CreationStep` enum (template): `CHECKING_KUBRIKO`, `WRITING_FILES`, `GENERATING_CODE`, `DOWNLOADING_GRADLE`,
   `STARTING_VERSION_CONTROL`, each a `DomainText`. `ProjectCreator.create(request, onProgress: (CreationProgress) -> Unit = {})`
   with `CreationProgress(step, detail: String? = null, fraction: Float? = null)`; `ProjectGenerator` reports each step
   before running it. `WrapperInstaller.install` takes the same callback; `GradleWrapperInstaller` adds
   `addProgressListener(listener, setOf(OperationType.FILE_DOWNLOAD))` to the build launcher and reports each
   `StatusEvent` whose `descriptor` is a `FileDownloadOperationDescriptor`: `progress` over `total` as `fraction`
   (null when `total` is not above zero) and the URI's last path segment as `detail`. Calls arrive on Gradle's
   threads. Every fake of the two `fun interface`s (`AppControllerTest`'s `ProjectCreator { it.directory }`,
   `ProjectGeneratorTest`'s `WrapperInstaller`s, `endToEnd/BreakoutProject`) takes the new parameter.
2. `AppController` keeps the progress apart from the screen: `creationProgress: StateFlow<CreationProgress?>` and
   `creationStartedAt`, reset when a creation starts, written from Gradle's threads into a `MutableStateFlow` (which
   conflates them) and ignored once that creation's job is no longer the current one, and
   `isWaitingForPreviousProject: StateFlow<Boolean>`, true while an opening or a creation runs `awaitClosing()`.
   `AppScreen` stays as it is: `cancelCreatingProject` and the failure path set `_screen` from the form, which a
   screen copied on every event could overwrite.
3. `ProgressScreen` takes an optional `detail: String?`, `fraction: Float?` (a determinate `LinearProgressIndicator`
   when given), and `elapsedSeconds: Int?` ("12 s", updated each second while shown). `CreatingProjectScreen` shows the
   step's text, the detail, and the time; opening shows "Waiting for the previous project to close" while it does.
4. Belongs next to `12-installing-creator.md`'s first-run downloads with progress; this item covers only project
   creation and opening, and that plan's setup screen should reuse `ProgressScreen`'s new parameters.

### Tests
- `ProjectGeneratorTest.reportsEachStepInOrder` (a fake `WrapperInstaller` reporting a download fraction).
- `AppControllerCreationTest.theCreatingScreenFollowsTheProgress`.
- `CreatingProjectScreenTest`: snapshots with a step only and with a download fraction (the elapsed time ticks
  every second, so the test drives the clock by hand).
- `AppControllerCreationTest.aProgressEventAfterCancellingLeavesTheForm`.
- `GradleWrapperInstaller`'s listener as a small pure mapping (`creationProgressOf(event)`), tested with a
  `StatusEvent` of a download and of something else.

## S24: Let the console's whole text be copied

**Kind:** UX  ·  **Severity:** low
**Challenged:** amended — a `Status` line's text is a string resource per entry (`DomainText.text` is `@Composable`),
so the lines out of view are resolved on the click with the suspending `getString`; the copy goes through an
injectable `onCopy`, since a test can't use the system clipboard (headless on Linux CI, the user's own on a Mac); the
row's menu has to win the right-click over the `SelectionContainer` around it.
**Files:** `src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/Console.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/ConsoleText.kt` (new),
`ui-components/src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/components/Clipboard.kt` (read for its helper),
`src/main/composeResources/values/strings.xml`, tests: `src/test/.../ui/ConsoleTest.kt`

### Problem
The console wraps its `LazyColumn` in a `SelectionContainer` (`ui/Console.kt`). A lazy list composes only the rows in
view, so a selection dragged past the visible rows loses the ones scrolled away, and Cmd/Ctrl+C copies only what is
still composed: a long build failure can't be copied whole, which is what a user pastes into an issue or a chat.

### Fix
1. `suspend fun consoleText(entries, resolve: suspend (StringResource, List<String>) -> String)`: every entry's text,
   one per line, built by the same mapping the rows show (`ConsoleEntry.text()` becomes a thin `@Composable` over a
   non-Composable `textOf(entry, resolve)`), where the app passes `org.jetbrains.compose.resources.getString` and the
   rows `stringResource`: a `Status`'s `DomainText` and the `console_with_prefix` lines need a string resource each,
   which can't be resolved for rows that aren't composed. Run it from a `rememberCoroutineScope` on the click.
2. A **Copy all** `IconActionButton` in the console header beside Clear (the app's `ic_copy`), and a right-click menu on each row (`RightClickMenu`) with **Copy line** and **Copy all**,
   through `Console`'s new `onCopy: (String) -> Unit = ::copyToClipboard` (`Clipboard.kt`). Keep the
   `SelectionContainer` for selecting within what is in view; the row's `rightClickMenu` sits inside it and consumes
   the secondary press first, so the selection's own text menu doesn't open beside it.

### Tests
- `ConsoleTest.copyAllCopiesLinesScrolledOutOfView` (a list longer than the height, a `Status` line among them; the
  text given to `onCopy` holds the first and last lines) and `.copyLineCopiesOnlyThatLine`, and that a right-click
  on a row opens only its menu.

## S11: Make a build problem in the console lead to its place and to the assistant

**Kind:** UX  ·  **Severity:** medium
**Files:** `foundation/src/main/kotlin/com/pandulapeter/kubrikoCreator/console/ConsoleEntry.kt`,
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/CreatorTaskRunner.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/Console.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/WorkspaceConsole.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/ProblemOpening.kt` (new),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/WorkspaceUiState.kt`,
`ai/src/main/kotlin/com/pandulapeter/kubrikoCreator/ai/assistant/AttentionChip.kt` (`chosenProblem`),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/WorkspaceAiSidePanel.kt`, `ai/src/test/.../AttentionChipTest.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/CLAUDE.md`, `src/main/composeResources/values/strings.xml`,
tests: `workspace/src/test/.../CreatorTaskRunnerTest.kt`, `src/test/.../ui/ConsoleTest.kt`,
`src/test/.../ui/ProblemOpeningTest.kt` (new)

**Challenged:** amended — attention chips are computed (`AttentionChip.of(…, latestProblem = …)`), not set, so a chosen
problem needs a new input that wins over the latest one, and the chip's text no longer says "latest"; the three new
fields are trailing defaults rather than a derived `location` (ten files construct `ConsoleEntry.Problem`); the Scene
branch of `ProblemOpening` goes, since a compiler problem never points at a Scene's JSON.
**After:** S24 (the row's right-click menu).

### Problem
A compiler error reaches the console as `ConsoleEntry.Problem(message, location: String?)`, the location joined into
plain text (`CreatorTaskRunner.toConsoleEntry`: `listOfNotNull(path, line, column).joinToString(":")`), and is drawn
as plain monospace text. The user can't click through to the file, the type whose generated code failed, or ask the
assistant about this particular error (the AI panel's chip offers only the latest problem).

### Fix
1. `ConsoleEntry.Problem` gains trailing `path: String? = null`, `line: Int? = null`, `column: Int? = null` (the
   relative path as the runner computes it), which `CreatorTaskRunner.toConsoleEntry` fills beside the `location` it
   builds now; `location` stays a constructor value, for `Failing` and the AI, so the other constructions keep
   compiling.
2. `ProblemOpening` (tested, off the main thread): a path under the generated package
   (`BlockTypes.codeLocation?.directoryOf("generated")`) whose file name is a block-built type's → select that type
   (`controller.selection.selectType`); any other file → `openInSystemEditor` on the I/O dispatcher, as
   `UsageOpening` does for Kotlin files. A path outside the project (`relativeToOrSelf` leaves it absolute) opens too.
3. In `Console`, a `Problem` with a `path` has its location drawn as a link (primary color, underline on hover,
   pointer cursor) that calls it. Its right-click menu (from S24) adds **Ask the assistant to fix this**, shown only
   while AI features are on: it sets `WorkspaceUiState.chosenProblem` and opens the AI panel with the draft "Fix this
   build error." (the composer's draft is in `WorkspaceUiState` since fix-5's S6), leaving the sending to the user.
   `AttentionChip.of` takes `chosenProblem: ConsoleEntry.Failing?`, which replaces `latestProblem` in the
   `AttentionChip.Problem` while set (the side panel passes it); it is cleared when the message is sent or the console
   cleared. `AttentionChip.Problem.toContent` says "A problem in the console:" rather than "The latest problem", true of
   both.

### Tests
- `CreatorTaskRunnerTest.aProblemKeepsItsPathLineAndColumn`.
- `ProblemOpeningTest`: generated file → type, other → system editor.
- `AttentionChipTest.aChosenProblemReplacesTheLatestOne`.
- `ConsoleTest.aProblemsLocationIsALink` and `AiFeaturesOffTest` for the new menu entry.

## W9: Run the format and template checks one at a time, the newest result last

**Kind:** bug  ·  **Severity:** low
**Challenged:** amended — the loop runs on the workspace scope's own (main) dispatcher, not a given one, since both
blocks publish workspace state and `ProjectFormatState`'s calls `onChanged` (which regenerates types) on the main
thread; `WorkspaceController.kt` is at its 500-line limit, and its `init` block calls `refreshProjectUpgrade()`, so
the refresh must be declared above it.
**Files:** `workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/ProjectFormatState.kt`,
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/WorkspaceController.kt`,
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/ConflatedRefresh.kt` (new),
tests: `workspace/src/test/.../ConflatedRefreshTest.kt` (new), `workspace/src/test/.../WorkspaceControllerTest.kt`

### Problem
Each call launches a coroutine of its own: `ProjectFormatState.refresh()` (`scope.launch { ... projectFormat.prepare() ... _status.value = status }`)
and `WorkspaceController.refreshProjectUpgrade()` (`scope.launch { _projectUpgrade.value = withContext(io) { upgrader.recordVersionIfUpToDate(); upgrader.check() } }`).
Two changes of `.kubriko/project.json` or the build files in quick succession (a git checkout, the template upgrade's
`onUpgraded`) run two `prepare()`s or two `recordVersionIfUpToDate()`s at once, both of which may write, and whichever
ends last wins, so an older status or upgrade can replace a newer one. `refreshScreenplay()` was in the finding too,
but `ScreenplayStore.refresh()` is `synchronized` and reads the folder inside the lock, so its results are already
ordered; leave it.

### Fix
`ConflatedRefresh(scope, block: suspend () -> Unit)`: a `Channel<Unit>(Channel.CONFLATED)` read by one loop launched
in `scope` on its own dispatcher (the main thread), which runs `block` for each request (rethrowing cancellation,
and handing any other `Exception` to the scope's `CoroutineExceptionHandler`, the workspace's
`unexpectedProblemHandler`, so one failure doesn't end the loop); `request()` is `trySend(Unit)`. The blocks keep
their `withContext(ioDispatcher)` for the file work and set their state on the main thread as now. A request made
while a run is under way runs once more after it, reading the files as they are then. Use it for both refreshes;
`ProjectFormatState.refresh` and `refreshProjectUpgrade` become `request()` calls, their bodies the blocks.
`playTargets.startRefresh()` stays as it is (`PlayTargetChoice` already orders its results with `LatestRequests`).
In `WorkspaceController`, declare the upgrade's `ConflatedRefresh` after `upgrader` and `_projectUpgrade` (which its
block reads, with `format`) and before the `init` block, which calls `refreshProjectUpgrade()`, and keep the file at 500 lines or fewer: the body moves into the property, so
the function shrinks to two lines.

### Tests
- `ConflatedRefreshTest`: `requestsDuringARunRunOnceMoreAfterIt`, `runsNeverOverlap`, `aFailingRunDoesNotEndTheLoop`.
- `WorkspaceControllerTest.twoFormatChangesInARowEndWithTheLatestStatus`.

## W8: Reuse the class files a reload of the Scene editor's classes finds unchanged

**Kind:** performance  ·  **Severity:** low
**Challenged:** amended — the cache keeps every class file's bytes for the workspace's life, where a loader now lets
each go once its class is defined, so the memory cost is stated and bounded to the latest reload's files; array
identity isn't observable from a test (`ProjectClassLoader.classFiles` is private), so the test uses a read seam.
**Files:** `scene-runtime/src/main/kotlin/com/pandulapeter/kubrikoCreator/sceneRuntime/ClassLoaderEntryPointLoader.kt`,
`scene-runtime/src/main/kotlin/com/pandulapeter/kubrikoCreator/sceneRuntime/ClassFileCache.kt` (new),
`scene-runtime/src/main/kotlin/com/pandulapeter/kubrikoCreator/sceneRuntime/CLAUDE.md`,
tests: `scene-runtime/src/test/.../ClassLoaderEntryPointLoaderTest.kt`

### Problem
Every reload (every type or source change while a Scene is open) reads every class file of every project output
folder into memory before loading (`ClassLoaderEntryPointLoader.classLoaderOf`):

```kotlin
private fun classFilesOf(folder: File) = folder.walkTopDown()
    .filter { it.isFile && it.extension == "class" }
    .associate { ... to it.readBytes() }
```

and copies every project jar. Incremental compilation rewrites only the classes that changed, so for a project with
thousands of classes (Tesselar) nearly all of that I/O repeats what the last reload read.

### Fix
`ClassFileCache` (owned by the loader instance, one per workspace): path → `(length, lastModified, bytes)`.
`classFilesOf` reuses the cached `ByteArray` when length and modification time match and reads otherwise, dropping
entries for files that are gone. The arrays are never written to (`ProjectClassLoader` only removes map entries), so
sharing them between loaders is safe; synchronize the cache, since loads run on the I/O dispatcher. Each walk
replaces the cache's contents with exactly the files it found, so it never holds more than one reload's class files;
that is the price (the size of the project's class output, held while the workspace is open, where today each loader
drops a class's bytes once it defines it), and the reason the cache belongs to the loader instance and goes with the
workspace. A rewrite within the file system's timestamp resolution that keeps the length would be missed: APFS,
NTFS, and ext4 keep sub-millisecond times and two builds never finish that close, so it is accepted (say so in a
KDoc line). Jars stay copied: the copy is what lets Windows replace them, and a project's own jars are few. fix-3's
W7 changes the same file's temporary folder; build on it.

### Tests
- `ClassFileCacheTest` (through an injected `read: (File) -> ByteArray` it counts):
  `anUnchangedClassFileIsNotReadAgain`, `aChangedClassFileIsRead`, and `aDeletedClassFileIsDropped`; and the existing
  `ClassLoaderEntryPointLoaderTest` still loads a class rebuilt between two loads with its new bytes.

## S16: Pause following the AI while the user is working in the editor

**Kind:** UX  ·  **Severity:** low
**Challenged:** amended — `FollowingAiSteps` lives in `ui/WorkspaceScreen.kt`, which is at its 500-line limit, so it
moves into a file of its own before it grows; going once idle needs a timer, which is named.
**Files:** `src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/WorkspaceScreen.kt` (`FollowingAiSteps` moves out),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/FollowingAiSteps.kt` (new),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/UserActivity.kt` (new),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/WorkspaceUiState.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/WorkspaceCenter.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/mcp/AiActivityBar.kt` (where the Follow switch is),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/CLAUDE.md`, `src/main/composeResources/values/strings.xml`,
tests: `src/test/.../ui/UserActivityTest.kt` (new), `src/test/.../ui/AiFollowingTest.kt`

### Problem
While Follow is on, `FollowingAiSteps` (`ui/WorkspaceScreen.kt`) switches the center to whatever the AI's newest step
changed, whatever the user is doing there:

```kotlin
if (!isAiEnabled || !isFollowing || target == currentSelection || controller.selection.isLeaveGuarded) return@LaunchedEffect
when (target) { is WorkspaceSelection.BlockType -> controller.selection.selectType(target.name) ... }
```

A user typing a Property value, dragging an Actor, or editing a page while the assistant works in another type has
the editor pulled away mid-keystroke.

### Fix
1. `UserActivity` (in `WorkspaceUiState`, tested with an injected clock): `onInput()` records the time; `isBusy(now)`
   is true within 3 s of the last input. The center (`WorkspaceCenter`) reports every key and pointer press through
   `onPreviewKeyEvent` and a `pointerInput` on `PointerEventPass.Initial`, consuming nothing.
2. `FollowingAiSteps` moves to `ui/FollowingAiSteps.kt` as it is (`WorkspaceScreen.kt` is exactly 500 lines), then:
   while busy, keep the target as `pendingFollow` instead of going; a `LaunchedEffect(pendingFollow, lastInput)`
   (`lastInput` as snapshot state in `UserActivity`) waits out the rest of the 3 s and goes to the newest pending
   target (only if it is still the newest change, and still not while `isLeaveGuarded`). The activity bar shows
   "Following paused while you work" with **Go there**, which goes at once.
3. `ui/CLAUDE.md` → The AI in the editor: one line on the pause.

### Tests
- `UserActivityTest`: busy right after input, idle after 3 s.
- `AiFollowingTest.aStepDuringInputIsFollowedOnceTheUserIsIdle` and `.onlyTheNewestPendingStepIsFollowed`.

## S17: Let the sidebar be walked with the keyboard

**Kind:** UX  ·  **Severity:** low
**Challenged:** amended — `SidebarRows` holds each tree's rows apart, and the module bands, group headers, and Kotlin
rows are emitted by `ProjectSidebar`'s list itself, so there is no flat list to walk; the order is gathered where the
`LazyColumn`'s items are emitted. F2 is shared with T17 (`editors.md`).
**Files:** `src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/ProjectSidebar.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/SidebarItem.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/SidebarRows.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/SidebarKeyboard.kt` (new),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/SidebarTree.kt`, `src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/CLAUDE.md`,
tests: `src/test/.../ui/SidebarKeyboardTest.kt` (new), `src/test/.../ui/ProjectSidebarTest.kt`

### Problem
The sidebar's rows are `Modifier.clickable` only (`SidebarItem.kt`); nothing in the sidebar handles arrow keys, and
the only key handled is Escape in the filter field. A keyboard user can't move from the filter into the tree, walk it,
open or close a folder, or open an item.

### Fix
1. `SidebarKeyboard` (pure): over the flat list of the rows the sidebar shows, in order, each as
   `(key, parentKey, isExpandable)`, `next(current, key)` for Up, Down, Home, End, Left (close an open row, else go to
   its parent), and Right (open a closed row, else go to its first child), using `SidebarTree.isExpanded` and
   `toggle`. `SidebarRows` keeps each tree's rows apart and the bands and headers are emitted by `ProjectSidebar`'s
   `LazyColumn` content directly, so that list is gathered while the content is built: each place that emits a
   focusable row's item also appends its entry to a list made per build, which the key handler reads.
2. The sidebar keeps a `focusedKey` in its state; the `LazyColumn` gets `focusable()` with an `onKeyEvent` that moves it,
   scrolls it into view (`LazyListReveal`'s helper), and draws the focused row with the hover background plus a 1 dp
   outline. Enter opens the item (the row's `onClick`), Shift+F10 and the context-menu key open its right-click menu,
   F2 starts renaming where the row offers it (T17 adds F2 to the sidebar too: whichever lands second reuses the
   first's handling). Down in the filter field moves focus to the first row.

### Tests
- `SidebarKeyboardTest`: every key on a small outline, at the top and bottom edges.
- `ProjectSidebarTest.arrowKeysMoveAndEnterOpens` (offscreen, key injection).

## W17: Write the last module, Play place, and sidebar choice before a closing workspace stops

**Kind:** bug  ·  **Severity:** low
**Challenged:** amended — the flushes go into W1's `WorkspaceClosing.kt`, not into `WorkspaceController.close()`.
**Files:** `workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/GameModuleChoice.kt`,
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/PlayTargetChoice.kt`,
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/SidebarFolderExpansion.kt`,
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/LatestValueSaver.kt` (new),
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/WorkspaceController.kt`,
tests: `workspace/src/test/.../LatestValueSaverTest.kt` (new), `GameModuleChoiceTest.kt`, `PlayTargetChoiceTest.kt`,
`SidebarFolderExpansionTest.kt`

**After:** W1 (both change `close()`).

### Problem
The three keep their choice through a conflated channel read by a loop in the workspace's scope, e.g.
`SidebarFolderExpansion`:

```kotlin
scope.launch(ioDispatcher) { ... for (choices in saves) { if (choices != written && store.write(...)) written = choices } }
```

`WorkspaceController.close()` cancels that scope without draining them, so a choice made just before closing (the
sidebar's expansion is saved as the sidebar leaves composition, during the close) is dropped, and the project reopens
as it was before.

### Fix
`LatestValueSaver<T>(scope, ioDispatcher, write: (T) -> Boolean)`: the channel and loop the three share now, plus
`suspend fun closeAndFlush()` that closes the channel (the `for` loop writes what is left and ends) and joins the loop.
Replace the three channels with it (the sidebar's read-before-write ordering stays: its loop starts writing only after
reading). Expose `internal suspend fun flush()` on each class; the close sequence (W1's `WorkspaceClosing.kt`, since
`WorkspaceController.kt` is at its 500-line limit) calls the three, inside
`withTimeoutOrNull(CLOSE_WRITE_TIMEOUT_IN_MILLISECONDS)` next to `awaitWritten()`, before `scope.cancel()`. A `save`
after closing is ignored (`trySend` fails on a closed channel).

### Tests
- `LatestValueSaverTest`: `closeAndFlushWritesTheLastValue`, `aSaveAfterClosingIsIgnored`.
- `SidebarFolderExpansionTest.aChoiceMadeJustBeforeClosingIsKept` (and the same for the other two).

## W10: Say which newer library it is when a project's classes don't link against Creator's

**Kind:** improvement  ·  **Severity:** low
**Challenged:** amended — the first design is chosen; its texts say "may", since a class that doesn't link is also one
compiled from older sources; an entry point that doesn't link names the libraries too; the verdict reaches `Open`
through `LoadResult.Loaded`; `SceneView.kt` is at 493 of 500 lines, so the creation of Actors moves to a file of its
own.
**Files:** `scene-runtime/src/main/kotlin/com/pandulapeter/kubrikoCreator/sceneRuntime/SharedLibraries.kt`,
`scene-runtime/src/main/kotlin/com/pandulapeter/kubrikoCreator/sceneRuntime/SceneEditingController.kt`,
`scene-runtime/src/main/kotlin/com/pandulapeter/kubrikoCreator/sceneRuntime/SceneEditingState.kt`,
`scene-runtime/src/main/kotlin/com/pandulapeter/kubrikoCreator/sceneRuntime/SceneView.kt`,
`scene-runtime/src/main/kotlin/com/pandulapeter/kubrikoCreator/sceneRuntime/SceneActorCreation.kt` (new),
`scene-runtime/src/main/kotlin/com/pandulapeter/kubrikoCreator/sceneRuntime/ClassLoaderEntryPointLoader.kt`,
`scene-runtime/src/main/kotlin/com/pandulapeter/kubrikoCreator/sceneRuntime/SceneProblem.kt`,
`scene-runtime/src/main/kotlin/com/pandulapeter/kubrikoCreator/sceneRuntime/CLAUDE.md`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/scenes/SceneInspector.kt` (and `strings.xml`),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/texts/SceneProblemTexts.kt`,
tests: `SharedLibrariesTest.kt`, `SceneEditingControllerTest.kt`, `SceneViewTest.kt`

### Problem
`SharedLibraries.check` refuses a project only for a newer major or minor of Compose or `kotlin-stdlib`. Every other
library Creator shares with the project's classes (`kotlinx-coroutines`, `kotlinx-serialization`, which every Actor's
saved state is read with, `kotlin-reflect`) loads whatever its version, with one console line per set of them
(`SceneStatus.NEWER_LIBRARIES`). That is on purpose and pinned: `SharedLibrariesTest.aNewerVersionOfAnotherLibraryOnlyWarns`
and `SceneEditingControllerTest.newerOtherLibrariesAreReportedOnceAndTheSceneOpens` both use a newer coroutines, and
the package's `CLAUDE.md` says "another newer shared library loads with a console warning".

When such a project does call what Creator's copy lacks, the `LinkageError` is swallowed where it lands, with nothing
pointing back at that console line: in `SceneView.createActor` the Actor becomes one that "couldn't be created" (the
hint, `scene_actor_not_created_hint`, blames a missing type or an outdated class), from `SceneView`'s creation it
fails the Scene with `SceneProblem.VIEW_FAILED` and the bare error text, and while the entry point loads
(`ClassLoaderEntryPointLoader`) it becomes `SceneProblem.ENTRY_POINT_NOT_LOADED` with no cause shown.

### Fix
Chosen: 1. The second design stays written down as the one not taken.

1. **Name the libraries where the failure shows.** Loading stays as it is. `SceneEditingState.Open` gets
   `newerLibraries: List<String>` (what `reportNewer` already formats), set by `open` and `update` from the verdict,
   which `LoadResult.Loaded` carries to them.
   `SceneView.createActor` notes the IDs of the Actors a `LinkageError` (not an `Exception`) left uncreated
   (`unlinkedIds`, beside `uncreatedIds`), and the inspector's hint for one of those, when `newerLibraries` isn't empty,
   is a second string naming them. A
   `LinkageError` reaching `onViewFailed` with newer libraries known fails with a new
   `SceneProblem.VIEW_FAILED_NEWER_LIBRARY` naming them (its English in the enum, its string in the app, mapped in
   `ui/texts`), and one thrown while the entry point loads names them the same way, as an argument of
   `ENTRY_POINT_NOT_LOADED`. The hint and the failures say "may": a class that doesn't link is also one compiled from
   older sources than those it uses, which Reload fixes, and nothing in the error says which, so the texts name the
   newer libraries and Reload both. `SceneView.kt` is at 493 of 500 lines: `createActor` and the two sets of IDs move
   to the new `SceneActorCreation.kt`.
2. **Gate the two libraries.** Add `org.jetbrains.kotlinx:kotlinx-coroutines-*` and `kotlinx-serialization-*` to
   `isGated()`, so a newer major or minor is `Verdict.Refused`. Small, but it takes the Scene editor away from every
   project one minor ahead, though both libraries keep their stable API binary compatible, so nearly all of those
   Scenes would have drawn; the two tests above and the `CLAUDE.md` line change with it.

### Tests
- Design 1: `SceneViewTest.anActorWhoseClassDoesntLinkIsToldFromOneThatThrew`,
  `SceneEditingControllerTest.theOpenSceneKnowsTheNewerLibraries` (also after an update swaps classes),
  `aViewThatDoesntLinkWithNewerLibrariesNamesThem`, and `anEntryPointThatDoesntLinkNamesTheNewerLibraries`; a snapshot
  of the inspector's hint.
- Design 2: `SharedLibrariesTest.aNewerMinorOfCoroutinesOrSerializationIsRefused`, a newer patch of them only warns.

## S12: Ask for files and folders in the system's own dialogs

**Kind:** UX  ·  **Severity:** medium
**Challenged:** amended — the first design is chosen for the folders on Windows and Linux; the look and feel is put
back only after the chooser closed, in a `finally`, with a test of it; a library wrapping the systems' dialogs is named
as the second design's cheaper form.
**Files:** `src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/FolderPicker.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/ResourceActions.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/screenplay/PageImageChoices.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/window/SystemFileDialogs.kt` (new),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/FileChoosing.kt` (new), their callers
(`ui/WelcomeScreen.kt`, `ui/NewProjectScreen.kt`, `ui/settings/CreatorSettingsDialog.kt`, `ui/SidebarActions.kt`,
`ui/screenplay/PageChunkField.kt`), `KubrikoCreatorApp.kt`, `src/main/kotlin/com/pandulapeter/kubrikoCreator/CLAUDE.md`,
tests: `src/test/.../ui/FileChoosingTest.kt` (new), `src/test/.../window/SystemFileDialogsTest.kt` (new)

### Problem
Every file and folder is asked for with a Swing `JFileChooser` that has no parent (`pickFolder`, `pickResourceFiles`,
`pickFrameFiles`, `pickImageFile`):

```kotlin
internal fun pickFolder(title: String, initialDirectory: File? = null): File? = JFileChooser(initialDirectory).run {
    dialogTitle = title
    fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
    if (showOpenDialog(null) == JFileChooser.APPROVE_OPTION) selectedFile else null
}
```

Creator never sets a Swing look and feel (nothing in it mentions `UIManager`), so the chooser is Java's Metal one on
every system: no sidebar of the user's places, no recent folders, no search, its own font. With a null parent it is
centered on the screen rather than the window, and can end up behind it. The four functions are called straight from
click handlers, so no test can click "Open" or "Add sprite" without opening a dialog; there is no seam yet.

### What was learned
`java.awt.FileDialog` is the system's dialog, but only partly, and differently on each system:

- **macOS:** native for files and, only while the system property `apple.awt.fileDialogForDirectories` is `"true"`,
  for folders (the property is global, so it is set around the one call and restored in a `finally`). A
  `FilenameFilter` works, and so does `isMultipleMode`.
- **Windows:** native for files, but a `FilenameFilter` is ignored there (the pattern goes into `file`, as
  `*.png;*.jpg`), and it can't pick a folder at all.
- **Linux:** the GTK dialog when GTK is there, otherwise the old Motif-like one; it can't pick a folder either.

So folders on Windows and Linux stay with `JFileChooser`, which is only bearable there under the system look and feel
(`UIManager.getSystemLookAndFeelClassName()`); setting that for the whole app is a change of its own to check, since
Compose's own dialogs and the JetBrains Runtime title bar live in the same Swing windows.

### Fix
Two designs for the folders on Windows and Linux, of which the first is chosen; the rest is common:

- A seam first: `FileChoosing` (`ui/FileChoosing.kt`), an interface with `folder(title, initialDirectory)`,
  `files(title, extensions, isMultiple)`, provided once near the root as `LocalFileChoosing` (`KubrikoCreatorApp.kt`
  gives the real one, made with the window as the dialogs' parent; the UI tests' default is one that fails the test
  when nothing was given). `pickFolder`, `pickResourceFiles`, `pickFrameFiles`, and `pickImageFile` become what the
  callers do with its answers (`resourceFilesAmong`, the frames' order), which stays tested as it is.
- `SystemFileDialogs` (`window/`), the real one: `FileDialog(window, title, LOAD)` for files on every system, with the
  extensions as a `FilenameFilter` and, on Windows, as the `file` pattern; for folders on macOS the same with the
  property. Which of the two a request takes is a pure function of the system's name and the request
  (`dialogKindOf(osName, isFolder)`), so the decision is tested without a dialog.
1. **`JFileChooser` under the system look and feel, for folders on Windows and Linux (chosen).** The look and feel
   is installed for that one chooser (`UIManager.setLookAndFeel` before it is made), with the window
   as its parent, and put back in a `finally` after the chooser closed, never before, since its popups and its New
   folder dialog are made while it is open. `UIManager.setLookAndFeel` is global, but only components made while it is
   set take it. Small, and nothing else changes its look.
2. **The system's own folder dialog there too:** `IFileOpenDialog` through JNA on Windows and the desktop portal
   (`org.freedesktop.portal.FileChooser`, or `zenity --file-selection --directory` where it is installed) on Linux.
   Native everywhere, but a new dependency and two more code paths nobody can check without those systems. A library
   that already wraps the three systems' dialogs would take the two code paths off Creator's hands; it is one more
   dependency of the app, weighed only if the first design's chooser turns out unbearable on Windows.

### Tests
- `SystemFileDialogsTest`: `foldersOnMacOsUseTheSystemsDialog`, `foldersElsewhereUseTheChooser`,
  `filesUseTheSystemsDialogEverywhere`, `onWindowsTheExtensionsAreThePattern`,
  `theFolderPropertyIsPutBackWhenTheDialogThrows`, and `theLookAndFeelIsPutBackWhenTheChooserThrows` (the dialog itself
  behind a lambda the test replaces).
- `FileChoosingTest`: Open on the welcome screen opens the folder the fake gives and does nothing when it gives none;
  Add sprite adds only the files that are sprites; frames come in the order of their numbers.

## S18: Give what the whole game shares a place of its own in the sidebar

**Kind:** UX  ·  **Severity:** low
**Challenged:** amended — the Game group is worth its header only with S22's Game map row in it, so the two decisions
go together; it sits where the Screenplay group does, keeps its open state by a key of its own, and joins the row
order S17 gathers.
**Files:** `src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/FolderTreeSection.kt` (`projectWideItems`),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/ProjectSidebar.kt` (`moduleSections`),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/SidebarState.kt` (`isCustomEventsSelected`),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/SidebarKeys.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/SidebarOutline.kt` and `SidebarRows.kt` (where the group's state
and rows are kept),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/CLAUDE.md` (The sidebar), `src/main/composeResources/values/strings.xml`,
tests: `src/test/.../ui/ProjectSidebarTest.kt`

### Problem
"Shared custom Blocks" and "Custom Events" are two fixed rows at the top of the Actor types group
(`folderTreeSection`):

```kotlin
if (group == FolderGroup.ACTOR_TYPES && isCreating) projectWideItems(groupKey, group, indent, state, actions)
```

Custom Events are sent and received by Manager types as well, so someone working on a Manager type has to look for them
under Actor types, and both rows scroll away with a long list of Actor types collapsed or filtered.

### What was learned
- The two rows are not alike. The shared custom Blocks are called by Actor types only (`BlockScope.of` adds
  `ProjectCustomBlocks.signaturesCalledBy` only when `definition is ActorTypeDefinition`, and their editor says "Every
  Actor type can call these as its own"), so their place under Actor types is accurate. Only Custom Events belong to
  every type.
- The finding's rename to "Custom Blocks" doesn't hold as written: that is the palette category of a type's own custom
  Blocks (`block_category_custom`), and "Shared" is the word that tells the project's from a type's. Outside the Actor
  types group the shorter name would also suggest that Manager types can call them.
- A project of one module has no band at all (`ui/CLAUDE.md` → The sidebar: "Modules show their groups under a band
  each (none in a project of one)"), and the group headers are all `FolderGroup`s with folders and a New entry, so
  there is no existing "whole game" place to move a row into: it has to be made.
- Whether the center shows the custom Events is kept in the Actor types group's `FolderTreeGroupState`
  (`isCustomEventsSelected`), which moves with the row.

### Fix
Three designs, of which the user chooses:

1. **A Game group (recommended):** a first group in the module holding the game, with a header like the others' but no
   folders and no New entry, holding fixed rows: Custom Events, and the Game map if S22 puts it in the sidebar. Shared
   custom Blocks stay under Actor types, the only types that call them. The rows keep their keys' form
   (`SidebarKeys`), are matched by the filter by their titles as now, and the group is left out while the filter
   matches none of its rows. The group goes where the Screenplay group goes: in the module holding the game only. With
   Custom Events alone it is a header over one row, so it is worth its header only if S22 puts the Game map there too;
   if S22's first design is chosen, the second design here is the one to take. The header's open state gets a key of
   its own in `SidebarKeys`, and the header and its rows join the row order S17 gathers (whichever lands second adds
   them).
2. **A row at the headers' level:** Custom Events as one row between Manager types and Scenes (`SidebarItem` with
   `isTopLevel`, as a document's row is). The smallest change, but a lone row among headers reads as a document.
3. **Leave both where they are** and show Custom Events at the top of Manager types too. Nothing moves, but one thing
   then has two rows, which the sidebar has nowhere else.

**Decision:** which of the three; and whether Shared custom Blocks keep their name (recommended, see above).

### Tests
- `ProjectSidebarTest`: Custom Events shows once, outside the Actor types group, in the module holding the game only;
  it is selected while the center shows the custom Events; the filter finds it by its title and hides its group
  otherwise; a module that isn't creating shows neither row; the group stays closed across a filter cleared, as the
  others do.

## S21: Tell the assistant's setup from the app's settings, and take Close project out of the toolbar

**Kind:** UX  ·  **Severity:** low
**Challenged:** amended — `WorkspaceScreenTest` waits for the AI panel by the title the chip replaces, so it waits for
the chip instead.
**Files:** `src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/assistant/AssistantHeaderActions.kt` (`SetupButton`),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/AiPanelHeader.kt` (`AssistantHeader`),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/WorkspaceToolbar.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/assistant/CLAUDE.md`, `src/main/composeResources/values/strings.xml`,
tests: `src/test/.../ui/assistant/AssistantPanelTest.kt`, `src/test/.../ui/AiPanelPartsTest.kt`,
`src/test/.../ui/WorkspaceToolbarTest.kt`

### Problem
1. With the AI panel open, the window shows two gears a few buttons apart: the toolbar's (`MenuIconButton` with
   `ic_settings`: Project settings and Kubriko Creator settings) and the AI panel header's (`SetupButton`):

   ```kotlin
   IconActionButton(
       modifier = anchor.modifier,
       icon = Res.drawable.ic_settings,
       label = stringResource(Res.string.action_assistant_setup, summary),
       onClick = anchor::open,
   )
   ```

   Which agent and model answer is only in that gear's tooltip, though it is what a user most wants to know before
   asking.
2. The toolbar ends in an X (`IconActionButton(icon = Res.drawable.ic_close, label = Res.string.action_close_project,
   …)`), in the window's corner, where it reads as closing a panel or the window; one click on it leaves the project.

### What was learned
- The setup stays a `Popover` (`ui/assistant/CLAUDE.md`: it grows to its widest row); only its button is in question.
  Its KDoc says the choices "rarely change, so they stay out of sight and are named in the button's tooltip", and that
  the buttons sit in the panel's header "rather than beside the conversation's title, which needs the room".
- The header's title, "Assistant" beside the AI icon, repeats what the panel's toggle already says, and is the only
  part of the header with room to give.
- S9 already gives Close project a home on every system (File → Close project on macOS, the title bar's menu button on
  Windows and Linux) and a shortcut, and S2's notice offers it where a project's folder is gone.
  `WorkspaceToolbarTest.theButtonsAtTheEndStayInPlaceWhileTheGameRuns` measures the X, and has to measure the gear
  once the X is gone.

### Fix
**The two gears,** three designs:

1. **A chip in place of the title (recommended):** the header reads `[✦ Claude Agent · Opus ▾]  [+] [⋮]`: the agent's
   name and the current choices (the `summary` the tooltip has now) as a `MenuButtonFace`-like chip that opens the same
   `Popover`, cut short with an ellipsis and never wrapping, in place of the "Assistant" title and the gear. The Game
   map's and the own tool's headers keep their titles.
2. **Another icon:** keep an icon-only button but not a gear (a new sliders drawable). The smallest change; the agent
   and model stay in a tooltip.
3. **The chip beside the composer's Send button,** as other assistants show their model. Nearest to where it matters,
   but the composer's row has the least room in a narrow panel.

**Close project,** three designs:

1. **With S9 (recommended):** the commit that gives S9's menus their Close project entry removes the toolbar's X, so
   it never has two homes or none. Until then it stays.
2. **Into the toolbar's gear menu** as a third, separated entry. Quick, but "Settings" then holds something that isn't
   one, and S9 would move it again.
3. **Keep the X and ask first.** S5 asks only while the assistant is working; asking always would slow down the one
   safe way of leaving.

**Decision:** one design for each half.

### Tests
- `AiPanelPartsTest`: the header names the agent and its choices, opens the setup on a click, and cuts a long model name
  short at a panel's narrowest width (snapshot); with AI features off nothing of it shows (`AiFeaturesOffTest` already
  renders the toolbar; add the header).
- `WorkspaceToolbarTest`: no "Close project" in the toolbar, and the buttons at its end stay in place while the game
  runs (measured on the gear).
- `WorkspaceScreenTest` waits for the panel by the chip's content description instead of the title "Assistant", and
  `AiPanelPartsTest` no longer expects that title.

## S22: Make the Game map easy to find, and give an empty conversation prompts to start from

**Kind:** UX  ·  **Severity:** low
**Challenged:** amended — each finding already shows where its subject is edited, with AI features off too, so only
the one list of them and the digest are out of reach; the recommended place for the map is a new center view, whose
files, reworded texts, and cost (the map no longer stays beside the editor it leads to) are named.
**Files:** `src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/AiPanelHeader.kt` (`MoreAiOptions`),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/assistant/AssistantPanel.kt` (`Hint`, 440 lines),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/assistant/StarterPrompts.kt` (new),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/WorkspaceUiState.kt` (`assistantDrafts`),
`src/main/composeResources/values/strings.xml`, tests: `src/test/.../ui/assistant/AssistantPanelTest.kt`,
`src/test/.../ui/AiPanelPartsTest.kt`, `src/test/.../ui/AiFeaturesOffTest.kt`; for the map in the center also
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/WorkspaceSelection.kt` and `SelectionController.kt`,
`ui/WorkspaceCenter.kt`, `ui/WorkspaceScreen.kt`, `ui/AiPanel.kt`, `ui/WorkspaceAiSidePanel.kt`,
`ui/gameMap/GameMapPanel.kt`, `ui/gameMap/CLAUDE.md`, `ui/ProjectSidebar.kt`, `ui/SidebarState.kt`, and
`src/test/.../ui/ProjectSidebarTest.kt`

### Problem
1. The Game map (the game's digest and its health findings) opens only from the AI panel's ⋮ menu (`MoreAiOptions`),
   under the title "What the AI knows about your game", so the one list of every finding and the game's digest are
   two clicks into a panel a user may never open, and out of reach with AI features off (each finding still shows
   where its subject is edited, `HealthHintsList`).
2. A conversation with nothing in it shows the agent's name and one sentence (`Hint(stringResource(Res.string.assistant_empty))`):
   "Ask for a change to your game, like a new character, a rule, or a Scene, or ask how something in it works." Nothing
   can be clicked, so a first-time user has to invent a first prompt.

### What was learned
- The finding's "Write the screenplay only in the overflow" doesn't hold: a game with no screenplay is offered it once
  by `ScreenplayOfferCard` at the top of the AI panel, and `ScreenplayReminder` offers it above the commit form. It
  stays in the ⋮ menu as the way back to it; nothing is owed there.
- What the user is writing to the assistant is kept per conversation in `WorkspaceUiState.assistantDrafts`
  (`cf427dfed`), so a starter that fills the composer writes there.
- The workspace's empty hint now says where the assistant is (fix-6); S9 rewords that hint again.

### Fix
**The Game map,** three designs:

1. **A button in the AI panel's header (smallest):** an `IconActionButton` with `ic_map` beside New conversation,
   leaving the ⋮ menu to the rarely used entries. It stays an AI surface, hidden with AI features off.
2. **A row in the sidebar's Game group (recommended, with S18's first design):** the map opens in the center, where its
   lists have room, titled "Game map", and stays with AI features off, since the digest and the findings are the
   workspace's (`GameMapState`); the AI panel's menu entry then leads to the same place. It needs a
   `WorkspaceSelection.GameMap` (and `SelectionController` opening it), the map drawn by `ui/WorkspaceCenter.kt` from a
   flow `ui/WorkspaceScreen.kt` (491 lines, so the wiring is one argument) hands on in place of the AI panel's,
   `AiPanelView.GAME_MAP` and its header branch removed, a layout of `GameMapPanel` for the center's width, and its
   texts reworded for a user without AI (`game_map_title` is "What the AI knows about your game", and `game_map_hint`
   and `game_map_description` speak of conversations). Its cost: the map no longer stays beside the editor it leads
   to, so every click on a type or Scene leaves it, and the way back is its sidebar row.
3. **A side panel of its own** with a toolbar toggle beside Search. Always one click away, but one more toggle in a
   toolbar that is already full at narrow widths.

**The first prompts,** three designs:

1. **Examples that fill the composer (recommended):** under the hint, three or four quiet rows (`StarterPrompts`), such
   as "Add a player that moves with the arrow keys", "Explain how this game works", and "What should I do next?"; a
   click writes the text into the conversation's draft and focuses the composer, so the user reads, changes, and sends
   it. Nothing is sent by a click.
2. **The prepared actions as buttons:** Write the screenplay, Continue the writers' room, and Plan a feature from the ⋮
   menu, shown in the empty conversation too. No new texts, but they are about the screenplay only, and each sends a
   long prompt at once.
3. **Prompts that follow the project:** an empty project is offered a first Scene, one with findings "Fix what the Game
   map lists". The most helpful and the most work, and it can grow out of the first design later.

**Decision:** one design for each half.

### Tests
- `AssistantPanelTest`: an empty conversation lists the starters; a click puts the text into that conversation's draft
  and sends nothing; a conversation with a message shows none; the starters join `AiFeaturesOffTest`.
- For the Game map, by the design chosen: `AiPanelPartsTest` (the header's button opens the map) or
  `ProjectSidebarTest` (the row opens it, with AI features off too).

## S28: Name the interface sizes so the default doesn't read as shrunk, on one line

**Kind:** UX  ·  **Severity:** cosmetic
**Challenged:** amended — a `FlowRow` can't place the control (the label's column is weighted and holds the
description), so `SettingsRow` measures it in a `Layout` of its own; `AiFeaturesOffTest` clicks "100%" for the scale
1.0, which the first two designs rename.
**Files:** `src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/settings/CreatorSettingsDialog.kt` (`AppearancePage`,
`SegmentedChoice`, `interfaceScaleLabel`), `src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/settings/SettingsRow.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/settings/CreatorSettings.kt` (`interfaceScales`),
`src/main/composeResources/values/strings.xml`, tests: `src/test/.../ui/settings/CreatorSettingsDialogTest.kt` (new)

### Problem
On Creator settings' Appearance page (`build/ui-snapshots/creator-settings.png`):

1. The label "Interface size" wraps onto two lines, as no other row's does: `SettingsRow` gives the label what the
   control leaves, and the five segments (75%, 85%, 100%, 115%, 130%) take most of the page's width.
2. The size Creator starts at is labelled "85%" (`DEFAULT_INTERFACE_SCALE`, a share of Material's own sizes), so a new
   user reads the app as shrunk and "100%" as the real size, which is a phone's.

### What was learned
- The scales are saved as they are (`"interfaceScale": 0.85` in `settings.json`) and a saved one is snapped to the
  closest step (`CreatorSettingsStore.closestInterfaceScale`), so other steps keep every saved choice close by; only
  the labels are free.
- `SettingsRow` is shared by every settings page, and its label column holds the long descriptions too, which have to
  wrap, so the label can't simply be kept from wrapping there.
- `SegmentedChoice`'s segments share the width of the widest one, so longer names widen all five.

### Fix
**The names,** three designs:

1. **Percentages of Creator's own size (recommended):** `interfaceScaleLabel` divides by `DEFAULT_INTERFACE_SCALE`, so
   the steps read 88%, 100%, 118%, 135%, 153%, and the default is 100%. Nothing saved changes. The numbers aren't
   round; rounding them to 90, 100, 120, 135, 155 would name sizes Creator doesn't draw.
2. **Round steps of Creator's own size:** the steps themselves become 0.85 × (90%, 100%, 115%, 130%, 150%), labelled
   so. Round numbers, but a saved 0.75 or 1.0 snaps to a slightly different size once.
3. **Words:** Compact, Default, Large, Larger, Largest (string resources). Friendliest, and the widest: five such
   segments don't fit the row, so the choice becomes a `MenuButton`, which hides the other sizes behind a click.

**The line:** with the first or second design the segments stay as wide as now, so the label needs the room: the
Appearance page's two rows put a wide control under its label rather than beside it once both don't fit on a line (a
small `Layout` in `SettingsRow` that measures the control first and puts it under the label when what it leaves is
narrower than the label's own one-line width, the description not counted, so the other pages' rows, whose controls
are narrow, stay as they are; a `FlowRow` can't do it, since the weighted label column never asks for more than its
longest word, and unweighted every described row's control would drop below), rather than
shortening the label to something that no longer says what is sized.

**Decision:** one of the three names.

### Tests
- `CreatorSettingsDialogTest`: the default size's segment reads as the design chosen and is the selected one; the
  label "Interface size" is on one line (its height equals Theme's) at the dialog's smallest width; picking a size
  still sends its saved scale. The snapshot `creator-settings` (`AiFeaturesOffTest`) is looked at.
- `AiFeaturesOffTest` clicks the segment of scale 1.0 by its new label ("118%" under the first design) and still
  expects `1f`.

## W19: Read what a game played through the Gradle session task prints in the encoding it prints in

**Kind:** bug  ·  **Severity:** low
**Challenged:** amended — the first step says what reaches the fallback and what deleting it takes with it
(`SessionController.play`'s default and the tests that play through it); whether a game JVM older than Java 19 reads
the properties is checked first, for `GameLaunch.command` too.
**Files:** `gradle-session/src/main/resources/kubriko-creator-session.init.gradle.kts`,
`gradle-session/src/main/kotlin/com/pandulapeter/kubrikoCreator/session/GameLaunch.kt`,
`gradle-session/src/main/kotlin/com/pandulapeter/kubrikoCreator/session/GameLaunchPreparation.kt`,
`gradle-session/src/main/kotlin/com/pandulapeter/kubrikoCreator/session/SessionInitScript.kt`,
`gradle-session/src/main/kotlin/com/pandulapeter/kubrikoCreator/session/CLAUDE.md`,
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/SessionController.kt`, `GameBuilds.kt`,
`CreatorTaskRunner.kt`, and `WorkspaceRunner.kt`, `workspace/src/test/.../workspace/SessionControllerTest.kt`, tests below

### Problem
A game Creator starts itself prints in UTF-8, since `GameLaunch.command` adds `-Dstdout.encoding=UTF-8` and
`-Dstderr.encoding=UTF-8` after the `run` task's own arguments and `GameProcess` reads its output as UTF-8
(`GameProcessTest.theGamePrintsInTheEncodingItsOutputIsReadIn`). The fallback doesn't: when the classpath file has no
`launch.` lines (`GameBuilds` answers `GameLaunchPreparation.Unavailable`), `SessionController.play` runs the init
script's `kubrikoCreatorSession` task, a `JavaExec` that gets only the `run` task's arguments:

```kotlin
tasks.register<JavaExec>("kubrikoCreatorSession") {
    …
    jvmArgs(run.jvmArgs ?: emptyList<String>())
```

There the game's output takes three steps to the console: the game prints bytes in its own `stdout.encoding` (the
system's encoding when its output is no terminal, so a Windows code page), the Gradle daemon turns them into text
with its own default charset, and the Tooling API hands that text to Creator's `LineOutputStream`, which reads UTF-8.
Where the first two differ (Windows, with the daemon on UTF-8), every accented letter a game prints or logs to
standard output is garbled in the console. The session's own messages are not affected: they go through the socket,
UTF-8 on both ends.

Not verified: that the daemon decodes a `JavaExec`'s output with `Charset.defaultCharset()` (read from Gradle's
`LineBufferingOutputStream`, from memory), and when a real project reaches the fallback at all (its `run` task needs
a main class for the session task itself to work, and then the classpath task writes the `launch.` lines).

### Fix
1. The fallback runs when the classpath file has no `launch.` lines, which the classpath task leaves out only when
   `run` has no Java launcher or no main class (`launch = if (java.get().isEmpty() || mainClass.get().isEmpty())`).
   Without a main class the session task fails too (`args("play", run.mainClass.get())`), so only a `run` task without
   a launcher reaches a fallback that could work; confirm with the template projects' Gradle that
   `JavaExec.javaLauncher` always has a value there. If so, delete the fallback rather than fix it:
   `GameLaunchPreparation.Unavailable`, the `kubrikoCreatorSession` task, `SessionInitScript.SESSION_TASK_NAME`,
   `CreatorTaskRunner`'s `isSession`, and the default `prepareLaunch = { Unavailable }` of `SessionController.play`
   (`WorkspaceRunner`'s default `startSession` and `SessionControllerTest`'s `play(` calls go through it, so they get
   a fake launch). A classpath file without `launch.` lines is reported as the failure it then is.
2. Otherwise make the game print in what the daemon reads: in the task,
   `systemProperty("stdout.encoding", java.nio.charset.Charset.defaultCharset().name())` and the same for
   `stderr.encoding`, evaluated in the daemon, after the `run` task's arguments so they win. UTF-8 fixed there would be
   wrong for a daemon that isn't on UTF-8.
3. Either way, check whether a game JVM older than Java 19 reads `stdout.encoding` and `stderr.encoding` at all (a
   game on a Java 17 toolchain printing an accented line through `GameProcess`). If it doesn't, the older
   `sun.stdout.encoding` and `sun.stderr.encoding` go beside them, in `GameLaunch.command` too.
4. `GameLaunch.command`'s KDoc and the package's `CLAUDE.md` say which path prints in what.

### Tests
- `SessionInitScriptTest`: the session task sets both properties (the script's text, as its other tests read it), or
  the task is gone.
- `ProjectTemplateIntegrationTest` (opt-in): a game played through the session task with the daemon started on
  `-Dfile.encoding=ISO-8859-1` logs an accented line that arrives whole.

## W20: Read the Scene editor's classpath file before the next build can write it, and say why it couldn't be read

**Kind:** bug  ·  **Severity:** low
**Challenged:** amended — the Scene controller is the only writer of its classpath file, so a lock of its own around
the build and the read is chosen, with no change to what `SceneClassesBuild` hands on; the play and reload builds'
reads of their own files are named and left.
**Files:** `scene-runtime/src/main/kotlin/com/pandulapeter/kubrikoCreator/sceneRuntime/SceneEditingController.kt`
(`buildAndLoad`, `readClasspath`),
`scene-runtime/src/main/kotlin/com/pandulapeter/kubrikoCreator/sceneRuntime/SceneProblem.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/texts/SceneProblemTexts.kt`, `src/main/composeResources/values/strings.xml`,
tests below

### Problem
1. Every build of the Scene editor's classes writes the same file (`SessionInitScript.classpathFileOf`), and
   `CreatorTaskRunner` keeps those builds from overlapping (`classpathBuildLock`). The file is read, and then
   deleted, after the lock is released:

   ```kotlin
   val isBuilt = classes.runTask(SessionInitScript.CLASSPATH_TASK_NAME, mapOf(…, "kubrikoCreatorClasspathFile" to classes.classpathFile.absolutePath))
   val classpath = if (isBuilt) withContext(ioDispatcher) { readClasspath(classes.classpathFile) } else null
   ```

   ```kotlin
   private fun readClasspath(file: File) = try {
       ProjectClasspath.parse(file.readText())
   } catch (_: Exception) {
       null
   } finally {
       file.delete()
   }
   ```

   A second build can already wait for the lock while the first runs (`prepare()` followed by `reload()`, or `update()`
   after a change), and starts the moment the first returns. Its task has to finish between the first build's
   `readText` and `delete` for the delete to take the second build's file, which then reads nothing and fails the
   Scene with `CLASSPATH_NOT_READ`; a Gradle task takes far longer than that gap, so this needs a starved IO thread,
   but nothing rules it out. On Windows a read overlapping the next write can also fail either of them.
   `GameBuilds.prepareLaunch` and `buildProjectClasses` read their own files after the lock too and never delete them,
   so a build that succeeded without writing would be read as the build before it; they are left, since the same init
   script writes all three.
2. `SceneProblem.CLASSPATH_NOT_READ` says only that the classes couldn't be read: `readClasspath` swallows the
   exception, and the file is gone by the time anyone could look at it, so neither the cause (missing, unreadable, not
   a classpath) nor the path reaches the console.

### Fix
Several designs are reasonable; the first is chosen:

0. **A lock in the controller (chosen):** `SceneEditingController` holds a `Mutex` around the classpath task and the
   read and delete of its file. Only this controller builds into `classpathFileOf`, so nothing else has to know;
   `SceneClassesBuild` and `CreatorTaskRunner` stay as they are. A load cancelled while it reads still holds the lock
   until its read and delete finished (`withContext` returns only then). Its cost: a build waiting here isn't counted
   in `runningBuilds` until it starts, while the one it waits for is.
1. **Read under the build's lock:** `SceneClassesBuild` gains `suspend fun buildClasspath(): ClasspathBuild`
   (built and read, built but not read with the cause, or not built) in place of `classpathFile` and the
   `runTask` call for the classpath task; `WorkspaceSceneClasses` implements it through a new
   `CreatorTaskRunner.run` overload that takes what to do with the lock still held after a successful build, where the
   file is read on the IO dispatcher and deleted. `SceneEditingController.buildAndLoad` keeps only the verdicts.
2. **A file per build:** the controller passes a fresh file name (a counter beside the project's hash, in the same
   settings folder) for every build, and deletes its own after reading. No contract change, but a Creator that is
   killed leaves files behind, so `SessionInitScript` would have to sweep them when a workspace opens.
3. **Never delete:** the file is overwritten by every build. Smallest, but a build that succeeds without writing (an
   init script that is out of date) would then load the classpath of an earlier build without a word.

With any of them, `CLASSPATH_NOT_READ` gets the file's path and the cause as arguments (the exception's text, "the
file is missing", or "it isn't a classpath"), shown in the console entry and the Scene's notice, as `VIEW_FAILED`
shows its exception.

### Tests
- `SceneEditingControllerTest`: `aBuildWhoseClasspathCantBeReadSaysSoRatherThanThatTheBuildFailed` also expects the
  path and the cause among the arguments, for a missing file and for one that isn't a classpath; a second build
  queued behind the first starts only once the first read its classpath (the fake holds the first read at a gate and
  counts the builds started, on the injected dispatchers, with `awaitIdle`).

## S29: Let a logout or restart that asked Creator to quit go on once Creator has quit

**Kind:** bug  ·  **Severity:** low
**Challenged:** amended — the JDK hands a second request the response it already holds, so a second one is ignored
rather than cancelling the first; a quit that has to ask is cancelled at once, so `leaving` keeps its one callback and
no dialog can leave an answer held; the process ends through `performQuit()`, which is `System.exit(0)`.
**Files:** `src/main/kotlin/com/pandulapeter/kubrikoCreator/window/SystemQuit.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/AppQuit.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/KubrikoCreatorApp.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/CLAUDE.md`, tests: `src/test/kotlin/com/pandulapeter/kubrikoCreator/AppQuitTest.kt`

**Waits for:** S9 (both change what `KubrikoCreatorApp.kt` wires up).

### Problem
The macOS quit handler refuses every quit the system asks for, and then quits by itself:

```kotlin
desktop.setQuitHandler { _, response ->
    response.cancelQuit()
    if (EventQueue.isDispatchThread()) quit() else EventQueue.invokeLater(quit)
}
```

For Quit from the app menu or the Dock that is right: Creator shuts down in order and exits. For a logout, restart, or
shutdown, `cancelQuit()` also cancels that: macOS reports that Kubriko Creator interrupted it, Creator quits a moment
later, and the user has to ask for the logout again.

### What was learned
- The answer the system waits for is `QuitResponse.performQuit()`, which under the default strategy ends the JVM
  itself (`System.exit(0)` in the JDK's `_AppEventHandler.performQuit`) and doesn't return, where `AppQuit.exit` is
  Compose's `exitApplication()`.
- `AppQuit.leaving` runs `proceed` or never calls back at all when the user keeps the project open (the sprite
  editor's dialog, S5's assistant dialog), so `AppQuit` can't tell a kept project from a dialog still open.
  `SelectionController.leaveGuard` is also what a change of selection asks, and a dialog closed by the window's
  recovery (`closeDialogs()`) calls nothing back, so a callback for "kept" threaded through them would still leave a
  held response unanswered there, and the logout waiting until macOS gives up on Creator.
- A second system quit may arrive while a response is held; the JDK hands the handler the response it already holds
  (`_AppEventHandler.obtainQuitResponse` returns the pending one), so cancelling "the older one" would cancel the only
  one there is.
- Nothing here can be exercised without a window and a real logout, so the handler has to stay a guarded call that
  only passes the response on, with the order of answers tested through `AppQuit`.

### Fix
1. `AppQuit.request` takes an optional `SystemQuitAnswer` (a two-function interface of the root package: `proceed()`
   and `cancel()`, so `AppQuit` and its test never see AWT). When `leaving` runs `proceed` before it returns, the
   answer is held and given `proceed()` after `shutdown`, also when `shutdown` throws, in place of `exit`. When
   `leaving` returns without having run it (a dialog asks), the answer is given `cancel()` at once: the logout is
   interrupted because Creator needs a decision, and a later Discard or Stop and leave quits as the window's close
   button does. So `leaving` keeps its one callback, no dialog can leave a held answer behind, and S5's
   `LeavingGuard` needs nothing for this. A second system request while an answer is held brings the same
   `QuitResponse`, so it is ignored, never cancelled.
2. `handleSystemQuit` only wraps the `QuitResponse` (`performQuit` and `cancelQuit`) and passes it to `quit` on the UI
   thread, as it passes the request now.
3. A system quit ends the process through `QuitResponse.performQuit()`, which is `System.exit(0)` under the default
   strategy and doesn't return; `exitApplication()` stays the end of every other quit.
4. `CLAUDE.md` (the app's): the quitting line says a system quit is answered once the app has shut down, or cancelled
   at once when leaving the project has to ask.

### Tests
- `AppQuitTest`: `aSystemQuitIsAnsweredOnlyAfterTheShutdown`, `aSystemQuitIsAnsweredAfterAShutdownThatThrows`,
  `aSystemQuitThatHasToAskIsCancelledAtOnce`, `aSecondSystemQuitWhileOneIsHeldAnswersOnce`, and the window's close
  button (no answer) behaves as now.

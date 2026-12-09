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
`KubrikoCreatorApp.kt`); S4 reads the `AssistantController.isWorking` S5 adds.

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
**Files:** `src/main/kotlin/com/pandulapeter/kubrikoCreator/KubrikoCreatorApp.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/LeavingGuard.kt` (new),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/AssistantBusyDialog.kt` (new),
`ai/src/main/kotlin/com/pandulapeter/kubrikoCreator/ai/assistant/AssistantController.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/CLAUDE.md`, `src/main/composeResources/values/strings.xml`,
tests: `src/test/kotlin/com/pandulapeter/kubrikoCreator/LeavingGuardTest.kt` (new), `ai/src/test/.../AssistantControllerTest.kt`

**Waits for:** fix-5's S1 (the quit handler joins the same leaving path) and S5 quitting screen.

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
2. `LeavingGuard` (app root package, a plain tested class): `fun leave(workspace: AppScreen.Workspace?, proceed: () -> Unit)`
   runs the sprite editor's guard (`selection.leaving`) and then, if `isWorking`, sets
   `pendingLeave: StateFlow<(() -> Unit)?>` instead of proceeding. `confirm()` stops the turns
   (`AssistantChat.stop()` on each busy chat, through a new `AssistantController.stopAll()`) and proceeds; `dismiss()`
   clears it. `KubrikoCreatorApp.leaving` and the close request use it.
3. `AssistantBusyDialog` (a `CreatorDialog`): "The assistant is still working", body "Leaving the project stops its
   turn; what it changed so far stays, and can be reviewed after reopening the project in Version control.", buttons
   **Stop and leave** and **Keep working** (default, Escape). Strings in `strings.xml`.
4. Only leaving the project asks; selecting another type or Scene (`SelectionController.leaving`) never does.

### Tests
- `LeavingGuardTest`: `leavingWhileIdleProceeds`, `leavingWhileWorkingWaitsForConfirm`, `dismissKeepsTheProject`,
  `theSpriteGuardAsksFirst`.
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
   hasPermissionRequest, hasQuestion)`; the screen combines `assistant.isWorking` (added by S5; add it here if S5 has
   not landed), every chat's `permissionRequest`, and `controller.commands.context.questions.pending` (which an outside MCP client's `ask_user` fills too).
2. `PanelToggles` takes it: `NEEDS_ANSWER` draws a small accent dot on the AI icon's corner (fading in with
   `CreatorMotion`) and the tooltip "The assistant is waiting for your answer"; `WORKING` a slow, calm pulse of the
   icon's alpha and "The assistant is working". The MCP tint stays, since it is the other half of the toggle's meaning.
3. `UserAttentionRequest`: when attention turns `NEEDS_ANSWER` while the window isn't focused, call
   `Taskbar.getTaskbar().requestUserAttention(true, false)` if `Taskbar.isTaskbarSupported()` and
   `isSupported(Taskbar.Feature.USER_ATTENTION)` (the Dock bounces once on macOS, the taskbar flashes on Windows).
4. Nothing shows while AI features are off (`LocalIsAiEnabled`); add the toggle to `AiFeaturesOffTest`.

### Tests
- `AssistantAttentionTest`: the three states, and a question winning over working.
- `WorkspaceToolbarTest.theAiToggleShowsADotWhileAnAnswerIsAwaited` (snapshot).

## S7: Keep the window's place and size, and fit the first one to a small screen

**Kind:** UX  ·  **Severity:** medium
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
   `WindowState` from `initialWindow`, and save it with `snapshotFlow { windowState.placement, position, size }`
   debounced by 500 ms, and once more in the close request before `graph.shutdown()`.

### Tests
- `WindowBoundsTest`: `theDefaultFitsA1366By768Screen`, `aSavedWindowOnAScreenIsKept`,
  `aSavedWindowOnAScreenThatIsGoneFallsBackToTheDefault`, `aSavedWindowLargerThanItsScreenIsShrunk`.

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

**Waits for:** fix-5's S8 (`isPrimaryModifier`: Meta on macOS, Ctrl elsewhere) and S1 (`Desktop` handlers).

### Problem
Creator has no menu bar (no `MenuBar` anywhere), no Settings entry in the macOS app menu (no
`Desktop.setPreferencesHandler`), and only the undo and search shortcuts (`HistoryShortcuts.kt`,
`SearchShortcuts.kt`). Play, Stop, Close project, and Settings take the mouse, and nothing on screen names any
shortcut, so quick open (Cmd/Ctrl+P or Shift twice) is found only by accident.

### Fix
1. `AppShortcuts`: one table of `AppShortcut(key, isShift, action)` read through `isPrimaryModifier` and handled
   by one `onPreviewKeyEvent` on the workspace (beside `searchShortcuts`): Play (primary+R), Stop (primary+Shift+R),
   Settings (primary+comma), Close project (primary+W), and the existing undo, redo, filter, quick open, and find. Its `label(shortcut)` gives "⌘R" on macOS
   and "Ctrl+R" elsewhere.
2. `WithTooltip` and `IconActionButton` take an optional `shortcut: String?` shown after the label in a quieter
   color; the toolbar's Play, Stop, the panel toggles, and the sidebar's filter pass theirs. The workspace hint
   mentions quick open with its shortcut.
3. **macOS:** `CreatorMenuBar` (`FrameWindowScope.MenuBar` from `androidx.compose.ui.window`, available on
   `SwingWindow`'s scope) with File (New project, Open…, Close project), Edit (Undo, Redo), View (Quick open, Find in
   project, the panels), and Run (Play, Stop), each item's `shortcut` taken from the same table so the menu shows
   them; `System.setProperty("apple.laf.useScreenMenuBar", "true")` in `main` before AWT starts, so the bar is the
   system's and leaves the extended title bar alone. `Desktop.getDesktop().setPreferencesHandler` and
   `setAboutHandler` open Settings and the about text.
4. **Windows and Linux:** an in-window `JMenuBar` would sit under the extended title bar, so the same entries go into
   a ⋮ menu button at the title bar's start (`MenuIconButton`), with the shortcuts shown beside each entry.

**Decision:** the Windows and Linux menu as a title-bar menu button (recommended, keeps the extended title bar) or a
classic menu bar row under it.

### Tests
- `AppShortcutsTest`: every action has one shortcut, none collides with another or with the search and history ones,
  and labels read "⌘R" / "Ctrl+R".
- `WorkspaceToolbarTest.playsTooltipNamesItsShortcut` (snapshot of the tooltip).

## S10: Say what creating a project is doing, and for how long, instead of a bare spinner

**Kind:** UX  ·  **Severity:** medium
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
   `addProgressListener(listener, setOf(OperationType.FILE_DOWNLOAD))` and reports a `FileDownloadProgressEvent`'s
   received bytes over the download's total size (as `fraction`, null when unknown) and its file name (`detail`).
   Calls arrive on Gradle's threads: `AppController` hands them to the main thread through a `MutableStateFlow` it
   conflates.
2. `AppScreen.CreatingProject` gains `progress: CreationProgress?` and `startedAt`; `AppScreen.Opening` gains
   `isWaitingForPreviousProject` (true while `awaitClosing()` runs).
3. `ProgressScreen` takes an optional `detail: String?`, `fraction: Float?` (a determinate `LinearProgressIndicator`
   when given), and `elapsedSeconds: Int?` ("12 s", updated each second while shown). `CreatingProjectScreen` shows the
   step's text, the detail, and the time; opening shows "Waiting for the previous project to close" while it does.
4. Belongs next to `12-installing-creator.md`'s first-run downloads with progress; this item covers only project
   creation and opening, and that plan's setup screen should reuse `ProgressScreen`'s new parameters.

### Tests
- `ProjectGeneratorTest.reportsEachStepInOrder` (a fake `WrapperInstaller` reporting a download fraction).
- `AppControllerCreationTest.theCreatingScreenFollowsTheProgress`.
- `CreatingProjectScreenTest`: snapshots with a step only and with a download fraction.

## S24: Let the console's whole text be copied

**Kind:** UX  ·  **Severity:** low
**Files:** `src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/Console.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/ConsoleText.kt` (new),
`ui-components/src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/components/Clipboard.kt` (read for its helper),
`src/main/composeResources/values/strings.xml`, tests: `src/test/.../ui/ConsoleTest.kt`

### Problem
The console wraps its `LazyColumn` in a `SelectionContainer` (`ui/Console.kt`). A lazy list composes only the rows in
view, so a selection dragged past the visible rows loses the ones scrolled away, and Cmd/Ctrl+C copies only what is
still composed: a long build failure can't be copied whole, which is what a user pastes into an issue or a chat.

### Fix
1. `consoleText(lines, texts)`: every entry's text, one per line, built from the same `ConsoleEntry.text()` the rows
   show (move that function's mapping into a non-Composable form taking resolved strings, so both use it).
2. A **Copy all** `IconActionButton` in the console header beside Clear (the app's `ic_copy`), and a right-click menu on each row (`RightClickMenu`) with **Copy line** and **Copy all**,
   through `Clipboard.kt`'s helper. Keep the `SelectionContainer` for selecting within what is in view.

### Tests
- `ConsoleTest.copyAllCopiesLinesScrolledOutOfView` (a list longer than the height; the clipboard text holds the
  first and last lines) and `.copyLineCopiesOnlyThatLine`.

## S11: Make a build problem in the console lead to its place and to the assistant

**Kind:** UX  ·  **Severity:** medium
**Files:** `foundation/src/main/kotlin/com/pandulapeter/kubrikoCreator/console/ConsoleEntry.kt`,
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/CreatorTaskRunner.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/Console.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/WorkspaceConsole.kt`,
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/ProblemOpening.kt` (new),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/WorkspaceUiState.kt`,
`ai/src/main/kotlin/com/pandulapeter/kubrikoCreator/ai/assistant/AttentionChip.kt` (read; reused),
`src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/CLAUDE.md`, `src/main/composeResources/values/strings.xml`,
tests: `workspace/src/test/.../CreatorTaskRunnerTest.kt`, `src/test/.../ui/ConsoleTest.kt`,
`src/test/.../ui/ProblemOpeningTest.kt` (new)

**After:** S24 (the row's right-click menu).

### Problem
A compiler error reaches the console as `ConsoleEntry.Problem(message, location: String?)`, the location joined into
plain text (`CreatorTaskRunner.toConsoleEntry`: `listOfNotNull(path, line, column).joinToString(":")`), and is drawn
as plain monospace text. The user can't click through to the file, the type whose generated code failed, or ask the
assistant about this particular error (the AI panel's chip offers only the latest problem).

### Fix
1. `ConsoleEntry.Problem` gains `path: String?`, `line: Int?`, `column: Int?` (the relative path as the runner computes
   it); `location` stays, derived from them, for `Failing` and the AI.
2. `ProblemOpening` (tested, off the main thread): a path under the generated package (`BlockTypes.codeLocation`'s
   generated directory) whose file name is a block-built type's → select that type (`controller.selection.selectType`);
   a Scene file → open the Scene; any other file → `openInSystemEditor` on the I/O dispatcher, as
   `UsageOpening` does for Kotlin files.
3. In `Console`, a `Problem`'s location is drawn as a link (primary color, underline on hover, pointer cursor) that
   calls it. Its right-click menu (from S24) adds **Ask the assistant to fix this**, shown only while AI features are
   on: it opens the AI panel with that problem as its attention chip (`AttentionChip.Problem(message, location)`) and
   the draft "Fix this build error." through `WorkspaceUiState`, leaving the sending to the user.

### Tests
- `CreatorTaskRunnerTest.aProblemKeepsItsPathLineAndColumn`.
- `ProblemOpeningTest`: generated file → type, Scene → Scene, other → system editor.
- `ConsoleTest.aProblemsLocationIsALink` and `AiFeaturesOffTest` for the new menu entry.

## W9: Run the format and template checks one at a time, the newest result last

**Kind:** bug  ·  **Severity:** low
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
`ConflatedRefresh(scope, dispatcher, block: suspend () -> Unit)`: a `Channel<Unit>(Channel.CONFLATED)` read by one
loop launched in `scope`, which runs `block` for each request (catching and reporting `Exception` through the scope's
handler, so one failure doesn't end the loop); `request()` is `trySend(Unit)`. A request made while a run is under way
runs once more after it, reading the files as they are then. Use it for both refreshes; `ProjectFormatState.refresh`
and `refreshProjectUpgrade` become `request()` calls, their bodies the blocks. `playTargets.startRefresh()` stays as
it is (`PlayTargetChoice` already orders its results with `LatestRequests`).

### Tests
- `ConflatedRefreshTest`: `requestsDuringARunRunOnceMoreAfterIt`, `runsNeverOverlap`, `aFailingRunDoesNotEndTheLoop`.
- `WorkspaceControllerTest.twoFormatChangesInARowEndWithTheLatestStatus`.

## W8: Reuse the class files a reload of the Scene editor's classes finds unchanged

**Kind:** performance  ·  **Severity:** low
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
sharing them between loaders is safe; synchronize the cache, since loads run on the I/O dispatcher. Jars stay copied:
the copy is what lets Windows replace them, and a project's own jars are few.

### Tests
- `ClassLoaderEntryPointLoaderTest.anUnchangedClassFileIsNotReadAgain` (a counting `readBytes` seam, or compare array
  identity across two loads) and `.aChangedClassFileIsRead`.

## S16: Pause following the AI while the user is working in the editor

**Kind:** UX  ·  **Severity:** low
**Files:** `src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/WorkspaceScreen.kt` (`FollowingAiSteps`),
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
2. `FollowingAiSteps`: while busy, keep the target as `pendingFollow` instead of going; when the user has been idle
   for 3 s, go to the newest pending target (only if it is still the newest change). The activity bar shows
   "Following paused while you work" with **Go there**, which goes at once.
3. `ui/CLAUDE.md` → The AI in the editor: one line on the pause.

### Tests
- `UserActivityTest`: busy right after input, idle after 3 s.
- `AiFollowingTest.aStepDuringInputIsFollowedOnceTheUserIsIdle` and `.onlyTheNewestPendingStepIsFollowed`.

## S17: Let the sidebar be walked with the keyboard

**Kind:** UX  ·  **Severity:** low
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
1. `SidebarKeyboard` (pure): over the flat list of rows as `SidebarRows` lays them out, `next(current, key)` for Up,
   Down, Home, End, Left (close an open row, else go to its parent), and Right (open a closed row, else go to its first
   child), using `SidebarTree.isExpanded`, `toggle`, and `SidebarOutline`'s parents.
2. The sidebar keeps a `focusedKey` in its state; the `LazyColumn` gets `focusable()` with an `onKeyEvent` that moves it,
   scrolls it into view (`LazyListReveal`'s helper), and draws the focused row with the hover background plus a 1 dp
   outline. Enter opens the item (the row's `onClick`), Shift+F10 and the context-menu key open its right-click menu,
   F2 starts renaming where the row offers it. Down in the filter field moves focus to the first row.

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

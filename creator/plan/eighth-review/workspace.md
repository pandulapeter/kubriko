<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# workspace: creator/workspace, creator/scene-runtime, creator/gradle-session, creator/template

Reviewed at 2c10b836c by reading; no tests, builds, or windows were run. The one measurement is a standalone Java loop
(WS-5). Paths are relative to `creator/`; `…` stands for `src/main/kotlin/com/pandulapeter/kubrikoCreator`.

### WS-1 Replacing a session twice in a row forgets the first one while it is still dying
severity: high · kind: bug · effort: S · verified (by reading; not reproduced)
where: `workspace/…/workspace/SessionController.kt:118-133`
```kotlin
val previousJob = job
previousJob?.cancel()
job = scope.launch {
    previousJob?.join()          // cancellable, and outside the try
    try { … } finally { _state.value = SessionState.Idle }
}
```
scenario: A plays. Play makes B, which cancels A and joins it. Play again makes C, which cancels B: B's `join()` throws at
once (or B never starts), so B is complete while A is still ending. C joins only B, and starts beside A. Then:
- two games overlap, which the KDoc above rules out because they share Hot Reload's pid file;
- A's late `finally` sets `Idle` while C starts. If it lands after C is `Running`, the toolbar offers Play and no Stop, and
  `request` answers `NotPlaying` to the game tools and `GameReloader` for the rest of that session;
- the same late `finally` in `WebPlayer.kt:113` (`rebuilds = null`) can drop C's channel, so the web game stops following changes;
- `closeAndJoin()` (line 249) joins only the last job, so a workspace can close without waiting for A's game.
How long A takes to die sets the window: up to about 6 s for a hung game, longer for a Gradle build being cancelled.
Reachable from the UI: "Play from this Scene" (`ui/scenes/SceneHeader.kt:119`, `onClick = onPlay`) isn't gated on the session's
state, so three clicks do it; so does Play, Stop, Play, Stop, Play from the toolbar while A is ending.
fix: hold a `Mutex` for the whole session (`sessionLock.withLock { try { session() } … finally { Idle } }`) in place of the join:
a cancelled waiter leaves, and the next one still waits for whoever holds it. `NonCancellable` around the join isn't enough on its
own, since a job cancelled before it is dispatched never runs its body. `closeAndJoin` then also takes the lock after joining.
Test in `SessionControllerTest`: a first session whose cleanup is held by a `CompletableDeferred`, replaced twice; assert that the
third hasn't started, then that the state never falls back to `Idle` once it runs, and that `closeAndJoin` waits. The existing
`startingASessionReplacesTheRunningOne` covers a single replacement only.

### WS-2 An open Scene ticks and redraws at up to 60 fps for good, with nothing changing and Creator in the background
severity: high · kind: performance · effort: M · verified (mechanism; the CPU cost isn't measured)
where: `scene-runtime/…/sceneRuntime/SceneView.kt:89` `tickSource = TickSource.viewportFrames(shouldPauseOnFocusLoss = false)`
No `setTargetFrameRate` exists in Creator, so the default `Limit(60)` holds. `MetadataManagerImpl.onUpdate` raises `gameTime` on every
tick, paused or not, and every layer's draw block reads it (`engine/…/manager/Layers.kt:107` `gameTime.readUnboxed()`), so every
tick invalidates every layer; a Skia window then redraws whole.
scenario: a Scene of 5,000 Actors left open all day, zoomed to fit: up to 60 times a second every visible Actor is drawn and
Creator's window with it, on the main thread, also while the game plays or the user types elsewhere. It competes with
the game's own frame rate and with Creator's typing, and drains a laptop's battery.
fix: no engine change needed. Drive the view with a source Creator ticks only while it is dirty: `TickSource.manual()` ticked from a
frame loop in the view's composable, woken by the camera, the size, a new revision or batch, a drag, the layer filter, the
previews, and a picture request, running for a short settling time, plus a slow heartbeat (a few a second) for sprites that finish
loading. Lowering `targetFrameRate` while idle is simpler, but `Limit(1)` may sleep up to a second before it sees a wake-up.
Keep the documented reason for the flag: a Scene swapped in while Creator is in the background must still be drawn. Test: count
ticks over idle seconds on a test clock, and assert that each wake-up source draws within a frame. Measure before and after with
the existing benchmark switch.

### WS-3 An unexpected exception while a Scene's classes build leaves it on "Preparing" with no way to retry
severity: medium · kind: bug · effort: S · verified (path; not reproduced)
where: `scene-runtime/…/sceneRuntime/SceneEditingController.kt:129` `when (val result = loading.await())` and `:226-248` (`update`), neither
catching; `SceneClassesLoader.kt:49-56` turns only the failures it knows into a `LoadResult`.
What escapes: `core/…/project/ExpectDeclarations.kt:32` `declaresExpect(file.readText())`, for a file deleted between the walk and
the read, reached by every build through `IncrementalCompilationPolicy.incrementalMode()`; and the `IOException` of writing the
init script (`SessionInitScript.gradleArguments`) on a full disk or an unwritable settings folder.
scenario: a branch switch deletes Kotlin files while the Scene editor's build starts. A Scene being opened stays on the progress
screen, which has no Try again (`ui/WorkspaceCenter.kt:338`), and opening it again awaits the same failed `Deferred` until something
marks the classes outdated. A Scene already open keeps saying it is updating until the next change.
fix: in `buildAndLoad`, catch everything but `CancellationException`, report it, and return `LoadResult.Failed` with the message; and
let `ExpectDeclarations.any` skip a file it can't read (without caching it). Tests: `runTask` throwing `IOException` gives `Failed`
and a second `open` builds again; and the same for `update`; and a source that vanishes between the walk and the read.

### WS-4 Hot Reload runs code an agent changed without the approval the web game and the Scene editor wait for
severity: medium (owner's decision) · kind: bug · effort: S · verified
where: `workspace/…/workspace/WorkspaceController.kt:282-284` `onCodeChanged = { gameBuilds.onCodeChanged(); players.onCodeChanged() }`;
`GameReloader.kt:80` `if (game != null) changes.trySend(Unit)`. `mayLoadChangedCode` is handed to the Scene editor (`:255`) and the web
player (`:216`) only.
scenario: the user plays on the desktop and leaves the game open; an agent then writes Kotlin. It is compiled, loaded, and run in the
game at once, or the game is restarted with it, without a question. The same edit to a web game waits. `RunApprovals`' KDoc says such code runs only once the
user allows it, and names what waits; neither it nor the `CLAUDE.md` files say desktop is exempt, and I found no reason recorded.
fix: either pass `mayLoadChangedCode` to `GameReloader`, holding the change and saying so with the console line the web player has, and
apply it when the gate opens; or, if live reload during an agent's turn is wanted, write the exemption into `RunApprovals`' KDoc and
`workspace/CLAUDE.md`. Test: as `WebPlayerTest`'s approval tests, over `GameReloader`.

### WS-5 The file watcher costs several percent of a core at 4,000 files, focused or not
severity: medium · kind: performance · effort: S · verified (code); cost measured on a stand-in
where: `core/…/project/ProjectWatcher.kt:91-99`, once a second for as long as a project is open:
`ProjectTree.walk(…).filter { it.isFile }.forEach { … FileStamp(file.length(), file.lastModified()) }`, several stats per file.
Measured: 4,200 empty files in 300 folders on this Mac, in a warm single-threaded Java loop: 87-95 ms of CPU per pass with
`java.io.File`, 43-45 ms with `Files.walkFileTree`, which reads the attributes once. That is about 9% of a core, before Creator's own
path and classification work, which the loop leaves out. Windows wasn't measured.
fix: walk with `Files.walkFileTree` and its `BasicFileAttributes`, and lengthen the interval while Creator's window is unfocused (scan at once when the focus
returns). `plan/15-later.md` already defers per-folder fingerprinting until a pass "costs too much"; note that a folder's time
doesn't change when a file in it is edited in place, so that idea can't replace the stats. Test: the existing watcher tests, plus
one that the interval follows the focus.

### WS-6 The game's module is looked up in Gradle outside the lock that keeps builds one at a time
severity: low · kind: performance · effort: S · verified (path)
where: `workspace/…/workspace/CreatorTaskRunner.kt:109` `gameModule.await()`, before `buildLock.withLock { runBuild() }` (`:140`); the same
in `warmUpCompiler` (`:158`).
scenario: a build runs, and a branch switch changes the build files, so the lookup is replaced by a lazy one. The next build asked for
runs that model query while the first still builds, which makes Gradle start a second daemon (hundreds of MB, and a cold one).
fix: await the module inside `buildLock`; check that nothing awaiting it already holds the lock. Test: a fake build and a fake lookup
that record an overlap.

### WS-7 A process that outlives the game but holds its output keeps the session "Running", and Stop can't end it
severity: low · kind: bug · effort: S · plausible
where: `gradle-session/…/session/GameProcess.kt:77-93`: once `process.waitFor()` returns, `coroutineScope` still waits for the reader,
which blocks until every holder of the pipe closes it. `SystemToolProcesses.stream` (`:77` `reading.join()`) has the same shape.
scenario: a game starts a helper that inherits its output, and quits. The helper is reparented, so `stop`'s `descendants()` no longer
finds it, and the reader isn't interruptible: Stop does nothing, and the next Play waits for good. `SystemToolProcesses.run`'s
KDoc describes this for `adb` and uses a file for it. I know of no Kubriko game that starts such a process.
fix: after the exit, give the reader a second, then return with the tail read so far and leave the reader to a daemon thread, or send
the output to a file in the snapshot folder. Test: a process that starts a sleeping child inheriting its output and exits.

## Checked and found solid

By reading, unless said otherwise.
- Class loaders: reference counts of `SceneClasses`, the load being released or cancelled as it ends, closing during a build, and
  `createDisposingIfCancelled`; `ClassLoaderReleaseTest` pins the release. `ClassFileCache` keeps only the last load.
- Processes: `LiveGameProcesses`' shutdown hook, stopping against one deadline, `ProcessFolders`' cleanup after a crash,
  `SessionServer` accepting, replacing, and closing, and `WebGameServer`'s path and host checks.
- Builds: `ToolingOutcome` and `PendingOperations` when a cancel is never confirmed, bounded output tails.
- Opening and closing: abandoning an opening half way, the project lock, closing order and its time limits, `LatestValueSaver`.
- Branch switches: `ProjectChanges` merges scans and isolates its followers, `BlockTypesController` drops stale reloads, and
  `KotlinWordFollower` settles first. WS-3 and WS-6 are the exceptions.
- Sleep and wake: timeouts use `nanoTime`, and `FrameTickScheduler` starts its phase over after a gap.
- The console: constant-time appends, capped at 2,000 lines.
- Templates: `ProjectGenerator` removes what it wrote on a failure or an interruption (an `Error`, such as running out of memory,
  leaves the files); `applyAll` puts back what it wrote; `CreationFailure`, `GradleWrapperInstaller`, `KubrikoAvailability`,
  `GameTargets`, and `ProjectUpgrader.check` and `apply` read fine.

Not covered: selection and marquee with 5,000 Actors, the individual `TemplateSteps` and `TargetEdits`, and running anything on
Windows or Linux.

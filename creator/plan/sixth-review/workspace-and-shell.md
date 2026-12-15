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

Plans for the complex findings of the sixth review (`README.md` → Order, step 2), verified against `main` after
`6cf9e992e`. Paths are under `creator/`; the app's are under `src/main/kotlin/com/pandulapeter/kubrikoCreator/`.
They run after the fix batches, which touch the same files (fix-5's S1 quit handler and S8 shortcut helper, fix-3's
W4, and fix-5's S5 quitting screen above all); each plan says what it waits for.

The plans are ordered by severity, data loss first.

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

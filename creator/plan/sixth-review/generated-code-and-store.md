<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Sixth review: generated code, infrastructure, and the type store

Plans for the findings of `README.md` → Order, step 2, verified against `main` at `6cf9e992e`. Paths are under
`creator/`. G14 (nothing runs the generated code) is `../01-proof-and-foundations.md` → Generated code that runs, and is
not repeated here; several plans below name the behavior test they add once that harness exists.

**Order.** `BlockTypeStore.kt` is at 479 of its 500 lines and `BlockTypesController.kt` at 479, so new logic goes into
the store's helpers (`GeneratedCodeFiles`, new small classes), never into those two files.
G15, from the regression read, changes generated text, so it updates `GeneratedCodeGoldenTest`'s golden files
(`KUBRIKO_CREATOR_UPDATE_GOLDEN=true`) in its own commit.

## I1: Apply exactly the upgrade the user confirmed, all files or none, and refuse one whose files changed since

**Challenged:** amended — the dialog shows `projectUpgrade` live, so "the one shown" is the last check, which
`current()` returns; `isNew` only for a file that is missing, not one that is empty; `BreakoutProjectTest` calls the old
`apply()` too.
**Kind:** bug  ·  **Severity:** medium
**Files:** `template/src/main/kotlin/com/pandulapeter/kubrikoCreator/template/ProjectUpgrader.kt`,
`template/.../template/ProposedFileChanges.kt`, `template/.../template/CLAUDE.md`,
`commands/src/main/kotlin/com/pandulapeter/kubrikoCreator/commands/project/UpgradeProject.kt`,
`commands/.../commands/CommandProblem.kt`, `src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/texts/CommandProblemTexts.kt`,
`src/main/composeResources/values/strings.xml`, `template/src/test/.../template/ProjectUpgraderTest.kt`,
`commands/src/test/.../commands/project/ProjectUpgradeCommandsTest.kt`, `src/test/.../endToEnd/BreakoutProjectTest.kt`

### Problem
The upgrade dialog (`ui/WorkspaceDialogs.kt` → `ProjectUpgradeDialog`) shows the diff of `WorkspaceController.projectUpgrade`,
but the command it runs ignores that and computes the changes again, then writes file by file:

```kotlin
// ProjectUpgrader.apply()
val upgrade = check()
if (upgrade is TemplateUpgrade.Needed) {
    upgrade.changes.forEach { change ->
        val file = File(rootDirectory, change.path)
        val raw = if (file.isFile) file.readText() else ""
        if (raw.withUnixLineBreaks() == change.before) change.writeTo(file, raw)
    }
}
```

So a template file edited (in IntelliJ, by git, or by the AI) after the dialog opened gets changes the user never saw;
a file that changed between that `check()` and its write is skipped without a word; and a write that fails halfway
leaves some of the user's build files upgraded and the rest not, with no rollback. These are files that belong to the
user (`template/CLAUDE.md` → Template upgrades), which Principle 3 says are changed only as a confirmed diff.

### Fix
- `ProjectUpgrader.apply(confirmed: TemplateUpgrade.Needed): Boolean` replaces `apply()`: it makes exactly
  `confirmed.changes` through the existing `applyAll(rootDirectory, changes)` (`ProposedFileChanges.kt`), which checks
  every file against `before` first, writes none if one differs, and puts back what it wrote when a later write throws;
  it records the template version only when `check()` afterwards is `UpToDate` (as now). It returns false when
  `applyAll` found a file changed.
- `check()` marks a file created from nothing as such: when `context.read(path)` is null and `WhenMissing.CREATE_EMPTY`
  supplies `""`, the change is built with `isNew = true` (today `before = ""` with `isNew = false`, which `applyAll`
  would refuse because the file doesn't exist). A file that exists but is empty stays `isNew = false`.
- `UpgradeProject.apply` reads `context.buildFiles.current()` (`WorkspaceController._projectUpgrade`, which the dialog
  shows live, so the diff on screen when Apply is clicked, and which `validate` already checked), calls
  `upgrader.apply(it)` on `ioDispatcher`, and on false returns
  `Applied.failed(Rejection(CommandProblem.UPGRADE_CHANGED_SINCE_SHOWN))` after `context.buildFiles.onUpgraded()`, which
  refreshes the check so the dialog shows the new diff. An `IOException` from a failed write becomes a failure naming
  the file (`applyAll` has already put the others back).
- New `CommandProblem.UPGRADE_CHANGED_SINCE_SHOWN("The template files changed since the upgrade was shown: review it
  again.")`, its line in `CommandProblemTexts.kt`, and its string.
- `template/CLAUDE.md` → Template upgrades gains: an upgrade applies the diff that was shown, all files or none.

The AI calling `upgrade_project` applies the same last check, which is what `validate` has always trusted
(`validatingTrustsTheLastCheckInsteadOfReadingTheFiles`).

### Tests
- `ProjectUpgraderTest`: the existing `apply()` cases call `apply(check() as Needed)`; add
  `aFileChangedAfterTheCheckLeavesEveryFileAsItWas` and `aFailingWritePutsBackTheFilesWrittenBeforeIt` (a read-only
  target file, skipped with `Assume` where the file system ignores the flag), and `aMissingGradlePropertiesIsCreated`.
- `BreakoutProjectTest` (end-to-end, `assertEquals(TemplateUpgrade.UpToDate, ProjectUpgrader(directory).apply())`)
  applies what `check()` returns and asserts `check()` is `UpToDate` afterwards.
- `ProjectUpgradeCommandsTest.applyingChecksAgainWhenTheLastCheckIsStale` now expects `UPGRADE_CHANGED_SINCE_SHOWN` and an
  `onUpgraded` call; add `theUpgradeShownIsTheOneApplied` (a file changed after the check gets none of the new changes).

## I21: Stop waiting for Gradle to confirm a cancelled operation after 30 seconds

**Challenged:** amended — a wait that gives up ends `run` with the caller's `CancellationException`, so the report is
made where `run` catches it before rethrowing; the connection keeps the unconfirmed operations rather than a flag that
never clears, so one confirmed later no longer keeps the connection open at close, as `GradleWrapperInstaller` checks
`hasEnded` at its own close.
**Kind:** bug  ·  **Severity:** low
**Files:** `gradle-session/src/main/kotlin/com/pandulapeter/kubrikoCreator/gradle/GradleProjectConnection.kt`,
`gradle-session/.../gradle/ToolingOutcome.kt`, `gradle-session/.../gradle/CLAUDE.md`,
`gradle-session/src/test/.../gradle/ToolingOutcomeTest.kt`

### Problem
`GradleProjectConnection.model` and `run` create `ToolingOutcome(cancel = cancellation::cancel)` with the default
`stopTimeout = Duration.INFINITE`, so a cancelled wait returns only once Gradle confirms the stop. A daemon that never
confirms (stuck in a task that ignores cancellation, or wedged) leaves every waiter hanging for good: Play after Stop
(`WorkspaceRunner.stopAndAwait` joins the session), and closing the project, whose `processes.build.close()` then blocks
an IO thread forever, since `ProjectConnection.close` waits for pending operations. `GradleWrapperInstaller` already
uses a 30 s limit and skips `close` for an operation that never confirmed.

### Fix
`GradleProjectConnection` passes `stopTimeout = 30.seconds` (a shared `ToolingOutcome.DEFAULT_STOP_TIMEOUT`, which
`GradleWrapperInstaller` uses too; the template module already depends on gradle-session). A cancelled wait still ends
by rethrowing the caller's `CancellationException` (`ToolingOutcome.await`), so `run` and `model` catch it around
`outcome.await()`: when `!outcome.hasEnded` by then, the wait gave up, so they add the outcome to the connection's
unconfirmed ones (a `ConcurrentLinkedQueue<ToolingOutcome<*>>`), and `run` reports a `GradleBuildEvent.Output` error
("Gradle didn't stop the build within 30 seconds; it may still be running.") before rethrowing. `close()` closes the
connection only when every unconfirmed outcome has ended by then (`hasEnded`), and otherwise leaves it open instead of
blocking, as the wrapper installer does for its one operation. Later operations keep using the connection (the Tooling
API runs them on another daemon while one is busy). `gradle/CLAUDE.md`'s first rule says "until Gradle stopped it, or
30 seconds".

### Tests
`ToolingOutcomeTest.aWaitGivesUpAfterTheDefaultStopTimeout` (with a short timeout injected) and
`anOperationThatNeverConfirmedHasNotEnded`. The close decision is a small function on the connection
(`shouldClose(unconfirmed: Collection<ToolingOutcome<*>>)`: true when every one has ended) with its own test, an
outcome completed after giving up included, since the connection itself needs a real Gradle.

## G15: Say once that a Scene couldn't be loaded when an Event asks for it every frame

**Challenged:** amended — reporting once leaves the retry itself running (a coroutine, a read, and an exception every
frame or two, and on the web a request each), so the chosen design also waits a second between tries.
**Kind:** bug  ·  **Severity:** low
**Files:** `core/…/actors/codegen/ScenesCodeGenerator.kt`, `core/src/test/…/actors/codegen/ScenesCodeGeneratorTest.kt`,
`core/src/test/resources/generated/GeneratedScenes.kt.txt`

### Problem

In the generated `GeneratedScenes`, `load` puts `currentScene` back to `loadedScene` when the Scene's file can't be
read or decoded, so that `goTo` tries again when asked again. An Event that runs every frame with a Go to Scene to
such a Scene therefore starts a new `load` as soon as the last attempt ends: the file is read again, and
`Logger.log` and `println` report "The Scene … couldn't be loaded." again, every frame or two for as long as the
game runs.

### Fix

Chosen: 1.

1. **Report once per Scene name, and wait between tries**: a set of the names already reported, cleared when any
   Scene loads, and the time of the last failed try per name: `goTo` ignores a Scene that failed less than a second
   ago (`TimeSource.Monotonic`, no allocation in the frames that ask), so an Event asking every frame reads the file
   once a second rather than once a frame (on the web each read is a request), and a file that appears later is still
   found.
2. **A limit on tries**: after a few failures in a row for one name, `goTo` ignores it until another Scene loads.
   Stops the reads too, but a Scene that would have loaded on a later try never does.
3. **Leave it**: a Scene that can't be read is a broken project, and the repeated line is at least loud.

### Tests
- `ScenesCodeGeneratorTest`: the generated `load` reports through the guard, and a successful load clears it; the
  golden `GeneratedScenes.kt.txt` is updated (`KUBRIKO_CREATOR_UPDATE_GOLDEN=true`).
- With G14's harness (`../01-proof-and-foundations.md` → Generated code that runs), which this test waits for: a Go
  to Scene every frame to a missing Scene logs one line and reads its file once in 60 frames.

## Dropped after verification

None: every finding of this file still holds at `6cf9e992e`, G12 and M4 in the narrowed form the landed
commits left.

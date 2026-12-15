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

## Dropped after verification

None: every finding of this file still holds at `6cf9e992e`, G12 and M4 in the narrowed form the landed
commits left.

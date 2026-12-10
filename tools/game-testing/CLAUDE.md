<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# tool-game-testing

The game test kit (`GameTest`, `gameTest`): a published library for games' own tests, desktop only. What it does is in its
README; the rules here are what keeps it deterministic.

- **Every call waits for the Actor queue** (`ActorQueue`): a marker Actor is added and removed after whatever the test or
  the frame queued, again until a round leaves `allActors` the same list (what Actors' callbacks add or remove during a
  batch queues behind the marker), and then a task on the main dispatcher runs after the plugins' list updates queued
  before it. The marker is briefly an Actor of the scene, which only code reading `allActors` off the test's thread
  could see. Anything new that reaches the game asynchronously needs the same wait, or a test reads stale state.
- **Input goes through the plugins' public hooks** (`pressKey`, `pressPointer`, `connectVirtualGamepad`) and the viewport
  through `setHeadlessSize`, never through anything internal, so the kit works with any engine of its version.
- **`measureAllocatedBytesPerFrame` takes off the engine's own share**, measured on a bare instance first: the
  `MetadataManager` boxes a `Long` into each of its two runtime `StateFlow`s every frame, which no game can avoid. That
  share is exact only because the engine's tick allocates nothing else, compiled or not (the engine's
  `InterpretedTickAllocationTest`): an allocation the JIT removes in one instance and not in the other is what made
  the measurement flaky.
- **A measurement is the median of nine stretches' averages** (`measureAllocatedBytesPerRun`), not the average of all
  runs: the JVM allocates a few hundred bytes of Strings on the measured thread now and then while linking code it has
  just compiled, which the median leaves out, while an allocation of every run or every few runs is in every stretch.
- **`:tools:test-fixtures` keeps its own `measureAllocatedBytesPerRun`**: it skips a test where the JVM can't measure
  (this repository's CI) where the kit fails it, and building it on the kit would put four plugins on every module's
  test classpath, the engine's included.
- The block runs on a daemon thread of its own, so a game stuck in a loop fails the test after the timeout instead of hanging
  it. Only that thread disposes the instance, since disposing it from the test's thread could tear it down mid-frame, so
  one that never gets out of the loop is left to the interrupt. Each call hops onto the main dispatcher, the event
  dispatch thread, which is why `gameTest` refuses to be called there.

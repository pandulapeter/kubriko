<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Game testing tool
Plays a Kubriko game without a window in a unit test: time moves only when the test says so, input comes from the test rather
than from a keyboard, a pointer, or a gamepad, and every Actor the test or the game adds is in the scene by the time the test
reads it, so a test plays the same way every time. Desktop only, since it is for tests run on the JVM.

## Usage
Add the artifact to the desktop tests of the module holding the game:

```kotlin
kotlin {
    sourceSets {
        desktopTest.dependencies {
            implementation("io.github.pandulapeter.kubriko:tool-game-testing:<version>")
        }
    }
}
```

Then pass `gameTest` the game's Managers, as `Kubriko.newInstance` takes them, and play it:

```kotlin
@Test
fun thePlayerWalksRight() = gameTest(KeyboardInputManager.newInstance(), ScoreManager()) {
    val player = Player().also { add(it) }
    hold(Key.DirectionRight, milliseconds = 500)
    assertTrue(player.body.position.x.raw > 0f)
}
```

What a test can do:

- **Time:** `advanceFrames(count)` and `advanceBy(milliseconds)` move the game on in frames of `frameDurationInMilliseconds`
  (16 by default), and `advanceUntil { condition }` until something holds, failing after ten seconds of game time.
- **Actors and Managers:** `actor<T>()` (exactly one), `actors<T>()`, `manager<T>()`, `add`, `remove`, and `loadScene(json)`,
  which replaces the scene with what the game's `SerializationManager` reads.
- **Input:** `press`, `release`, and `hold` for keys (with a `KeyboardInputManager`), `pressPointer`, `movePointer`, and
  `releasePointer` at a `SceneOffset`, optionally with a `PointerButton` such as `Secondary` for a right-click (with a
  `PointerInputManager`), and `gamepad()`, `press(button)`, and `release(button)`
  (with a `GamepadInputManager`).
- **Allocation:** `measureAllocatedBytesPerFrame()` returns what a frame of the game allocates (the engine's own tick allocates
  nothing), so a test can hold the game's hot paths to zero; `measureAllocatedBytesPerRun { }` measures any other code.

The viewport is 1920 by 1080 pixels unless `viewportSize` says otherwise, so the camera's edges are where they would be on such a
screen. Nothing is drawn and no audio plays, while sprites load as they do in the game.

A `PersistenceManager` reads and writes nothing in a game test, since it only opens its storage when a viewport shows the game.
Its flows start at their default values and keep what is set on them in memory, so tests that create their own
`PersistenceManager` share nothing, and setting a flow's value stands in for a saved one. A test that does show a
`KubrikoViewport` writes to the user's `java.util.prefs` under `fileName`: give it a name of its own.

A test that runs longer than
`timeoutInMilliseconds` of real time (ten seconds by default) fails, showing where it was, rather than hanging.

## Public Artifact
The artifact for this module has the following ID:
`io.github.pandulapeter.kubriko:tool-game-testing`

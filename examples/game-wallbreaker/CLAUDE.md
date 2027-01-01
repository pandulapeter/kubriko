<!--
  This file is part of Kubriko.
  Copyright (c) Pandula Péter 2025-2026.
  https://github.com/pandulapeter/kubriko

  This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
  If a copy of the MPL was not distributed with this file, You can obtain one at
  https://mozilla.org/MPL/2.0/.
-->
# game-wallbreaker

A classic Breakout-style game where the player controls a paddle to keep a ball in play and destroy all bricks; the ball speed increases with score, and the level resets with new random brick colors when all bricks are cleared.

## Plugins used

- **collision** (`CollisionManager`): `Ball` (as `CollisionDetector`) listens for collisions with `Brick` and `Paddle` (both `Collidable`), using `CircleCollisionMask` for the ball and `BoxCollisionMask` for bricks and paddle.
- **keyboard-input** (`KeyboardInputManager`): left/right arrow keys (or A/D) move the paddle; Spacebar launches the ball.
- **pointer-input** (`PointerInputManager`, `isActiveAboveViewport = true`): relative mouse movement controls paddle X position. Uses `tryToMoveHoveringPointer` to re-center the cursor after each delta so the paddle does not get clamped at the viewport edge.
- **shaders** (`ShaderManager`): three built-in shaders (`SmoothPixelationShader`, `VignetteShader`, `ChromaticAberrationShader`) are added once by `GameplayManager.onInitialize`. Background uses a custom `FogShader` (SKSL, credits deusnovus on Shadertoy) in a separate `backgroundKubriko`.
- **audio-playback** (`MusicManager`, `SoundManager`): background music plus SFX for paddle hit, brick pop, edge bounce, level cleared, game over.
- **persistence** (`PersistenceManager`): high score persisted under `"kubrikoWallbreaker"`.

## Key Actor types

- **`Paddle`** (`Visible`, `Collidable`, `PointerInputAware`, `KeyboardInputAware`, `Dynamic`, `Unique`): horizontal-only movement. Pointer input uses relative deltas multiplied by `POINTER_SPEED_MULTIPLIER = 1.5f` and the same cursor-recentering trick as Space Squadron.
- **`Ball`** (`Visible`, `Dynamic`, `CollisionDetector`, `PointerInputAware`, `KeyboardInputAware`, `Unique`): four-state machine: `UNINITIALIZED → POSITIONING → LAUNCHED → GAME_OVER`. In `POSITIONING` the ball follows the paddle's X. On launch, direction is `(baseSpeedX=1, baseSpeedY=-1)`. Speed = `InitialSpeed(0.6) + SpeedIncrement(0.005) * score`, capped at `MaximumSpeed(1.8)`. A tick moves the ball by at most 33 ms worth of travel (`MAXIMUM_MOVEMENT_DELTA_IN_MILLISECONDS`), so a long frame slows it for that frame rather than carrying it past the 80 su paddle or brick window. When hitting the bottom edge, transitions to `GAME_OVER` and calls `GameplayManager.onGameOver()`.
- **`Brick`** (`Visible`, `Collidable`): static 100×40 scene-unit rectangle. Has a random HSV hue; `randomizeHue()` is called at the start of each level. `isDestroyed` is set by the ball on the hit, so a brick awaiting removal cannot be hit twice.
- **`BrickPopEffect`** (`Visible`, `Dynamic`): short-lived actor that scales down from the destroyed brick's position while fading out. Also applies a brief `ViewportManager.setScaleFactor` wobble per frame as a screen-shake substitute — no separate shake manager.
- **`FogShader`** (`Shader`, `Dynamic`, `Unique`): time-driven SKSL fog shader running in `backgroundKubriko`.

## Game state management

Two `Kubriko` instances run side-by-side:
- `backgroundKubriko`: contains `FogShader`, its own `ShaderManager`, the `LoadingManager` and the shared audio managers. It uses the engine's default `StateManager` (`shouldAutoStart = true`), so it runs whenever it is shown, independently of the game's pause state.
- `kubriko` (foreground): `StateManager` is created with `shouldAutoStart = false`; the game starts paused and only runs while `isRunning`.

`ViewportManager` uses `AspectRatioMode.Fixed(ratio = 1f, width = 1200.sceneUnit)` — the viewport is always square, keeping the brick grid layout consistent across all screen sizes.

`GameplayManager` is a plain `Manager` that owns the pre-allocated `bricks` list. It adds the paddle, the shaders and `UIManager` once, and re-adds only the bricks and a new `Ball` per level. The brick grid (9 columns × 10 rows) is created once at construction time and reused across levels; only `randomizeHue()` is called per level to avoid reallocation.

Level completion is counted on the tick thread: `Ball` calls `GameplayManager.onBrickDestroyed()`, which starts the next level when every brick of the grid has been destroyed.

## Back navigation

`navigateBack` (the Showcase's back handler) asks the pure `backNavigationAction(...)` in `implementation/BackNavigation.kt` what to do, in priority order: pause a running game, close the info dialog, resume a started game (even behind the close confirmation dialog), leave fullscreen, otherwise toggle the close confirmation dialog. `BackNavigationTest` pins the truth table.

The dialog, close and fullscreen buttons and the back presses that close a dialog go through `UIManager`'s intention-named methods (`onInfoButtonPressed`, `onInfoDialogClosed`, `onCloseConfirmationToggled`, `onCloseConfirmed`, `onFullscreenToggled`), which own the click sound; the entry Composable only passes method references.

## Input handling

- **Mouse/touch**: `Paddle.onPointerOffsetChanged` uses relative delta with the cursor-recentering pattern (same as Space Squadron). The `shouldMovePaddle` boolean alternates every event to filter the synthetic cursor-center event.
- **Keyboard**: `Paddle.handleActiveKeys` uses `activeKeys.hasLeft` / `hasRight` extensions from the keyboard-input plugin; XOR prevents conflicting simultaneous presses. Movement is `Speed = 2.sceneUnit` per millisecond, applied in `update()`.
- **Ball launch**: a Spacebar press (from `UNINITIALIZED` too), or, from `POSITIONING`, the release of the pointer that pressed.

## Non-obvious implementation choices

- `Ball.onCollisionDetected` resolves the bounce direction geometrically by comparing the ball's position to the `AxisAlignedBoundingBox` corners/edges of the collided object, rather than using angle reflection. This makes the logic deterministic and avoids floating-point drift. The comparison is the pure `bounceRegion(...)` in `actors/BallBounce.kt`, which returns one of eight `BounceRegion`s (or null when the ball's center is inside the box or exactly on an edge line, leaving the direction unchanged); `BallBounceTest` pins every region.
- When `Ball` hits a `Paddle`, the `isCollidingWithPaddle` flag suppresses repeat sound effects for continuous paddle contact during a single bounce.
- `GameplayManager.restartGame` removes only the bricks and the ball rather than calling `removeAll()`; the paddle, shaders and `UIManager` stay in the scene.
- `LoadingManager` tracks both audio and a custom font (`kanit_regular`) before allowing the game to be shown, preventing unstyled text flicker.
- `PointerInputManager` is constructed with `isActiveAboveViewport = true` so the paddle responds to pointer events even when the score overlay is under the pointer.

<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Pointer Input Plugin

The `pointer-input` plugin provides a unified way to handle touch, mouse, and other pointing device events in Kubriko. It supports tracking multiple pointers, hovering, dragging, and zooming gestures.

## Features

- **Multi-pointer Tracking**: Track the positions and states of multiple simultaneous touch points.
- **Mouse Buttons**: Tell the primary, secondary, middle, back, and forward mouse buttons apart, chords included.
- **Hover Support**: Detect the position of a hovering pointer (e.g., a mouse cursor) even when not pressed.
- **Trait Integration**: Simple integration using the `PointerInputAware` trait for actors.
- **Gesture Support**: Built-in support for drag and zoom (pinch/scroll) gestures.
- **StateFlow API**: Access pointer positions as observable `StateFlow`s for reactive UI or logic.

## Usage

### 1. Register the Manager

Add the `PointerInputManager` to your `Kubriko` instance:

```kotlin
val kubriko = Kubriko.newInstance(
    PointerInputManager.newInstance(),
    // ... other managers
)
```

### 2. Use the PointerInputAware trait

Implement the `PointerInputAware` interface in your actor to react to specific events:

```kotlin
class ButtonActor : PointerInputAware {
    private lateinit var viewportManager: ViewportManager

    override fun onAdded(kubriko: Kubriko) {
        viewportManager = kubriko.get()
    }

    override fun onPointerPressed(pointerId: PointerId, screenOffset: Offset, button: PointerButton, pressedButtons: PointerButtonSet) {
        val scenePosition = screenOffset.toSceneOffset(viewportManager)
        when (button) {
            PointerButton.Primary -> {
                // Handle a tap or a left click
            }
            PointerButton.Secondary -> {
                // Handle a right click
            }
        }
    }

    override fun onPointerZoom(position: Offset, factor: Float) {
        // Handle zoom (e.g., scale the actor)
    }
}
```

Every position is in screen pixels from the top-left corner of the viewport, whatever the camera shows; the engine's
`toSceneOffset` extension converts one to the scene. The argument of `onPointerDrag` is not a position but the movement since
the last event, also in pixels: `SceneOffset(screenOffset / viewportManager.scaleFactor.value)` is the same movement in the
scene.

Every actor gets every event, wherever it is in the scene, and also while the game is paused. `handleActivePointers` is
called on every tick while a pointer is pressed, and not at all while none is.

`onPointerPressed` and `onPointerReleased` are called once for every button a pointer presses or releases, also for a
button pressed while another one is held. A touch or a stylus always presses `PointerButton.Primary`, and so do pointers
pressed with `pressPointer` unless they name another button. `pressedButtons` holds every button the pointer holds after
the change, so a pointer is pressed (in `pressedPointerPositions`) from the press where `pressedButtons.isOnly(button)` to
the release where `pressedButtons.isEmpty`; checking those reacts to the pointer as a whole, whichever buttons it uses.

The variants without the button are deprecated: they are only called for a pointer's first press and its last release,
and only while the variants with the button aren't overridden.

### 3. Access Pointer State Manually

You can query the current state of all pointers directly from the manager:

```kotlin
val pointerManager = kubriko.get<PointerInputManager>()

// Observe all pressed pointers
val pressedPointers = pointerManager.pressedPointerPositions.value

// Check for hovering pointer
val hoveringPosition = pointerManager.hoveringPointerPosition.value

// Check which buttons a pressed pointer holds
val isRightButtonHeld = PointerButton.Secondary in pointerManager.getPressedButtons(pointerId)
```

### 4. Input Without a Pointer Device

`pressPointer`, `movePointer`, and `releasePointer` drive a pointer as a touch or a mouse would, for a test, a replay, or a
guided tutorial. Positions are in pixels within the viewport; drags and zooms are only recognized in the device's own events.

```kotlin
val pointerId = PointerId(0L)
pointerManager.pressPointer(pointerId, Offset(100f, 200f))
pointerManager.movePointer(pointerId, Offset(150f, 200f))
pointerManager.releasePointer(pointerId)

// A right click
pointerManager.pressPointer(pointerId, Offset(100f, 200f), PointerButton.Secondary)
pointerManager.releasePointer(pointerId, PointerButton.Secondary)
```

## Technical Details

### Platform Limitations
- **Multitouch**: Multitouch support is fully available on Android, iOS, and Web (Wasm). On Desktop (JVM) only a single pointer (the mouse) is handled, and touchscreens are not properly supported (see below).
- **Web**: touch pinch gestures are not reported as zoom yet (Compose Multiplatform issue CMP-6957); mouse-wheel zoom works.
- **Web mouse buttons**: a right click doesn't open the browser's context menu. The mouse's back and forward buttons are reported, but the browser also goes back or forward in its history with them, leaving the game. A game that uses them can stop that in its `index.html`:

  ```javascript
  window.addEventListener('mouseup', (event) => { if (event.button === 3 || event.button === 4) event.preventDefault(); });
  ```
- **Desktop touchscreens**: Compose Multiplatform has no touchscreen support on Desktop ([CMP-1609](https://youtrack.jetbrains.com/issue/CMP-1609/Desktop.-Support-touch-screens-natively), [CMP-2209](https://youtrack.jetbrains.com/issue/CMP-2209/Desktop.-Unable-to-zoom-using-detectTransformGestures-in-Modifier.pointerInput-using-touch-screens)), so a game cannot rely on one there. See [Touchscreens on Desktop](#touchscreens-on-desktop).
- **Pointer Movement**: The `tryToMoveHoveringPointer` function is only supported on Desktop and may require specific platform permissions. On desktop it needs the engine's `windowState` (`com.pandulapeter.kubriko.implementation.windowState`) to be set, `windowState = rememberWindowState(...)`; while it is unset the function returns `false`.

### Touchscreens on Desktop

On Windows and Linux (X11) the JetBrains Runtime, which Compose Desktop apps commonly ship with (the Showcase does), takes the touchscreen's input itself and never reports it to Compose as touches. Compose only sees the mouse events the runtime makes of it, so the plugin receives exactly that:

- **A tap becomes a mouse click.** The runtime clicks the mouse at the finger's position once it lifts, so a tap arrives as `onPointerPressed` immediately followed by `onPointerReleased`, with the mouse's pointer id. No press is reported while the finger is down, so a press cannot be held, and `pressedPointerPositions` and `handleActivePointers` see the tap for a single tick at most.
- **A drag becomes mouse wheel scrolling.** The finger's movement arrives as wheel notches, which the plugin reports as zoom (`onPointerZoom`, the same way it treats a mouse wheel) rather than as `onPointerDrag`, with no press, move, or release around it.
- **Only one finger is reported.** The runtime passes on the primary finger alone, so there are no simultaneous pointers and no pinch gestures.
- **macOS has no touchscreens** to begin with; a trackpad pinch does not reach Compose as a gesture either.
- **Other runtimes** leave the touchscreen to the operating system's own mouse emulation instead, which has not been verified with this plugin.

These come from Compose and the runtime, so the plugin cannot work around them. An app can intercept the runtime's events itself and send them to its window's Compose scene as touch pointers (the Showcase app does this for its menus in `app/desktop/.../TouchScreen.kt`, through reflection into Compose internals). That makes ordinary Compose lists and gestures work, but not this plugin: on Desktop it only handles the mouse's pointer (id `0`) and drops every other pointer, touches included. A game that has to be playable on a touchscreen PC should therefore keep a mouse or keyboard path for anything beyond tapping.

## Public Artifact

The artifact for this module is:
`io.github.pandulapeter.kubriko:plugin-pointer-input`

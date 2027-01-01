<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# plugin-pointer-input internals

## Coordinate system
All positions delivered to `PointerInputAware` callbacks are in **screen pixels** (Compose `Offset`),
not scene units. The manager does not project to scene space; actors must do that themselves using
`ViewportManager` bounds if they need scene-space coordinates.

When `isActiveAboveViewport = false` (default), the modifier attaches to the container of the viewport's
layers (`processModifier` with a null layer index) and to no layer itself, and positions are relative to the
viewport top-left. The container spans exactly what each layer does, or would in a scene without one, and is on the path of every event a layer
sees, so a handler on the layers too would handle each event twice: a press reported again as a move, a wheel
turn zooming twice. The handler chain is built once (`pointerInputHandling`), so a recomposition hands Compose
the same elements and leaves the handlers running instead of restarting them mid-gesture. When `isActiveAboveViewport = true`, the modifier
attaches to the overlay, whose corner isn't the viewport's when the viewport is letterboxed or padded: `ViewportSpace`
translates the position of each event as it arrives, so that everything kept and told to a game is relative to the viewport's
top-left here too, and one outside the viewport is negative or past its size. Each `KubrikoViewport` has a `ViewportSpace` of
its own, handed from its overlay to a `Spacer` within the viewport (`viewportMeasurement`), which is there without layers too
(`shouldComposeLayers = false`). A pointer held still while the viewport moves keeps its position until its next event; Compose
sends one for a mouse after every layout.

## Event routing
`pressPointer`, `movePointer`, and `releasePointer` go through the same press, move, and release steps as Compose's
changes (minus the desktop multi-touch filter and cancellation, which only device events have), so injected pointers obey
the latch, the throttled publishing, and the focus gating below. Gestures are only detected in Compose's events.

`PointerInputManagerImpl` takes `ActorManager.actorsOfType<PointerInputAware>()` as
`pointerInputAwareActors`. On every tick (`onUpdate`), if there are any pressed pointers
the manager calls `handleActivePointers` on **every** actor in registration order — there is no
spatial culling or hit-testing. The same applies to all other callbacks: all registered actors
receive every event regardless of position.

The pointers are pressed, moved, and released on the main thread while a tick may run on another one, so everything a tick
reads is one immutable state in `PressedPointers`, only replaced as a whole; no lock is held while an Actor is called. Its
`tappedPositions` and `tappedButtons` are a one-tick latch (same idea as the keyboard plugin's): `startTick` takes them and the positions
in one step, and adds back any latched id not already held at its press position, so a pointer tapped and released entirely
between two ticks (common at low/throttled frame rates) is still delivered for exactly one tick, and one tapped during a
tick is left to the next. `finishTick` ends `getPressedButtons` telling of the reported taps. Discrete
`onPointerPressed`/`onPointerReleased` fire off-tick, but for the releases of cancelled pointers.

Compose (on desktop since 1.13, on Android long before) sends a synthetic move after every layout pass, repeating the
last position so hover state follows content moving under a still cursor. A hover move to where the mouse already hovers
is therefore not dispatched: an `onPointerOffsetChanged` at an unchanged position broke the skip-one-event parity of the
cursor-recentering games (see Cursor control), and changes nothing for any other actor. Pressed moves are always
dispatched, since a multi-touch event repeats every held finger and actors have always seen those.
`MouseEventDispatchTest` forces a relayout between real mouse moves to keep this covered.

## Buttons
`PointerButton` and `PointerButtonSet` are the plugin's own value classes rather than Compose's: in common code Compose
only has `PointerEvent.buttons` (its `PointerButton` and `PointerEvent.button` are Skia-only), and its `PointerButtons`
can't be built there, which injection needs. Each event's buttons are compared with the pointer's last ones
(`PressedPointers`), one callback per changed button, presses before releases, so a pointer whose buttons change in
one event never appears released in between. Only a mouse reports buttons (`pressedButtons`); a touch, a stylus, and a
mouse reporting none press `Primary`. Every pressed pointer holds at least one button. A callback
that releases the pointer or a button while a change is being dispatched has the last word: the rest of that change is
dropped. Focus loss and an expired cancellation release every held button, the last call with an empty set; a pending
cancellation keeps them.

The two-argument `onPointerPressed`/`onPointerReleased` are deprecated: the button variants' default bodies call them
for a pointer's first press (`isOnly`) and last release (`isEmpty`), so an existing actor sees exactly what it did before.

## Gesture detection split
Raw press/release/move events come from a `pointerInput { awaitPointerEventScope }` loop.
Drag and zoom come from a second `gestureDetector` modifier chained via `.then()` using
`detectTransformGestures`. This means drag and zoom arrive asynchronously on the composition
coroutine, while raw pointer events arrive synchronously in the event loop.

## Multi-touch and platform differences
- `isMultiTouchEnabled = false` on **Desktop** (tracked JetBrains issue CMP-1609); pointer ID
  filtering drops any event whose `id.value != 0L`, which is every pointer but the mouse's.
- **Desktop touchscreens** are not supported by Compose. Under the JetBrains Runtime on Windows and X11 a tap arrives
  as a mouse click once the finger lifts (press and release back to back, so nothing is held), and a drag as mouse
  wheel scrolling, which the desktop `gestureDetector`'s `Scroll` handler turns into `onPointerZoom`; only the primary
  finger is passed on. An app that translates the runtime's events into `PointerType.Touch` pointers (the Showcase's
  `app/desktop/.../TouchScreen.kt`) gets touches with ids far from `0`, which the filter above drops, so games stop
  reacting to taps at all there. The README's "Touchscreens on Desktop" section is the consumer-facing version of
  this; keep the two in sync.
- **Android**, **iOS**, and **Web**: `isMultiTouchEnabled = true`; all pointer IDs are forwarded.
- **Android** and **iOS**: `detectTransformGestures` fires `onPointerZoom` from pinch gestures.
- **Web**: touch pinch does not reach `onPointerZoom` (CMP-6957, the TODO in `PlatformExtensions.web.kt`).
  Desktop-browser trackpad pinches arrive as Ctrl+wheel events through the scroll path; the scroll handler consumes
  nothing, so Compose does not `preventDefault()` them and the browser page may zoom as well (not verified).
- **Web mouse buttons** (checked in headless Chrome): Compose cancels `contextmenu`, so a right click opens no menu, but
  not the back and forward buttons' `mouseup`, whose default action navigates the browser's history; the plugin leaves
  that to the page (the README shows how), since the Showcase's own navigation relies on that history.
- **Web mouse capture**: the browser sends a mouse's events to whatever it is over, and Compose captures only touches, so the web
  `gestureDetector` captures the mouse on its first press (`captureMouse`), which the browser undoes with the last release.
  Without it a button released outside the canvas stays held until the mouse is back. `MouseCaptureTest` (`webTest`) holds it.
- Scroll-to-zoom factor (`scrollZoomFactor`): `exp(-delta · k)`, k = 0.05 per wheel notch on Desktop/iOS and 0.005 per pixel on the Web (line/page delta modes converted to pixels first); always > 0 and symmetric (the exponent is clamped to ±10).

## Cursor control (`tryToMoveHoveringPointer`)
Only functional on **Desktop** (uses `java.awt.Robot.mouseMove`). With several viewports of one instance it is moved within
the one laid out last. Skipped on Linux (Robot breaks
cursor behavior). No-op on Android, iOS, Web. The `densityMultiplier` (= `1 / density`) is
captured from `LocalDensity` in the manager's `Composable()` override and applied to convert
logical pixels to physical screen coordinates. On desktop it needs the engine's `windowState` to be set; while it is
unset (or the window position is not yet determined) the function returns `false`. The target is content-relative,
while `windowState.position` is the frame's: the content's offset inside the frame is measured at layout time
(`positionOnScreen` minus `positionInRoot` minus the window's outer position), so a decorated window's title bar and
Windows' invisible resize borders are accounted for. It starts at zero until the first layout.

The return value ("was the cursor actually moved, so expect one synthetic move event") is computed
synchronously inside `setPointerPosition` by comparing the target AWT coordinates against
`MouseInfo.getPointerInfo().location` before warping. It must NOT be derived by observing
`hoveringPointerPosition` around the warp: the synthetic move event only arrives through the AWT
queue later, so such a check just races the flow's background collector and returns timing noise —
which breaks the skip-one-event parity used by the relative-movement games (Wallbreaker,
Space Squadron).

## Cancellation resilience
Compose can cancel pointer input on the node at any time (on Android, `AndroidComposeView` does it
whenever the tool type or input source of a MotionEvent changes — a palm/finger reclassification
during a multi-finger gesture is enough). It signals this by synthesizing an event in which every
held pointer is reported as released with the up-transition already consumed, then immediately
re-delivers the still-down pointers as brand new presses.

That synthetic release closely resembles a real finger lift: it is recognized by the up-transition
being already consumed while the position and timestamp repeat the previous ones verbatim (the chained
`detectTransformGestures` also consumes releases, but only ones that carry an actual position change,
which is how an ordinary finger lift during a pinch stays distinguishable). Such a release is not
dispatched right away: the pointer stays pressed and
its id goes into `postponed` with a short tick countdown. A pointer that comes
back is dropped from that map (or pressed anew, if a tick on another thread released it just before) and continues as a regular `onPointerOffsetChanged`, so actors never
see a spurious press/release pair; a pointer that never returns (a genuine `ACTION_CANCEL`) is
released from `onUpdate` once the countdown expires. Unconsumed releases are dispatched immediately
as before, so normal taps keep their latency. The deferred release depends on ticks running: if the
`TickSource` is stopped during the grace window, the release lands within the first two ticks after it resumes.

## Focus safety
On focus loss (`StateManager.isFocused = false`), `PressedPointers` is emptied in one step on the main thread, and a synthetic
`onPointerReleased` is dispatched for every pointer that was held (at its last known position) — the platform
can steal an in-flight touch (e.g. dragging down the iOS status bar) without sending a release, so
actors that track pointer state across frames would otherwise be stuck with a ghost pointer. New press
events are guarded by `isFocused.value` checks inside the event loop.

## `isActiveAboveViewport` parameter
Determines whether input is captured from the full window (`processOverlayModifier`) or only when
the pointer is inside the viewport (`processModifier`).

## Throttled position publishing and idle sharing
A pointer's move-while-held events overwrite its position in place (`PressedPointer`) and raise `hasMoved`; the next
`startTick` publishes them, so a high-frequency stream of move events pays one immutable map per tick instead of one per raw
event, and one that comes while the positions are read has them read again, so that a tick never sees a later move without
an earlier one. `onPointerOffsetChanged` still fires immediately per event — only the polled
`pressedPointerPositions`/`handleActivePointers` path is batched to tick cadence. A released pointer takes its position with
it, so a stale move can't resurrect it.

`pressedPointerPositions` is shared with `SharingStarted.WhileSubscribed()`, so it does no work while nothing is collecting
it (idle-throttled ticks, or simply no UI displaying pointer state). It is wrapped in a local `SyncStateFlow` whose `.value`
always reads the positions themselves, so reads stay correct even while the underlying flow is idle — this mirrors the engine's own `SyncStateFlow` (not reused directly: it's `internal`
to the `engine` module and not visible across the module boundary).

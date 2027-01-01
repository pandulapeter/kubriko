<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# plugin-gamepad-input

Provides gamepad event dispatch to Actors and Managers via `GamepadInputManager` and the `GamepadInputAware`
trait, in a single layout shared by all four platforms.

## Key Files

- `src/commonMain/.../GamepadInputManagerImpl.kt` — polls the platform handler once per tick, applies the dead
  zone, diffs the buttons and dispatches to the Actors; hosts the composition's focus-navigation frame loop
- `src/commonMain/.../implementation/GamepadFocusNavigator.kt` — the focus-navigation state and per-frame step
  (direction, repeat delay, activation and back edges) the manager's frame loop delegates to
- `src/commonMain/.../GamepadState.kt` — the public, reused per-slot state object
- `src/commonMain/.../GamepadButton.kt` — the shared button layout; `bitMask` is the ordinal-derived bit
- `src/commonMain/.../GamepadFocusNavigationHost.kt` — the app-facing half of focus navigation: the `GamepadFocusNavigationHost` Composable
- `src/commonMain/.../GamepadFocusNavigationHostState.kt` — what a host hands the manager: its focus and input mode managers and its back action
- `src/commonMain/.../GamepadFocusNavigation.kt` — the `onGamepadActivation` Modifier and its element (shares the `GamepadFocusNavigationKt` JVM facade with the host)
- `src/commonMain/.../GamepadActivationNode.kt` — the focus-event node behind `onGamepadActivation`
- `src/commonMain/.../implementation/RawGamepadState.kt` — what the platform handlers write into
- `src/*/kotlin/.../GamepadEventHandler.*.kt` — platform-specific backend (one per target)

## Internal Architecture

Two arrays of `MAX_GAMEPAD_COUNT` entries, both allocated once and mutated in place:
- `rawGamepads` — filled by the platform handler with values exactly as the platform reports them
- `gamepads` — the public `GamepadState` objects, derived from the raw ones each tick

`virtualGamepads` holds what `connectVirtualGamepad` connected: a slot that has one reads its `RawGamepadState` instead
of the platform's, so it goes through the same dead zone, trigger, and diffing code. With no platform handler (nothing
composed the manager) the per-tick loop still runs while a virtual pad is connected or a slot has yet to be reported
disconnected, and a replaced handler leaves the virtual slots connected. The composition replaces it, so the next tick resets its slots.

A tap shorter than a tick is latched, as the keyboard and pointer plugins do: `RawGamepadState` notes what went down until the
manager has reported it (`takeButtons`), so it is pressed for one tick, and a held button pressed again is reported released
first. Nothing is latched while the game is unfocused, where Android's events go on arriving but no tick may come to report
them. Those events reach it whenever they come, on the main thread, whichever one the game ticks on, so what is held and what was
tapped are one atomic value: a tick that saw one of the two before the other would report a single press twice.

The other backends only offer the current values, so the manager also polls once no tick has for 40 ms (`pollBetweenTicks`), which
goes on during a tick that takes long and while the tick source is stopped, since only a timer notices a tick that doesn't come.
It polls as Jamepad drops SDL's button events and a `GCController`'s handlers and the queue it calls them on belong to the app,
and skips a poll while another is running (`isPolling`). A browser and iOS only update the values on the main thread, without a
history: a tap during a long tick on that thread is lost there.

Each backend is read on one thread only, whichever one the game ticks on. The desktop's tick asks for a poll (`JamepadRuntime`)
and waits for it for a millisecond at most, or not at all with no gamepad connected, then taking what the previous one found,
while iOS leaves a tick on another thread than the main one to the polls in between, which then come every 16 ms (`isPollableHere`).

Slots are sticky in every backend: a controller keeps the index it was first given until it disconnects.

The manager, not the platform code, applies the radial dead zone, and `RawGamepadState` derives the digital `LEFT_TRIGGER` /
`RIGHT_TRIGGER` buttons from the analog values. Triggers are the one input every platform reports differently
(axis, button, or both), so normalising them in one place is what keeps the layout identical everywhere.

On Android the triggers and the D-pad each arrive from two independent sources - an axis and a key event - which
`GamepadSources` keeps apart for each slot and merges (larger value, or bitwise OR). Writing either source
straight into `RawGamepadState` would let the axis path, which runs on every motion event, clear what the key
path set on a device that only has one of the two.

Android only reports changes, so nothing tells it what was let go of while the game was in the background. The handler's
`onFocusLost` therefore clears the raw state and those arrays, the pads staying connected. The manager calls it from
`StateManager.isFocused`, not from `onUpdate`, which the viewport's tick source doesn't call while unfocused. What a
polled platform read last it marks as `isOutdated` instead, and leaves it alone until a poll has finished with the focus back,
which the first tick may come before: a button held all along is then not released and pressed anew, which would activate the
focused control, and one let go of meanwhile isn't pressed.

## Focus Navigation

`isFocusNavigationEnabled` makes the gamepad walk **Compose's own focus**, and it is entirely common code — no
platform backend has any part in it, so every target behaves identically. The left stick (reduced to whichever
axis it leans on hardest, Compose having no diagonal to move focus in) and the D-pad call
`FocusManager.moveFocus`, repeating on a delay while a direction is held, the way a held arrow key does.

A directional search only walks the **siblings** of the focused Composable, so a focus parked on a container -
a root that holds it so the game can read keys, which is what most games with a menu look like - has nowhere to
step. A failed step therefore falls back to `FocusDirection.Enter`, which is what Compose does for a D-pad
center, but only while the focus is on nothing the manager knows about: once it is on a declared control,
reaching the end of a list steps out of it rather than dropping into that control's own insides.

The one thing Compose cannot do for us is **activate** the focused control: `clickable` reacts to Enter, Space
and D-pad-center *key events*, and there is no public, portable way to put a key event into the focus system.
So a control declares its own action with `Modifier.onGamepadActivation(manager) { … }`, whose `Modifier.Node`
implements `FocusEventModifierNode` and claims a single slot on the manager while it is the focused one.
`GamepadButton.SOUTH` invokes whatever holds that slot. Everything else — traversal order, geometry, focus
state, focus visuals — stays Compose's.

The per-frame step and its state live in `GamepadFocusNavigator`, which reads the pads, the host stack and the
focused activation target and can be tested with a fake `FocusManager`; the manager keeps the frame loop below and
calls into it. It runs off the frames of the composition (`Manager.Composable`), not off `onUpdate`, so the focus is moved from
the thread the composition runs on whichever one the game ticks on. **It only asks for frames while the pads are
asking something of the focus**: the pad state it reads is only refreshed when `onUpdate` polls, so the loop sleeps
until a poll finds a direction or one of its buttons held (plus the one frame that sees them let go, which is what
keeps press and release edges exact), and while the window is unfocused, whose pads nobody polls - their last state
is taken as the resting one when the focus comes back. A controller resting in a menu costs no frames, where a frame
loop reading unchanged state would redraw the whole window at the display's rate on most platforms. A game that
wants its menus navigable while paused therefore has to keep ticking the instance that holds this manager, as
before. `LocalFocusManager` read there is the **window's**, not the viewport's, so the focus it moves is the whole
UI's.

Gamepad input also claims `InputMode.Keyboard` on the host's `InputModeManager`, the same claim Compose makes for
the arrow keys. Compose decides from the window's input mode both whether a `clickable` is a focus target at all
and whether holding the focus is worth drawing, and a tap or a mouse click puts it into touch mode - without the
claim, a player who touched the screen once would be left steering a focus nothing draws, or none at all.

Which composition the sticks drive is a **stack**, not that one manager: Compose gives a `Popup` or a `Dialog` a
focus system of its own, so content shown in one places a `GamepadFocusNavigationHost` and the innermost host on
screen wins, with the one behind it taking the sticks back on dismissal. The viewport hosts the window's own, so
a game only ever places one for content Compose has moved out of the window - or to claim the host's `onBack`,
which is what `GamepadButton.EAST` runs and the reason a screen with nothing of its own to focus may still want
one. The focused activation targets are a stack for the same reason: a popup's focus system has its own focused
control while the one that opened it goes on holding the focus behind it, so dismissing the popup leaves that
control current again without Compose having to focus it a second time.

Buttons are diffed against the previous tick to produce the discrete pressed/released callbacks. On focus loss
the inputs are zeroed and every held button is reported as released by the next tick, but the pad stays connected (no second
`onGamepadConnected` on refocus). The viewport's tick source only makes that tick once the focus is back, which then reports
a button of a polled platform as released only if it was let go of. On disconnection - including a replaced platform handler - the pad is also
reported disconnected. Either way an Actor can't be left acting on an input that is no longer there.

## Platform Differences

| Platform | Backend | Gotcha |
|---|---|---|
| Android | `OnGenericMotionListener` and `OnUnhandledKeyEventListener` on the decorView, one pair per window (`WindowGamepadEvents`), shared by every handler | Consuming the joystick motion events suppresses the system's synthetic `KEYCODE_DPAD_*` events for the left stick. The D-pad's key events are left unconsumed, so that the keyboard-input plugin hears them as arrow keys, whose listener does the same for this one |
| Desktop (JVM) | Jamepad (SDL2) | One SDL instance per process, reference counted across `Kubriko` instances, and initialized, polled, and closed on one thread of its own (`JamepadRuntime`), since SDL hears of a gamepad plugged in or out on macOS in the run loop of the thread that initialized it; a native library that fails to load leaves the plugin inert. Slots are keyed by the SDL joystick instance ID, since SDL renumbers device indices when a device is removed; Jamepad's `maxNumControllers` is a window of device indices (every joystick counts, gamepad or not), not a pad count. Each `GamepadInputManager` assigns its own slots, so two instances started at different times can give the same pad different slots, as on Android |
| iOS | `GameController` framework | Vertical axes point upwards there and are negated; controllers without an extended profile are ignored. Each slot's element objects are resolved once when its controller connects, since every Objective-C object read off the profile is a fresh Kotlin wrapper and a poll would otherwise allocate one per element |
| Web (Wasm) | Gamepad API | Gamepads stay invisible until the player presses a button; pads whose `mapping` is not `"standard"` are treated as not connected. When the page's permissions policy blocks the Gamepad API (a cross-origin iframe without `allow="gamepad"`), the plugin stays inert |

## Key API Details

- `handleGamepadState(gamepad)` — called every tick while focused, once per **connected** gamepad; nothing is dispatched for
  empty slots
- `isFocusNavigationEnabled` is meant to be on only while a menu is up; a game reading the same stick would
  otherwise have every push also move the focus around the UI behind it
- `GamepadState` instances are reused - consumers that want to keep values must copy them out
- `gamepads` is a plain `List` rather than a `StateFlow`, because its entries mutate in place; observe
  `connectedGamepadCount` for hot plugging instead
- Sticks use the coordinate system of the engine: positive Y points downwards
- Face buttons are named by position (`SOUTH`/`EAST`/`WEST`/`NORTH`), not by the letters printed on them

## Gotchas

- Do not allocate inside `handleGamepadState` — it runs every tick for every connected gamepad
- Android only: setting the generic motion listener on the decorView replaces any listener of the app already there
- Android only: the listeners are on the window of the Activity, found through any `ContextWrapper`s; a dialog's own window is not listened to
- Jamepad ships native libraries for Windows, macOS and Linux, which adds a few MB to a desktop distributable
- Desktop ships `src/desktopMain/resources/kubriko-gamepad-mappings.txt`, and it is not optional: Jamepad loads a
  mapping database during `initSDLGamepad` and prints a caught `IOException` at full stack-trace volume when it
  finds none, its own default path (`/gamecontrollerdb.txt`) naming a file the artifact does not contain. The
  bundled file is deliberately empty of mappings - SDL's compiled-in database stays in charge either way, so the
  only thing it changes is the noise. It sits at the classpath root because that is where Jamepad looks, under
  Kubriko's own name rather than the default one so that a game shipping a real `gamecontrollerdb.txt` keeps it.
  SDL accepts a comment-only database, but never let the file become empty: `SDL_RWFromMem` rejects a zero-length
  buffer, which would put the stack trace back.

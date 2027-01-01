<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# plugin-keyboard-input

Provides keyboard event dispatch to Actors and Managers via `KeyboardInputManager` and the `KeyboardInputAware` trait.

## Key Files

- `src/commonMain/.../KeyboardInputManagerImpl.kt` — core state machine; turns the platform events and the ticks into callbacks
- `src/commonMain/.../HeldKeys.kt` — the keys held, shared between the main and the ticking thread
- `src/commonMain/.../KeyboardInputAware.kt` — trait interface for Actors/Managers
- `src/commonMain/.../implementation/KeyboardEventHandler.kt` — the platform key-event source interface and its `expect` factory; `src/*Main/.../implementation/KeyboardEventHandler.*.kt` — one actual per target
- `src/commonMain/.../extensions/KeyExtensions.kt` — convenience helpers on `Key`

## Internal Architecture

The keys go down and up on the main thread (the platform's events, focus loss, a replaced window) while a tick may run on
another one, so everything a tick reads is one immutable state in `HeldKeys`, only replaced as a whole. No lock is held
while an Actor is called, which is on the thread the event came on. The state allocates only when a key goes down or up:
- `active` — the keys reported as held; handed to `handleActiveKeys()` as it is, so a tick with a held key allocates nothing
- `tapped` — a one-tick latch: every press is recorded here too, and `takeActive` hands it out with `active` and empties it in
  one step, so a key tapped and released entirely between two ticks (common at low/throttled frame rates) still appears in
  `handleActiveKeys` for exactly one tick, and a press during a tick is left to the next one
- `codes` — what `isKeyPressed` reads

A `hasSentEmptySet` guard prevents repeated empty-set broadcasts after all keys are released, and while the game is
unfocused but the keys aren't released yet, what is sent is empty. Discrete `onKeyPressed`/`onKeyReleased` fire off-tick and
need no latch. `isKeyPressed` stays strictly live (no latch) per its contract — use `handleActiveKeys` (or `onKeyPressed`)
for tick-accurate taps.

On focus loss, all active keys are flushed immediately, on the main thread like the platform key events, to prevent stuck-key state.

## What Each Backend Hears

- **Desktop**: an AWT listener on the whole toolkit — every key event of every window of the JVM, including keys typed into a Compose `TextField` and the ones Compose uses for focus traversal
- **Web**: `keydown`/`keyup` listeners on `window` — every key event of the page, including keys typed into Compose text fields
- **Android**: `OnUnhandledKeyEventListener` on the decor view of the Activity (found through any `ContextWrapper`s; a dialog's own window is not listened to), one per window shared by every handler (`WindowKeyEvents`), since the system stops at the first listener that consumes an event — only events no view consumed; Compose consumes arrows and Tab when they move its focus, and a focused `clickable` consumes Enter, Space and D-pad center
- **iOS**: `GCKeyboard` — every hardware key, whatever Compose has focused

## Platform Differences

| Platform | Backend | Gotcha |
|---|---|---|
| Desktop (JVM) | AWT `KeyEvent` | Right-hand modifiers report the left `Key`; the numpad's Enter reports `Key.Enter`, not `Key.NumPadEnter` as elsewhere |
| Web (Wasm) | `KeyboardEvent.code` | `KeyboardEvent.code` mapped with the plugin's own table (falling back to `KeyboardEvent.key` for virtual keyboards, as Compose does); right-hand modifiers report the left `Key` (as on Desktop); unmapped keys are ignored. Keys held when the window loses focus are reported as released then, since the browser sends no `keyup` for them |
| Android | `KeyEvent` | Some input sources repeat a held key as a release and a press at the same moment, so a release is only reported once no press followed it for 20 ms (`RepeatedKeyFilter`, by the events' own times), on the main thread like the key listener. Mapped keys are consumed, or Escape would act as Back, but for the D-pad keys of a gamepad: the gamepad-input plugin's listener needs those too, and either of the two may be called first |
| iOS | GameController `GCKeyboard` (process-wide handler shared by all instances; it replaces any `keyChangedHandler` the app itself installs on the coalesced keyboard) | Hardware keyboards only (the software keyboard sends no key events); keys are heard whatever Compose has focused, like Desktop and Web. Keys held when the keyboard disconnects are reported as released then |

## Modifiers Held on Both Sides

Desktop and Web report both Shifts (Ctrls, Alts, Metas) as the left `Key`, so `HeldKeySides` keeps which sides are held and
releases the `Key` with the last. Releases go missing (while both Shifts are held, Windows and macOS tell only of the last one),
so an event saying that the modifier is up always wins, or the `Key` would stay held for good. On Linux (AWT and Chrome alike) a
modifier's own release says that even while its other side is held, but every release arrives there, so only the events of other
keys are asked (`isEveryReleaseTold`). There a browser says of AltGr, the right Alt, that AltGraph is down and Alt isn't, so either
counts as Alt (`isModifierDown`).

## Key API Details

- `onKeyPressed(key)` / `onKeyReleased(key)` — fire once per event, NOT on OS key-repeat
- Every `onKeyReleased` follows exactly one `onKeyPressed` of the same instance (or is the focus-loss flush of a held key); a release of a key never reported as pressed is dropped. Presses are focus-gated, so this is what keeps the Desktop listener, which is JVM-wide (it sees every window's keys), from reporting other windows' keys
- `handleActiveKeys(keys: Set<Key>)` — called every tick with the held set while a key is held or was tapped, then once with an empty one; use for smooth movement
- `isKeyPressed(key)` reads the held keys live, not the per-tick snapshot, from a `LongArray` in `HeldKeys` (a `Set<Key>` boxes the `Key` on every lookup), so polling it every frame allocates nothing
- `KeyboardInputAware` can be applied to **Managers** as well as Actors
- `pressKey` / `releaseKey` are the platform events' own path (`onKeyPressed` / `onKeyReleased`), so injected keys obey every rule above, focus gating included

## `KeyExtensions` Helpers

```kotlin
keys.directionState    // KeyboardDirectionState from WASD/arrow keys
keys.zoomState         // KeyboardZoomState from +/- keys
keys.hasLeft/Right/Up/Down  // Boolean shortcuts
Key.displayName          // Human-readable label
```

## Gotchas

- Keys typed into a text field reach the game on Desktop, Web and iOS; Compose focus traversal and focused clickables can consume arrows, Tab, Enter and Space before the game sees them on Android
- Key repeat from the OS is swallowed; `onKeyPressed` fires exactly once per physical press
- Web: keys missing from the plugin's web table (media keys, `PrintScreen`, `Pause`, …) are ignored, not reported as `Key.Unknown`
- Android: every release arrives 20 ms late (see the table)
- Do not allocate inside `handleActiveKeys` — it runs on every tick a key is held
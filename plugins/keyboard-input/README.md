<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Keyboard Input Plugin

The Keyboard Input plugin provides a way to handle keyboard events. It allows actors to react to key presses, releases, and continuous key states.

## Features

- **Global Key Tracking**: Check the state of any key at any time using the `KeyboardInputManager`.
- **Actor Integration**: Add the `KeyboardInputAware` trait to any actor to receive keyboard event callbacks.
- **Convenience Extensions**: Helper properties for common input patterns like WASD/Arrow key movement and zoom controls.

## Usage

### 1. Register the Manager

Add the `KeyboardInputManager` to your `Kubriko` instance:

```kotlin
val kubriko = Kubriko.newInstance(
    KeyboardInputManager.newInstance(),
    // ... other managers
)
```

### 2. Use the KeyboardInputAware Trait

Implement the `KeyboardInputAware` interface in your actor:

```kotlin
class PlayerActor : Positionable, Dynamic, KeyboardInputAware {
    override val body = PointBody()
    private var direction = 0

    override fun onKeyPressed(key: Key) {
        if (key == Key.Spacebar) {
            // Jump!
        }
    }

    override fun handleActiveKeys(activeKeys: ImmutableSet<Key>) {
        direction = when {
            activeKeys.hasLeft == activeKeys.hasRight -> 0
            activeKeys.hasLeft -> -1
            else -> 1
        }
    }

    override fun update(deltaTimeInMilliseconds: Int) {
        body.position += SceneOffset.Right * (0.5f * direction * deltaTimeInMilliseconds)
    }
}
```

`handleActiveKeys` is called on every tick while a key is held, and once with an empty set after the last one is released. It
gets no delta time, so it only stores the direction here, and `update` does the moving at the same speed at any frame rate.

All three callbacks also arrive while the game is paused (`update` doesn't), so check `StateManager.isRunning` where a key
press shouldn't do anything then. Losing focus releases every held key.

### 3. Accessing Key State Manually

You can also query the manager directly from other managers or actors:

```kotlin
val keyboardManager = kubriko.get<KeyboardInputManager>()
if (keyboardManager.isKeyPressed(Key.W)) {
    // ...
}
```

### 4. Input Without a Keyboard

`pressKey` and `releaseKey` press and release a key as the keyboard would, for a test, a replay, or an on-screen button:

```kotlin
keyboardManager.pressKey(Key.Spacebar)
// ...
keyboardManager.releaseKey(Key.Spacebar)
```

## Platform Notes

Keys typed into a text field reach the game on Desktop, Web and iOS, so a game that mixes text input with keyboard
control should ignore keys while its text field is focused. On Android, Compose focus traversal and focused clickables
can consume arrows, Tab, Enter and Space before the game sees them; keep Compose focus off in-game controls (for
example with `focusProperties { canFocus = false }`) if the game listens to those keys.

The web names a key by its position on a US keyboard, while the desktop names it by the player's layout: the key right of T is `Key.Y`
on the web even on a German keyboard, where the desktop reports `Key.Z`. WASD is therefore always the same four keys on the web, but not
on the desktop with a French keyboard, so let players choose their keys, or offer the arrow keys as well.

On Android, the D-pad of a gamepad that reports it as key events arrives as arrow keys. Those are left unconsumed, so that the
`gamepad-input` plugin hears them as well, and so Android's own focus navigation may react to them too.

## Public Artifact

The artifact for this module is:
`io.github.pandulapeter.kubriko:plugin-keyboard-input`

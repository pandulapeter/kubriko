/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.keyboardInput

import androidx.compose.ui.input.key.Key
import com.pandulapeter.kubriko.actor.Actor
import kotlinx.collections.immutable.ImmutableSet

/**
 * A trait that can be added to an [Actor] to make it aware of keyboard input. The callbacks also arrive while the game is
 * paused, but not while it is unfocused.
 */
interface KeyboardInputAware : Actor {

    /**
     * Called on every tick while at least one key is held down, and once with an empty set after the last one is released.
     * A key pressed and released between two ticks is reported for one tick, however far apart they are, even if the
     * [com.pandulapeter.kubriko.helpers.TickSource] was stopped meanwhile.
     *
     * It receives no delta time, so movement belongs in `Dynamic.update()`, with this only storing what is held.
     *
     * @param activeKeys The set of all keys currently pressed.
     */
    fun handleActiveKeys(activeKeys: ImmutableSet<Key>) = Unit

    /**
     * Called when a key is first pressed.
     *
     * The web names a key by its position on a US keyboard, the desktop by the player's layout: the key right of T is [Key.Y] on
     * the web even on a German keyboard, where the desktop reports [Key.Z].
     *
     * @param key The key that was pressed.
     */
    fun onKeyPressed(key: Key) = Unit

    /**
     * Called when a key reported through [onKeyPressed] is released, or when the instance loses focus while it is
     * held. Every release follows exactly one press.
     *
     * Android reports it about 20 milliseconds late, since some input sources repeat a held key as releases and presses, which
     * this leaves out. One that takes longer than that between the two still reports a held key as tapped repeatedly.
     *
     * @param key The key that was released.
     */
    fun onKeyReleased(key: Key) = Unit
}

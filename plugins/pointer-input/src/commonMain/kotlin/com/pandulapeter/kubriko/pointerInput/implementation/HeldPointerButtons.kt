/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.pointerInput.implementation

import androidx.compose.ui.input.pointer.PointerId
import com.pandulapeter.kubriko.pointerInput.PointerButton
import com.pandulapeter.kubriko.pointerInput.PointerButtonSet
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * The buttons each pressed pointer holds. Written on the main thread with the rest of the pointer state; the held sets
 * live in an immutable map so a game can read them from the thread that ticks it. Every pressed pointer holds at least
 * one button.
 */
internal class HeldPointerButtons {
    private val held = MutableStateFlow(persistentMapOf<PointerId, PointerButtonSet>())

    /**
     * The same one-tick latch as the manager's for positions: the buttons of a pointer pressed since the previous tick,
     * so a pointer tapped between two ticks is still reported with them.
     */
    private val pressedSinceLastTick = mutableMapOf<PointerId, PointerButtonSet>()

    operator fun get(id: PointerId) = held.value[id] ?: PointerButtonSet.Empty

    fun getIncludingTapped(id: PointerId) = get(id) + (pressedSinceLastTick[id] ?: PointerButtonSet.Empty)

    fun press(id: PointerId, buttons: PointerButtonSet) {
        val newlyPressed = buttons - get(id)
        held.update { it.put(id, buttons) }
        if (!newlyPressed.isEmpty) {
            pressedSinceLastTick[id] = (pressedSinceLastTick[id] ?: PointerButtonSet.Empty) + newlyPressed
        }
    }

    fun keepOnly(id: PointerId, buttons: PointerButtonSet) = held.update { it.put(id, buttons) }

    /**
     * Forgets the pointer [id], returning the buttons it held: [PointerButton.Primary] for one pressed before this
     * tracked it.
     */
    fun release(id: PointerId): PointerButtonSet {
        val buttons = get(id)
        held.update { it.remove(id) }
        return if (buttons.isEmpty) PointerButtonSet.of(PointerButton.Primary) else buttons
    }

    fun releaseAll(): PersistentMap<PointerId, PointerButtonSet> {
        val buttons = held.value
        held.value = persistentMapOf()
        pressedSinceLastTick.clear()
        return buttons
    }

    fun onTick() = pressedSinceLastTick.clear()
}

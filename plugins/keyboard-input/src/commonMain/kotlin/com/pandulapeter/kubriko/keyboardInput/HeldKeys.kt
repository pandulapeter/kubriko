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
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update

/**
 * The keys held. Pressed and released on the main thread while the game may tick on another one, so everything is one
 * immutable [State], only replaced as a whole.
 */
internal class HeldKeys {

    /**
     * @param active The keys reported as held on every tick.
     * @param tapped The keys pressed since the previous tick, whether or not they are still held, so that one released
     * before the next tick is still reported by it.
     * @param codes The codes of the keys pressed until every handler heard of their release, in a primitive array: a
     * `Set<Key>` boxes the `Key` value class on every lookup. A few keys are held at a time, so a scan is fast.
     */
    private class State(val active: PersistentSet<Key>, val tapped: PersistentSet<Key>, val codes: LongArray)

    private val state = MutableStateFlow(State(persistentSetOf(), persistentSetOf(), LongArray(0)))

    val firstActive get() = state.value.active.firstOrNull()

    operator fun contains(key: Key): Boolean {
        val codes = state.value.codes
        for (index in codes.indices) {
            if (codes[index] == key.keyCode) return true
        }
        return false
    }

    fun press(key: Key) = state.update { State(it.active.adding(key), it.tapped.adding(key), it.codes.without(key) + key.keyCode) }

    /**
     * Has [key] reported as held no longer, though it stays among the keys held until [finishRelease]. Returns whether it
     * was reported as held, which is true for one caller only.
     */
    fun startRelease(key: Key) = key in state.getAndUpdate { State(it.active.removing(key), it.tapped, it.codes) }.active

    fun finishRelease(key: Key) = state.update { State(it.active, it.tapped, it.codes.without(key)) }

    fun forgetTaps() = state.update { it.withoutTaps() }

    /**
     * What a tick reports: the keys held and the ones tapped since the previous call. Only allocates after a press.
     */
    fun takeActive(): ImmutableSet<Key> {
        val taken = state.getAndUpdate { it.withoutTaps() }
        return if (taken.tapped.isEmpty()) taken.active else taken.active.addingAll(taken.tapped)
    }

    private fun State.withoutTaps() = if (tapped.isEmpty()) this else State(active, persistentSetOf(), codes)

    private fun LongArray.without(key: Key): LongArray {
        val index = indexOf(key.keyCode)
        return if (index < 0) this else LongArray(size - 1) { this[if (it < index) it else it + 1] }
    }
}

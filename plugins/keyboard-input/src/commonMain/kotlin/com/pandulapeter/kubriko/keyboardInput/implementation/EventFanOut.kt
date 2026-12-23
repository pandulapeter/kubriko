/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.keyboardInput.implementation

/**
 * Hands every event to all of its listeners, and only then tells whether any of them used it.
 *
 * A listener may add or remove one while an event is handed out, which takes effect from the next event.
 */
internal class EventFanOut<E> {
    private var listeners = emptyList<(E) -> Boolean>()

    val isEmpty get() = listeners.isEmpty()

    fun add(listener: (E) -> Boolean) {
        listeners = listeners + listener
    }

    fun remove(listener: (E) -> Boolean) {
        listeners = listeners.filter { it !== listener }
    }

    /** Allocates nothing. */
    fun dispatch(event: E): Boolean {
        val currentListeners = listeners
        var isUsed = false
        for (index in currentListeners.indices) {
            if (currentListeners[index](event)) isUsed = true
        }
        return isUsed
    }
}

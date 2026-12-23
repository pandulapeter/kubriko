/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.components

/**
 * The values a buffered field (or the page editor) reported and hasn't seen come back from the model yet, telling its own late echoes from
 * changes made elsewhere (by undo, by the AI, or by another item taking its place).
 */
public class SentValues<T> {
    private val pending = ArrayDeque<T>()

    /**
     * Whether everything reported came back.
     */
    public val isEmpty: Boolean get() = pending.isEmpty()

    /**
     * Remembers [value] as reported, until it comes back.
     */
    public fun add(value: T): Unit = pending.addLast(value)

    /**
     * Forgets [value], which was reported but not taken, so it won't come back.
     */
    public fun forget(value: T) {
        pending.remove(value)
    }

    /**
     * Forgets every value reported.
     */
    public fun clear(): Unit = pending.clear()

    /**
     * Whether [value] is one the field reported, forgetting it and everything reported before it; forgets all of them
     * when it isn't.
     */
    public fun isEcho(value: T): Boolean {
        val index = pending.indexOf(value)
        if (index < 0) {
            pending.clear()
            return false
        }
        repeat(index + 1) { pending.removeFirst() }
        return true
    }
}

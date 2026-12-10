/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.manager

/**
 * A tick-thread-private `ArrayList` copy of a published persistent list, refilled only when the list's reference
 * changes. Walking a persistent list allocates an iterator (removed only where the JIT's escape analysis happens to
 * apply, and never on Android or the web) and indexing it is a trie walk, while the copy is indexed in O(1), so the
 * per-tick loops read their lists through one of these.
 */
internal class ListMirror<T> {
    private var source: List<T>? = null
    private val items = ArrayList<T>()

    fun of(list: List<T>): ArrayList<T> {
        if (list !== source) {
            source = list
            items.clear()
            items.addAll(list)
        }
        return items
    }
}

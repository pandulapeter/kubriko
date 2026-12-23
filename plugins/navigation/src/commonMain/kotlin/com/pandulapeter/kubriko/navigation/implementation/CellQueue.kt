/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.navigation.implementation

/**
 * A binary heap of cells, the one with the lowest estimate first. A cell may be in it several times.
 */
internal class CellQueue {
    private var cells = IntArray(INITIAL_CAPACITY)
    private var estimates = FloatArray(INITIAL_CAPACITY)

    var size = 0
        private set

    fun clear() {
        size = 0
    }

    fun add(cell: Int, estimate: Float) {
        if (size == cells.size) {
            cells = cells.copyOf(size * 2)
            estimates = estimates.copyOf(size * 2)
        }
        var index = size++
        while (index > 0) {
            val parent = (index - 1) / 2
            if (estimates[parent] <= estimate) break
            cells[index] = cells[parent]
            estimates[index] = estimates[parent]
            index = parent
        }
        cells[index] = cell
        estimates[index] = estimate
    }

    fun removeFirst(): Int {
        val first = cells[0]
        size--
        val cell = cells[size]
        val estimate = estimates[size]
        var index = 0
        while (true) {
            var child = index * 2 + 1
            if (child >= size) break
            if (child + 1 < size && estimates[child + 1] < estimates[child]) child++
            if (estimates[child] >= estimate) break
            cells[index] = cells[child]
            estimates[index] = estimates[child]
            index = child
        }
        cells[index] = cell
        estimates[index] = estimate
        return first
    }

    private companion object {
        const val INITIAL_CAPACITY = 1024
    }
}

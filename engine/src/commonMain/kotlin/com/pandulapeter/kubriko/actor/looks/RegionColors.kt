/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.actor.looks

/**
 * One color per region of a texture: an open-addressed hash table over plain arrays, so looking a region up neither
 * allocates nor slows down with the number of regions. A table that reaches [MAXIMUM_CAPACITY] starts over, for a sprite
 * whose region slides over its texture.
 */
internal class RegionColors {
    private var capacity = INITIAL_CAPACITY
    private var regions = IntArray(capacity * 4)
    private var argbs = IntArray(capacity)
    private var isUsed = BooleanArray(capacity)
    var size = 0
        private set

    /** Where the region is, for [argbAt], or a negative number when it isn't known. */
    fun indexOf(left: Int, top: Int, width: Int, height: Int): Int {
        val index = slotOf(left, top, width, height)
        return if (isUsed[index]) index else -1
    }

    fun argbAt(index: Int) = argbs[index]

    fun add(left: Int, top: Int, width: Int, height: Int, argb: Int) {
        if ((size + 1) * 2 > capacity) makeRoom()
        val index = slotOf(left, top, width, height)
        if (!isUsed[index]) size++
        isUsed[index] = true
        regions[index * 4] = left
        regions[index * 4 + 1] = top
        regions[index * 4 + 2] = width
        regions[index * 4 + 3] = height
        argbs[index] = argb
    }

    /** The slot holding the region, or the free one it belongs in. */
    private fun slotOf(left: Int, top: Int, width: Int, height: Int): Int {
        val hash = (((left * 31 + top) * 31 + width) * 31 + height) * HASH_MULTIPLIER
        var index = (hash ushr 16) and (capacity - 1)
        while (isUsed[index] && !isRegionAt(index, left, top, width, height)) index = (index + 1) and (capacity - 1)
        return index
    }

    private fun isRegionAt(index: Int, left: Int, top: Int, width: Int, height: Int) = regions[index * 4] == left &&
        regions[index * 4 + 1] == top &&
        regions[index * 4 + 2] == width &&
        regions[index * 4 + 3] == height

    private fun makeRoom() {
        val previousRegions = regions
        val previousArgbs = argbs
        val previousIsUsed = isUsed
        val shouldKeep = capacity < MAXIMUM_CAPACITY
        if (shouldKeep) capacity *= 2
        regions = IntArray(capacity * 4)
        argbs = IntArray(capacity)
        isUsed = BooleanArray(capacity)
        size = 0
        if (!shouldKeep) return
        for (i in previousIsUsed.indices) {
            if (previousIsUsed[i]) {
                add(previousRegions[i * 4], previousRegions[i * 4 + 1], previousRegions[i * 4 + 2], previousRegions[i * 4 + 3], previousArgbs[i])
            }
        }
    }

    private companion object {
        const val INITIAL_CAPACITY = 16
        const val MAXIMUM_CAPACITY = 8192
        const val HASH_MULTIPLIER = -1640531527
    }
}

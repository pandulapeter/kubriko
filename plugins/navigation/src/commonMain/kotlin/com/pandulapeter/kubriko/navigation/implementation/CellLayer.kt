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

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * The cells of the scene for everyone of one radius: in each, the place a walker of that radius stands at and how much room
 * is there, worked out when a search first asks and kept until [forget]. The place is the cell's center, or one near it
 * that is just clear of what the center is too near to, so that a gap is found wherever it lies between the centers.
 *
 * Cells are kept in square chunks, only where a search looked, and all let go once there are too many.
 */
internal class CellLayer(private val surroundings: Surroundings) {
    var radius = 0f
        private set
    var cellSize = 1f
        private set

    /**
     * The room that is enough for the walker, a little less than its radius, since it may touch what it walks along.
     */
    var fittingRoom = 0f
        private set
    private var farthestRoom = 0f
    private var reach = 0f

    /**
     * The places and the room around them, by the index [indexOf] returns.
     */
    var xs = FloatArray(0)
        private set
    var ys = FloatArray(0)
        private set
    var rooms = FloatArray(0)
        private set

    private val chunkXs = IntArray(MAXIMUM_CHUNK_COUNT)
    private val chunkYs = IntArray(MAXIMUM_CHUNK_COUNT)
    private var chunkCount = 0
    private val chunksByHash = IntArray(HASH_SIZE) { NONE }
    private var lastChunk = NONE

    /**
     * Makes this the layer of walkers of [newRadius], forgetting every cell.
     */
    fun reset(newRadius: Float) {
        radius = newRadius
        cellSize = newRadius
        fittingRoom = newRadius - toleranceOf(newRadius)
        farthestRoom = newRadius + cellSize * FARTHEST_ROOM_IN_CELLS
        reach = cellSize * REACH_IN_CELLS
        forgetAll()
    }

    fun cellOf(coordinate: Float) = floor(coordinate / cellSize).toInt()

    /**
     * The index of the cell in [xs], [ys], and [rooms], which holds until the next call.
     */
    fun indexOf(cellX: Int, cellY: Int): Int {
        val index = chunkOf(cellX shr CHUNK_BITS, cellY shr CHUNK_BITS) * CELLS_PER_CHUNK + ((cellY and CHUNK_MASK) shl CHUNK_BITS) + (cellX and CHUNK_MASK)
        if (rooms[index].isNaN()) {
            surroundings.findPlace((cellX + 0.5f) * cellSize, (cellY + 0.5f) * cellSize, radius, reach, farthestRoom)
            xs[index] = surroundings.placeX
            ys[index] = surroundings.placeY
            rooms[index] = surroundings.placeRoom
        }
        return index
    }

    private fun chunkOf(chunkX: Int, chunkY: Int): Int {
        val last = lastChunk
        if (last != NONE && chunkXs[last] == chunkX && chunkYs[last] == chunkY) return last
        var slot = slotOf(chunkX, chunkY)
        while (true) {
            val chunk = chunksByHash[slot]
            if (chunk == NONE) return addChunk(chunkX, chunkY, slot)
            if (chunkXs[chunk] == chunkX && chunkYs[chunk] == chunkY) {
                lastChunk = chunk
                return chunk
            }
            slot = (slot + 1) and (HASH_SIZE - 1)
        }
    }

    private fun addChunk(chunkX: Int, chunkY: Int, freeSlot: Int): Int {
        var slot = freeSlot
        if (chunkCount == MAXIMUM_CHUNK_COUNT) {
            forgetAll()
            slot = slotOf(chunkX, chunkY)
        }
        val chunk = chunkCount++
        if (rooms.size < chunkCount * CELLS_PER_CHUNK) {
            val capacity = max(INITIAL_CHUNK_COUNT, min(chunk * 2, MAXIMUM_CHUNK_COUNT)) * CELLS_PER_CHUNK
            xs = xs.copyOf(capacity)
            ys = ys.copyOf(capacity)
            rooms = rooms.copyOf(capacity)
        }
        rooms.fill(Float.NaN, chunk * CELLS_PER_CHUNK, (chunk + 1) * CELLS_PER_CHUNK)
        chunkXs[chunk] = chunkX
        chunkYs[chunk] = chunkY
        chunksByHash[slot] = chunk
        lastChunk = chunk
        return chunk
    }

    fun forgetAll() {
        chunkCount = 0
        lastChunk = NONE
        chunksByHash.fill(NONE)
    }

    /**
     * Forgets the cells that something within the bounds makes a difference to.
     */
    fun forget(minX: Float, minY: Float, maxX: Float, maxY: Float) {
        val margin = farthestRoom + reach + cellSize
        val minCellX = cellOf(minX - margin)
        val minCellY = cellOf(minY - margin)
        val maxCellX = cellOf(maxX + margin)
        val maxCellY = cellOf(maxY + margin)
        for (chunk in 0 until chunkCount) {
            val firstX = chunkXs[chunk] shl CHUNK_BITS
            val firstY = chunkYs[chunk] shl CHUNK_BITS
            // Compared before anything is subtracted, which overflows for something far enough away.
            if (maxCellX < firstX || minCellX > firstX + CHUNK_MASK || maxCellY < firstY || minCellY > firstY + CHUNK_MASK) continue
            val fromX = max(minCellX, firstX) - firstX
            val toX = min(maxCellX, firstX + CHUNK_MASK) - firstX
            if (fromX > toX) continue
            for (row in max(minCellY, firstY) - firstY..min(maxCellY, firstY + CHUNK_MASK) - firstY) {
                val rowStart = chunk * CELLS_PER_CHUNK + (row shl CHUNK_BITS)
                rooms.fill(Float.NaN, rowStart + fromX, rowStart + toX + 1)
            }
        }
    }

    companion object {
        private const val CHUNK_BITS = 4
        private const val CHUNK_MASK = (1 shl CHUNK_BITS) - 1
        private const val CELLS_PER_CHUNK = 1 shl (2 * CHUNK_BITS)

        // More than twice what the window of one search covers.
        private const val MAXIMUM_CHUNK_COUNT = 512
        private const val INITIAL_CHUNK_COUNT = 16
        private const val HASH_SIZE = 2048
        private const val NONE = -1
        private const val REACH_IN_CELLS = 0.6f
        private const val FARTHEST_ROOM_IN_CELLS = 1.5f
        private const val LARGEST_TOLERANCE = 0.1f
        private const val TOLERANCE_SHARE = 0.05f

        // Large odd primes spread neighboring chunks across the hash's range.
        private fun slotOf(chunkX: Int, chunkY: Int) = ((chunkX * 92837111) xor (chunkY * 689287499)) and (HASH_SIZE - 1)

        /**
         * How much nearer than its radius a walker may come to what it walks along, in scene units.
         */
        fun toleranceOf(radius: Float) = min(LARGEST_TOLERANCE, radius * TOLERANCE_SHARE)
    }
}

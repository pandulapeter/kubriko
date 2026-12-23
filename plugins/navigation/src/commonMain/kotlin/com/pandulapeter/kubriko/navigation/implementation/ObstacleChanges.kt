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

import com.pandulapeter.kubriko.collision.mask.CollisionMask

/**
 * The latest places that something came to be in the way at, or stopped being, by a number that only grows, so that each
 * [com.pandulapeter.kubriko.navigation.Navigator] can go through those since it last looked without being known to anyone.
 */
internal class ObstacleChanges {
    private val bounds = FloatArray(CAPACITY * 4)
    private val masks = arrayOfNulls<CollisionMask>(CAPACITY)
    private val blocked = BooleanArray(CAPACITY)

    /**
     * How many changes there ever were: the number of the next one.
     */
    var count = 0
        private set

    /**
     * Adds a change to the place within the bounds, which [mask] made, or null if it was something else.
     */
    fun add(minX: Float, minY: Float, maxX: Float, maxY: Float, mask: CollisionMask?, isBlocked: Boolean) {
        val slot = count and (CAPACITY - 1)
        bounds[slot * 4] = minX
        bounds[slot * 4 + 1] = minY
        bounds[slot * 4 + 2] = maxX
        bounds[slot * 4 + 3] = maxY
        masks[slot] = mask
        blocked[slot] = isBlocked
        count++
    }

    /**
     * Whether change [number] is still known, rather than replaced by later ones.
     */
    fun isKnown(number: Int) = count - number <= CAPACITY

    fun minX(number: Int) = bounds[(number and (CAPACITY - 1)) * 4]

    fun minY(number: Int) = bounds[(number and (CAPACITY - 1)) * 4 + 1]

    fun maxX(number: Int) = bounds[(number and (CAPACITY - 1)) * 4 + 2]

    fun maxY(number: Int) = bounds[(number and (CAPACITY - 1)) * 4 + 3]

    fun maskOf(number: Int) = masks[number and (CAPACITY - 1)]

    /**
     * Whether something is in the way since change [number], rather than not any more.
     */
    fun isBlocked(number: Int) = blocked[number and (CAPACITY - 1)]

    fun clear() = masks.fill(null)

    private companion object {
        const val CAPACITY = 128
    }
}

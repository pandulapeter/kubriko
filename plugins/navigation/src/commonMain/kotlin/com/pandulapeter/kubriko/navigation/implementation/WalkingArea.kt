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

import kotlin.math.abs
import kotlin.math.max

/**
 * The rectangle the center of a walker stays in. A straight line between two places in it never leaves it, so a way does as long
 * as its places are in it.
 */
internal class WalkingArea {
    private var minX = Float.NEGATIVE_INFINITY
    private var minY = Float.NEGATIVE_INFINITY
    private var maxX = Float.POSITIVE_INFINITY
    private var maxY = Float.POSITIVE_INFINITY

    fun setUnlimited() = set(Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, radius = 0f)

    /**
     * Takes the area a walker of [radius] keeps within the bounds in, which is their middle where they are narrower than it.
     */
    fun set(minX: Float, minY: Float, maxX: Float, maxY: Float, radius: Float) {
        val isTooNarrow = maxX - minX < 2 * radius
        val isTooLow = maxY - minY < 2 * radius
        this.minX = if (isTooNarrow) (minX + maxX) / 2 else minX + radius
        this.maxX = if (isTooNarrow) this.minX else maxX - radius
        this.minY = if (isTooLow) (minY + maxY) / 2 else minY + radius
        this.maxY = if (isTooLow) this.minY else maxY - radius
    }

    /**
     * The nearest coordinate in the area.
     */
    fun nearestX(x: Float) = x.coerceIn(minX, maxX)

    fun nearestY(y: Float) = y.coerceIn(minY, maxY)

    /**
     * How far outside the place is along the axis it is farther out on, zero inside.
     */
    fun distanceOutside(x: Float, y: Float) = max(abs(x - nearestX(x)), abs(y - nearestY(y)))
}

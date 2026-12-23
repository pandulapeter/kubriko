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

import com.pandulapeter.kubriko.navigation.NavigationPath
import kotlin.math.abs
import kotlin.math.max

/**
 * The rectangle the center of a walker stays in. A straight line between two places in it never leaves it, so a way does as long
 * as its places are in it.
 */
internal class WalkingArea {

    /**
     * The bounds the walker keeps within with all of its radius, and those its center does.
     */
    private var left = Float.NEGATIVE_INFINITY
    private var top = Float.NEGATIVE_INFINITY
    private var right = Float.POSITIVE_INFINITY
    private var bottom = Float.POSITIVE_INFINITY
    private var minX = left
    private var minY = top
    private var maxX = right
    private var maxY = bottom

    /**
     * Takes the area a walker of [radius] keeps within the bounds in, which is their middle where they are narrower than it.
     */
    fun set(left: Float, top: Float, right: Float, bottom: Float, radius: Float) {
        this.left = left
        this.top = top
        this.right = right
        this.bottom = bottom
        resize(radius)
    }

    fun copyFrom(other: WalkingArea, radius: Float) = set(other.left, other.top, other.right, other.bottom, radius)

    /**
     * Keeps the bounds for a walker of another [radius].
     */
    fun resize(radius: Float) {
        minX = left + radius
        maxX = right - radius
        minY = top + radius
        maxY = bottom - radius
        if (minX > maxX) {
            minX = (left + right) / 2
            maxX = minX
        }
        if (minY > maxY) {
            minY = (top + bottom) / 2
            maxY = minY
        }
    }

    fun isWithin(left: Float, top: Float, right: Float, bottom: Float) = left == this.left && top == this.top && right == this.right && bottom == this.bottom

    /**
     * The nearest coordinate in the area.
     */
    fun nearestX(x: Float) = x.coerceIn(minX, maxX)

    fun nearestY(y: Float) = y.coerceIn(minY, maxY)

    fun isInside(x: Float, y: Float) = distanceOutside(x, y) == 0f

    /**
     * How far outside the place is along the axis it is farther out on, zero inside.
     */
    fun distanceOutside(x: Float, y: Float) = max(abs(x - nearestX(x)), abs(y - nearestY(y)))

    /**
     * Whether the place is in the area, or no more than [tolerance] outside, as one is that was on the edge of an area that has hardly
     * changed.
     */
    fun isAboutInside(x: Float, y: Float, tolerance: Float) = distanceOutside(x, y) <= tolerance

    /**
     * Whether what is left of the [path] of an actor at ([x], [y]) that goes to its place [next] now leads out of the area from inside
     * it. Until one that is outside gets in, its way may lead anywhere.
     */
    fun isLeftBy(path: NavigationPath, next: Int, x: Float, y: Float, tolerance: Float): Boolean {
        var hasEntered = isAboutInside(x, y, tolerance)
        for (index in next until path.count) {
            val isInside = isAboutInside(path.xs[index], path.ys[index], tolerance)
            if (hasEntered && !isInside) return true
            hasEntered = isInside
        }
        return false
    }
}

/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.navigation

import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.navigation.implementation.distanceBetween
import com.pandulapeter.kubriko.types.SceneOffset

/**
 * A way from one place to another, as the corners of a line that can be walked straight from each to the next.
 *
 * Rewritten in place by every search it is given to, without allocating once it has grown to the longest path, so keep the
 * instance and read it again when [revision] changed.
 */
class NavigationPath {
    internal var xs = FloatArray(INITIAL_CAPACITY)
        private set
    internal var ys = FloatArray(INITIAL_CAPACITY)
        private set

    /**
     * The number of places on the path, the one it starts from included, which [pointAt] reads. Zero while there is no path.
     */
    var count = 0
        private set

    /**
     * Incremented whenever the path is rewritten.
     */
    var revision = 0
        private set

    /**
     * Whether the path ends at the very place that was asked for, rather than at the nearest place to it that can be reached.
     */
    var reachesDestination = false
        internal set

    /**
     * Whether the path ends as near to the destination as it is possible to get. False for one that ends where the search
     * stopped looking, from which another search carries on.
     *
     * One search sees 192 × 192 cells, each as wide as the walker's radius. If [reachesDestination] is false, there may still be a way on that
     * leads farther around than that, which another search from the end finds. A [Navigator] does that search by itself, and this is
     * false on its path until then.
     */
    var isComplete = false
        internal set

    /**
     * Whether there may be a way on from the end that the search couldn't see, since it leads outside of what one search looks at.
     */
    internal var mayLeadOn = false

    /**
     * Returns the place at [index] of the path, without allocating.
     *
     * @param index From 0, the place the path starts from, until [count].
     */
    fun pointAt(index: Int): SceneOffset {
        if (index !in 0 until count) throw IndexOutOfBoundsException("The path has $count places, none at $index.")
        return SceneOffset(xs[index].sceneUnit, ys[index].sceneUnit)
    }

    /**
     * Removes every place.
     */
    internal fun clear() {
        count = 0
        reachesDestination = false
        isComplete = false
        mayLeadOn = false
        revision++
    }

    internal fun add(x: Float, y: Float) {
        if (count == xs.size) {
            xs = xs.copyOf(count * 2)
            ys = ys.copyOf(count * 2)
        }
        xs[count] = x
        ys[count] = y
        count++
    }

    /**
     * Makes this the straight way between two places, or to stay where they are the same.
     */
    internal fun setLine(fromX: Float, fromY: Float, toX: Float, toY: Float) {
        clear()
        add(fromX, fromY)
        if (fromX != toX || fromY != toY) add(toX, toY)
        reachesDestination = true
        isComplete = true
    }

    internal fun set(index: Int, x: Float, y: Float) {
        xs[index] = x
        ys[index] = y
    }

    internal fun removeFirst(removedCount: Int) {
        xs.copyInto(xs, startIndex = removedCount, endIndex = count)
        ys.copyInto(ys, startIndex = removedCount, endIndex = count)
        count -= removedCount
    }

    /**
     * How far the path's last place is from ([x], [y]), infinitely if there is none.
     */
    internal fun distanceFromEnd(x: Float, y: Float) = if (count == 0) Float.POSITIVE_INFINITY else distanceBetween(xs[count - 1], ys[count - 1], x, y)

    /**
     * How much nearer to ([x], [y]) the path ends than it starts.
     */
    internal fun gainTowards(x: Float, y: Float) = if (count == 0) 0f else distanceBetween(xs[0], ys[0], x, y) - distanceFromEnd(x, y)

    /**
     * Keeps only the first [newCount] places.
     */
    internal fun shortenTo(newCount: Int) {
        count = newCount
    }

    internal fun reverse() {
        xs.reverse(0, count)
        ys.reverse(0, count)
    }

    internal fun copyFrom(other: NavigationPath) {
        clear()
        if (xs.size < other.count) {
            // The other's own capacity is that of the longest path of anyone, and this is one of many.
            var capacity = xs.size
            while (capacity < other.count) capacity *= 2
            xs = FloatArray(capacity)
            ys = FloatArray(capacity)
        }
        other.xs.copyInto(xs, endIndex = other.count)
        other.ys.copyInto(ys, endIndex = other.count)
        count = other.count
        reachesDestination = other.reachesDestination
        isComplete = other.isComplete
        mayLeadOn = other.mayLeadOn
    }

    private companion object {
        const val INITIAL_CAPACITY = 128
    }
}

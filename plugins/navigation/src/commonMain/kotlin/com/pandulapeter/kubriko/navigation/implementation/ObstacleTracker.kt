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

import com.pandulapeter.kubriko.collision.SpatialHashGrid
import com.pandulapeter.kubriko.collision.mask.CollisionMask
import com.pandulapeter.kubriko.collision.mask.ComplexCollisionMask
import com.pandulapeter.kubriko.collision.mask.PolygonCollisionMask
import com.pandulapeter.kubriko.navigation.NavigationObstacle

/**
 * Keeps [grid] filled with the masks of the obstacles that stand still, and tells [onChanged] what joins and leaves it.
 */
internal class ObstacleTracker(private val onChanged: Listener) {
    val grid = SpatialHashGrid()
    private var obstacles: List<NavigationObstacle> = emptyList()
    private val tracked = ArrayList<Tracked>()
    private val trackedByObstacle = HashMap<NavigationObstacle, Tracked>()
    private var isGridOutdated = false

    /**
     * Told what comes to be in the way, or stops being, after which the grid is filled again.
     */
    fun interface Listener {
        fun onChanged(minX: Float, minY: Float, maxX: Float, maxY: Float, mask: CollisionMask, isBlocked: Boolean)
    }

    fun update(current: List<NavigationObstacle>, deltaTimeInMilliseconds: Int) {
        if (current !== obstacles) {
            obstacles = current
            updateMembers(current)
        }
        for (index in tracked.indices) update(tracked[index], deltaTimeInMilliseconds)
        if (isGridOutdated) {
            isGridOutdated = false
            grid.clear()
            for (index in tracked.indices) {
                if (tracked[index].isInGrid) grid.add(tracked[index].mask)
            }
            grid.rebuild()
        }
    }

    private fun updateMembers(current: List<NavigationObstacle>) {
        for (index in tracked.indices) tracked[index].isPresent = false
        for (obstacle in current) {
            val known = trackedByObstacle[obstacle]
            if (known == null) {
                trackedByObstacle[obstacle] = Tracked(obstacle).also(tracked::add)
            } else {
                known.isPresent = true
            }
        }
        for (index in tracked.indices.reversed()) {
            val gone = tracked[index]
            if (gone.isPresent) continue
            leaveGrid(gone)
            tracked.removeAt(index)
            trackedByObstacle.remove(gone.obstacle)
        }
    }

    private fun update(tracked: Tracked, deltaTimeInMilliseconds: Int) {
        val hasMoved = tracked.noteMovement()
        when {
            !tracked.obstacle.isNavigationObstacle -> {
                leaveGrid(tracked)
                // One that didn't move meanwhile, a door that closes, is in the way at once.
                tracked.stillFor = if (hasMoved) 0 else tracked.stillFor + deltaTimeInMilliseconds
            }
            hasMoved -> {
                leaveGrid(tracked)
                tracked.stillFor = 0
            }
            !tracked.isInGrid -> {
                tracked.stillFor += deltaTimeInMilliseconds
                if (tracked.stillFor >= SETTLING_TIME_IN_MILLISECONDS) enterGrid(tracked)
            }
        }
    }

    private fun enterGrid(tracked: Tracked) {
        val bounds = tracked.mask.axisAlignedBoundingBox
        tracked.isInGrid = true
        tracked.minX = bounds.minXRaw
        tracked.minY = bounds.minYRaw
        tracked.maxX = bounds.maxXRaw
        tracked.maxY = bounds.maxYRaw
        onGridChanged(tracked)
    }

    private fun leaveGrid(tracked: Tracked) {
        if (!tracked.isInGrid) return
        tracked.isInGrid = false
        onGridChanged(tracked)
    }

    private fun onGridChanged(tracked: Tracked) {
        isGridOutdated = true
        onChanged.onChanged(tracked.minX, tracked.minY, tracked.maxX, tracked.maxY, tracked.mask, isBlocked = tracked.isInGrid)
    }

    fun clear() {
        obstacles = emptyList()
        tracked.clear()
        trackedByObstacle.clear()
        grid.clear()
        grid.rebuild()
    }

    private class Tracked(val obstacle: NavigationObstacle) {
        var isPresent = true
        var mask = obstacle.collisionMask
        var isInGrid = false
        var stillFor = SETTLING_TIME_IN_MILLISECONDS
            set(value) {
                field = value.coerceAtMost(SETTLING_TIME_IN_MILLISECONDS)
            }

        /**
         * The bounds of the mask as it was put into the grid.
         */
        var minX = 0f
        var minY = 0f
        var maxX = 0f
        var maxY = 0f

        private var x = mask.position.x.raw
        private var y = mask.position.y.raw
        private var rotation = rotationOf(mask)
        private var shapeRevision = shapeRevisionOf(mask)

        /**
         * Whether the mask was moved, turned, reshaped, or replaced since the last call.
         */
        fun noteMovement(): Boolean {
            val current = obstacle.collisionMask
            val newX = current.position.x.raw
            val newY = current.position.y.raw
            val newRotation = rotationOf(current)
            val newShapeRevision = shapeRevisionOf(current)
            if (current === mask && newX == x && newY == y && newRotation == rotation && newShapeRevision == shapeRevision) return false
            mask = current
            x = newX
            y = newY
            rotation = newRotation
            shapeRevision = newShapeRevision
            return true
        }
    }

    private companion object {
        const val SETTLING_TIME_IN_MILLISECONDS = 500

        fun rotationOf(mask: CollisionMask) = if (mask is PolygonCollisionMask) mask.rotation.raw else 0f

        fun shapeRevisionOf(mask: CollisionMask) = if (mask is ComplexCollisionMask) mask.shapeRevision else 0
    }
}

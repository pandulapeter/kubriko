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

import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.collision.mask.CollisionMask
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.actorsOfType
import com.pandulapeter.kubriko.navigation.implementation.ObstacleChanges
import com.pandulapeter.kubriko.navigation.implementation.ObstacleTracker
import com.pandulapeter.kubriko.navigation.implementation.RouteSearch
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneUnit
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.StateFlow

internal class NavigationManagerImpl(
    ground: NavigationGround?,
    private val maximumCellsPerTick: Int,
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
) : NavigationManager(isLoggingEnabled, instanceNameForLogging) {
    private lateinit var obstacles: StateFlow<ImmutableList<NavigationObstacle>>
    private val tracker = ObstacleTracker(::onObstacleChanged)
    private val pathFinder = PathFinder(tracker.grid, ground)
    private val foundPath = NavigationPath()
    val changes = ObstacleChanges()

    var tick = 0
        private set

    private val waiting = ArrayDeque<Navigator>()

    /**
     * Whose way is being looked for, if that didn't fit into a tick.
     */
    private var searching: Navigator? = null

    init {
        require(maximumCellsPerTick > 0) { "The number of cells per tick has to be more than zero, not $maximumCellsPerTick." }
    }

    override fun onInitialize(kubriko: Kubriko) {
        obstacles = kubriko.get<ActorManager>().actorsOfType<NavigationObstacle>()
    }

    override fun newNavigator(radius: SceneUnit, walker: NavigationObstacle?): Navigator {
        require(radius.raw > 0f && radius.raw.isFinite()) { "A walker's radius has to be more than zero, not ${radius.raw}." }
        return Navigator(this, radius, walker)
    }

    override fun isFree(position: SceneOffset, radius: SceneUnit, walker: NavigationObstacle?) = pathFinder.isFree(position, radius, walker?.collisionMask)

    fun isLineFree(navigator: Navigator, toX: Float, toY: Float) =
        pathFinder.isLineFree(navigator.x, navigator.y, toX, toY, navigator.radius.raw, navigator.walker?.collisionMask)

    override fun onGroundChanged(topLeft: SceneOffset, bottomRight: SceneOffset) {
        pathFinder.onChanged(topLeft, bottomRight)
        // Which of the two it was isn't known, so it is both.
        changes.add(topLeft.x.raw, topLeft.y.raw, bottomRight.x.raw, bottomRight.y.raw, mask = null, isBlocked = true)
        changes.add(topLeft.x.raw, topLeft.y.raw, bottomRight.x.raw, bottomRight.y.raw, mask = null, isBlocked = false)
    }

    private fun onObstacleChanged(minX: Float, minY: Float, maxX: Float, maxY: Float, mask: CollisionMask, isBlocked: Boolean) {
        pathFinder.onChanged(minX, minY, maxX, maxY)
        changes.add(minX, minY, maxX, maxY, mask, isBlocked)
    }

    fun enqueue(navigator: Navigator) = waiting.addLast(navigator)

    override fun onUpdate(deltaTimeInMilliseconds: Int) {
        tick++
        tracker.update(obstacles.value, deltaTimeInMilliseconds)
        var cellsLeft = maximumCellsPerTick
        while (cellsLeft > 0) {
            val navigator = searching ?: begin() ?: return
            cellsLeft -= CELLS_WORTH_OF_A_LINE
            if (searching == null) continue
            if (hasLeft(navigator)) {
                pathFinder.endSearch()
                searching = null
                navigator.onLeft()
                continue
            }
            val unused = pathFinder.advance(maxOf(cellsLeft, 1))
            if (unused == RouteSearch.NOT_OVER) return
            cellsLeft = unused
            pathFinder.finish(foundPath)
            searching = null
            navigator.onPlanned(foundPath)
        }
    }

    /**
     * Starts looking for the way of the next one waiting, which is over at once if it is straight, and returns whose it is.
     */
    private fun begin(): Navigator? {
        while (true) {
            val navigator = waiting.removeFirstOrNull() ?: return null
            if (hasLeft(navigator)) {
                navigator.onLeft()
                continue
            }
            navigator.onPlanning()
            val isOver = pathFinder.begin(
                fromX = navigator.x,
                fromY = navigator.y,
                toX = navigator.destinationX,
                toY = navigator.destinationY,
                radius = navigator.radius.raw,
                walker = navigator.walker?.collisionMask,
                path = foundPath,
            )
            if (isOver) {
                navigator.onPlanned(foundPath)
            } else {
                searching = navigator
            }
            return navigator
        }
    }

    /**
     * Whether [navigator] wasn't asked where to go since the last tick, as its actor was removed or stopped walking. It asks again
     * once it goes on.
     */
    private fun hasLeft(navigator: Navigator) = tick - navigator.lastTick > 1

    override fun onDispose() {
        waiting.clear()
        searching = null
        tracker.clear()
        changes.clear()
        pathFinder.onEverythingChanged()
    }

    private companion object {
        /**
         * What looking along a line costs, in cells.
         */
        const val CELLS_WORTH_OF_A_LINE = 16
    }
}

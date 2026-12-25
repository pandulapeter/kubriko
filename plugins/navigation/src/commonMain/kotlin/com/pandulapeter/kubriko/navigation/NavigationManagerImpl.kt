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
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.actorsOfType
import com.pandulapeter.kubriko.navigation.implementation.ObstacleChanges
import com.pandulapeter.kubriko.navigation.implementation.ObstacleTracker
import com.pandulapeter.kubriko.navigation.implementation.RouteSearch
import com.pandulapeter.kubriko.navigation.implementation.distanceBetween
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneUnit
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.min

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

    /**
     * The milliseconds of all ticks so far, which may overflow.
     */
    var time = 0
        private set

    /**
     * What looking along lines outside a tick cost since the last one, which that has less left for its searches by.
     */
    private var costOfLines = 0

    /**
     * Whether an actor may still look along a line itself before the next tick, rather than leaving it to its turn in the queue. Not
     * while something was added that isn't in the grid yet.
     */
    val canLookAlongLines get() = costOfLines <= maximumCellsPerTick / 2 && tracker.knows(obstacles.value)

    /**
     * Those that can't go on without a way, whose turn it is first, and those that have one but may get a better one, who get a turn
     * now and then even while there are always some waiting.
     */
    private val waiting = ArrayDeque<Navigator>()
    private val improving = ArrayDeque<Navigator>()
    private var turnsUntilImproving = WAITING_TURNS_PER_IMPROVING_ONE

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

    override fun newNavigator(radius: SceneUnit, walker: NavigationObstacle?, reach: SceneUnit, arrivalDistance: SceneUnit?) =
        Navigator(this, radius, reach, arrivalDistance, walker)

    override fun isFree(position: SceneOffset, radius: SceneUnit, walker: NavigationObstacle?) = pathFinder.isFree(position, radius, walker?.collisionMask)

    /**
     * Whether [navigator]'s actor is where it all but fits, as one that walks along something may be a little too near to it, above all
     * to the ground, which a line is only asked about in places.
     */
    fun isAboutWhereItFits(navigator: Navigator) =
        pathFinder.isFree(SceneOffset(navigator.x.sceneUnit, navigator.y.sceneUnit), navigator.radius * FITTING_SHARE, navigator.walker?.collisionMask)

    fun isLineFree(navigator: Navigator, toX: Float, toY: Float): Boolean {
        costOfLines += costOfLine(navigator, toX, toY)
        return pathFinder.isLineFree(navigator.x, navigator.y, toX, toY, navigator.radius.raw, navigator.walker?.collisionMask)
    }

    private fun costOfLine(navigator: Navigator, toX: Float, toY: Float) =
        pathFinder.costOfLine(distanceBetween(navigator.x, navigator.y, toX, toY), navigator.radius.raw)

    override fun invalidateGround(topLeft: SceneOffset, bottomRight: SceneOffset) {
        pathFinder.invalidate(topLeft, bottomRight)
        // Which of the two it was isn't known, so it is both.
        changes.add(topLeft.x.raw, topLeft.y.raw, bottomRight.x.raw, bottomRight.y.raw, mask = null, isBlocked = true)
        changes.add(topLeft.x.raw, topLeft.y.raw, bottomRight.x.raw, bottomRight.y.raw, mask = null, isBlocked = false)
    }

    private fun onObstacleChanged(minX: Float, minY: Float, maxX: Float, maxY: Float, mask: CollisionMask, isBlocked: Boolean) {
        pathFinder.invalidate(minX, minY, maxX, maxY)
        changes.add(minX, minY, maxX, maxY, mask, isBlocked)
    }

    /**
     * Has the way of [navigator] looked for in its turn, which comes sooner if it [isWaiting]. That may be asked for of one that is
     * improving its way already, too, or whose way is being looked for right now, which nothing is sooner than.
     */
    fun enqueue(navigator: Navigator, isWaiting: Boolean) {
        if (navigator === searching) return
        if (isWaiting) {
            improving.remove(navigator)
            waiting.addLast(navigator)
        } else {
            improving.addLast(navigator)
        }
    }

    override fun onUpdate(deltaTimeInMilliseconds: Int) {
        tick++
        time += deltaTimeInMilliseconds
        tracker.update(obstacles.value, deltaTimeInMilliseconds)
        var cellsLeft = maximumCellsPerTick - min(costOfLines, maximumCellsPerTick / 2)
        costOfLines = 0
        while (cellsLeft > 0) {
            val navigator = searching ?: begin() ?: return
            if (searching == null) {
                cellsLeft -= costOfLine(navigator, navigator.destinationX, navigator.destinationY)
                continue
            }
            if (hasLeft(navigator)) {
                pathFinder.endSearch()
                searching = null
                navigator.onLeft()
                continue
            }
            val unused = pathFinder.advance(maxOf(cellsLeft, 1))
            if (unused == RouteSearch.NOT_OVER) return
            cellsLeft = unused - pathFinder.finish(foundPath)
            searching = null
            navigator.onPlanned(foundPath)
        }
    }

    /**
     * Starts looking for the way of the next one waiting, which is over at once if it is straight, and returns whose it is.
     */
    private fun begin(): Navigator? {
        while (true) {
            val navigator = nextInQueue() ?: return null
            if (hasLeft(navigator)) {
                navigator.onLeft()
                continue
            }
            navigator.onPlanning(pathFinder.area)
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

    private fun nextInQueue(): Navigator? {
        if (improving.isEmpty() || (waiting.isNotEmpty() && turnsUntilImproving > 0)) {
            if (turnsUntilImproving > 0) turnsUntilImproving--
            return waiting.removeFirstOrNull()
        }
        turnsUntilImproving = WAITING_TURNS_PER_IMPROVING_ONE
        return improving.removeFirst()
    }

    /**
     * Whether [navigator] wasn't asked where to go for a while, as its actor was removed or stopped walking. It asks again once it
     * goes on. One long tick isn't a while, nor are several short ones, as an actor may not ask on each.
     */
    fun hasLeft(navigator: Navigator) = tick - navigator.lastTick > 1 && time - navigator.lastTime > LEFT_AFTER_IN_MILLISECONDS

    fun onLongWait(navigator: Navigator) {
        // A crowd waits long again and again, and putting the text together allocates.
        if (!isLoggingEnabled) return
        log(
            message = "An actor has been waiting for its way for a second.",
            details = "It is at ${navigator.x}, ${navigator.y}, " +
                if (pathFinder.isWithinReach(navigator.x, navigator.y, navigator.radius.raw)) {
                    "and ${waiting.size} others wait. Raise maximumCellsPerTick if that is too long."
                } else {
                    "which is too many times its radius from the scene's origin for a way to be found."
                },
        )
    }

    override fun onDispose() {
        waiting.clear()
        improving.clear()
        searching = null
        tracker.clear()
        changes.clear()
        pathFinder.invalidateAll()
    }

    private companion object {
        const val LEFT_AFTER_IN_MILLISECONDS = 250
        const val FITTING_SHARE = 0.9f
        const val WAITING_TURNS_PER_IMPROVING_ONE = 8
    }
}

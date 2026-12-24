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
import com.pandulapeter.kubriko.navigation.implementation.Blockade
import com.pandulapeter.kubriko.navigation.implementation.CellLayer
import com.pandulapeter.kubriko.navigation.implementation.Progress
import com.pandulapeter.kubriko.navigation.implementation.Retry
import com.pandulapeter.kubriko.navigation.implementation.WalkingArea
import com.pandulapeter.kubriko.navigation.implementation.distanceBetween
import com.pandulapeter.kubriko.navigation.implementation.distanceToSegment
import com.pandulapeter.kubriko.navigation.implementation.requireWalkerSize
import com.pandulapeter.kubriko.navigation.implementation.slackOf
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneUnit

/**
 * Finds the way for one actor, which keeps it and asks it on every frame where to go next. Made by
 * [NavigationManager.newNavigator].
 *
 * ```kotlin
 * override fun update(deltaTimeInMilliseconds: Int) {
 *     val step = speed * deltaTimeInMilliseconds
 *     body.position = navigator.update(body.position, destination, step, deltaTimeInMilliseconds)
 * }
 * ```
 *
 * It goes straight wherever nothing is in between, and otherwise along a way that is looked for, which takes a few frames in a crowded
 * scene. Until that is found the actor waits where it is, or goes on along the way it has as long as that leads nearer.
 *
 * A way is looked for again once the destination moved by more than the radius (or at all, if the way doesn't lead all the way to
 * it), something came to stand on the way, something that was in the way of a shorter one, or of any, is gone, or the actor doesn't
 * get ahead on it. Nothing here allocates once the path's buffers have grown.
 *
 * Only to be used on the thread the game ticks on, except for being made and confined, which `Actor.onAdded` is the place for.
 */
class Navigator internal constructor(
    private val manager: NavigationManagerImpl,
    radius: SceneUnit,
    reach: SceneUnit,
    arrivalDistance: SceneUnit?,
    internal val walker: NavigationObstacle?,
) {
    /**
     * How much room the actor needs around its center.
     */
    var radius = radius
        private set

    /**
     * How far the actor reaches from its center at most, which is farther than [radius] for one that isn't round.
     */
    var reach = reach
        private set
    private val range get() = radius.raw
    private var tolerance = CellLayer.toleranceOf(radius.raw)

    /**
     * How near a corner of the way one that isn't round may be stopped by its own corners: a box's shorter half side.
     */
    private var slack = slackOf(radius.raw, reach.raw)

    /**
     * How near the destination counts as being there, or zero for as near as an actor that goes exactly where it is told gets.
     */
    private val arrivalDistance = arrivalDistance?.raw ?: 0f

    init {
        requireWalkerSize(radius, reach)
        require(this.arrivalDistance >= 0f && this.arrivalDistance.isFinite()) { "The distance to arrive within can't be ${this.arrivalDistance}." }
    }

    /**
     * The way the actor goes, empty until one was looked for. Rewritten in place whenever there is a new one.
     */
    val path = NavigationPath()

    /**
     * The place on the path the actor goes to now, by its index.
     */
    private var next = 0

    internal var x = 0f
        private set
    internal var y = 0f
        private set
    internal var destinationX = 0f
        private set
    internal var destinationY = 0f
        private set

    /**
     * The destination the path leads to, or as near to as it gets.
     */
    private var pathDestinationX = 0f
    private var pathDestinationY = 0f
    private val destinationMovedBy get() = distanceBetween(destinationX, destinationY, pathDestinationX, pathDestinationY)

    /**
     * The destination of the search the manager does now.
     */
    private var plannedX = 0f
    private var plannedY = 0f

    /**
     * Where the destination was when the actor last set off for it anew, rather than only following it.
     */
    private var setOffForX = Float.POSITIVE_INFINITY
    private var setOffForY = Float.POSITIVE_INFINITY

    /**
     * The destination that something was in between last. Once that is gone, looking for a shorter way finds the straight one.
     */
    private var blockedX = Float.NaN
    private var blockedY = Float.NaN

    /**
     * What the actor keeps within, and whether that changed since the manager last started looking for the way.
     */
    private var hasAreaChanged = false
    private val area = WalkingArea()

    /**
     * Whether a path is still needed that the manager stopped looking for or looks for in vain, whether it has this in its queue or
     * looks for its way now, and whether what it finds is no longer of any use.
     */
    private var isPlanNeeded = false
    private var isQueued = false

    /**
     * Whether the actor can't go on without the way it is in the queue for, so that others who can let it go first.
     */
    internal var isWaiting = false
        private set
    private var isSearchOutdated = false

    /**
     * Whether the path was found since the last [update], which is the first to know where the actor went meanwhile.
     */
    private var isPathToJoin = false

    /**
     * The manager's tick and time at the last [update].
     */
    internal var lastTick = NEVER
        private set
    internal var lastTime = 0
        private set
    private var seenChangeCount = 0

    /**
     * How many changes there were as the manager started looking for the way.
     */
    private var plannedChangeCount = 0

    private val progress = Progress()
    private val blockade = Blockade()
    private val retry = Retry()

    /**
     * Whether the actor is where its way ends: at the destination, or as near to it as it gets, since nobody fits there, no way leads
     * there, or something it can't get around keeps holding it up. It stops being so when a way that leads nearer is found.
     */
    var hasArrived = false
        private set

    /**
     * Where the way ends: the destination itself, or the nearest place to it that can be reached, once that is known, which is where
     * the actor is if something it can't get around keeps holding it up.
     */
    val end: SceneOffset
        get() = when {
            progress.hasGivenUp -> SceneOffset(x.sceneUnit, y.sceneUnit)
            path.count == 0 || path.reachesDestination || !path.isComplete || destinationMovedBy > range -> SceneOffset(destinationX.sceneUnit, destinationY.sceneUnit)
            else -> path.pointAt(path.count - 1)
        }

    /**
     * Returns the place to go to on this frame on the way from [position] to [destination], which is never farther than
     * [maximumStep]. To be called on every frame the actor is to move on, before it moves.
     *
     * That is [position] itself while the actor has to wait for its way to be found, once it is at the destination, and if either place
     * isn't finite.
     *
     * @param position Where the actor is, in scene units.
     * @param destination Where it is to get to, which may change at any time.
     * @param maximumStep How far the actor moves on this frame at most, less than nothing being nothing. The place returned is that far ahead on the way, around a
     * corner if there is one within the step, which an actor that goes there in several smaller moves cuts.
     * @param deltaTimeInMilliseconds The time since the last frame.
     */
    fun update(position: SceneOffset, destination: SceneOffset, maximumStep: SceneUnit, deltaTimeInMilliseconds: Int): SceneOffset {
        val step = if (maximumStep.raw > 0f) maximumStep.raw else 0f
        // Whoever wasn't asked to move meanwhile wasn't held up either.
        if (manager.hasLeft(this)) progress.reset()
        lastTick = manager.tick
        lastTime = manager.time
        x = position.x.raw
        y = position.y.raw
        destinationX = destination.x.raw
        destinationY = destination.y.raw
        if (!x.isFinite() || !y.isFinite() || !destinationX.isFinite() || !destinationY.isFinite()) {
            reset()
            return position
        }
        if (distanceBetween(destinationX, destinationY, setOffForX, setOffForY) > range) {
            setOffForX = destinationX
            setOffForY = destinationY
            progress.tryAgain()
        }
        if (isPathToJoin) joinPath()
        if ((path.count == 0 || destinationMovedBy > range * FORGOTTEN_AFTER_RADII) && !goStraight()) {
            requestPlan(isWaiting = true)
            if (path.count > 0) goOn()
            if (path.count == 0 || !leadsNearer()) return waitHere(deltaTimeInMilliseconds)
        }
        followDestination()
        lookAtChanges(deltaTimeInMilliseconds)
        goOn()
        val last = path.count - 1
        val isForDestination = destinationMovedBy <= tolerance
        // It may have moved out of the area by too little to be looked for again otherwise.
        val hasDestinationLeft = path.reachesDestination && !area.isInside(destinationX, destinationY)
        if (hasDestinationLeft) requestPlan()
        val isGoingToDestination = next == last && path.reachesDestination && isForDestination
        val nextX = if (isGoingToDestination) area.nearestX(destinationX) else path.xs[next]
        val nextY = if (isGoingToDestination) area.nearestY(destinationY) else path.ys[next]
        val distance = distanceBetween(x, y, nextX, nextY)
        val isAtEnd = next == last && distance <= maxOf(tolerance, arrivalDistance)
        if (blockade.isAhead(x, y, path, next, step, range - tolerance)) return waitHere(deltaTimeInMilliseconds)
        if (next == last && (if (path.isComplete) isAtEnd && !isForDestination else distance < 2 * range)) requestPlan(isWaiting = isAtEnd || !path.isComplete)
        if (!isAtEnd && step > 0f && progress.note(x, y, distance, step, range, deltaTimeInMilliseconds)) requestPlan(isWaiting = true)
        hasArrived = !hasDestinationLeft && (progress.hasGivenUp || (isAtEnd && isForDestination && path.isComplete))
        if (isPlanNeeded) requestPlan()
        if (next < last && distance < step) return goAround(step)
        val share = if (distance > step) step / distance else return SceneOffset(nextX.sceneUnit, nextY.sceneUnit)
        return SceneOffset((x + (nextX - x) * share).sceneUnit, (y + (nextY - y) * share).sceneUnit)
    }

    /**
     * Makes the path lead to where the destination is now if nothing is in between, or has it looked for again once that is worth it.
     */
    private fun followDestination() {
        val movedBy = destinationMovedBy
        if (movedBy <= tolerance) return
        if (path.reachesDestination && next == path.count - 1) {
            if (isDestinationInSight()) {
                path.set(next, destinationX, destinationY)
                pathDestinationX = destinationX
                pathDestinationY = destinationY
                progress.onNextMoved(movedBy)
                return
            }
        } else if ((movedBy > range || !path.reachesDestination) && goStraight()) {
            return
        }
        if (movedBy > range) requestPlan() else if (path.isComplete && !path.reachesDestination) retry.onChanged()
    }

    /**
     * Makes the way the straight one if nothing is in between, and returns whether it did.
     */
    private fun goStraight(): Boolean {
        if (!isDestinationInSight()) return false
        path.setLine(x, y, destinationX, destinationY)
        onPathReplaced(destinationX, destinationY, manager.changes.count)
        if (isQueued) isSearchOutdated = true
        isPlanNeeded = false
        return true
    }

    private fun isDestinationInSight(): Boolean {
        // The search it waits for starts with looking along the line, so a crowd that waits doesn't have to on every frame.
        if (distanceBetween(destinationX, destinationY, blockedX, blockedY) <= if (isQueued) range else 0f) return false
        if (!area.isInside(destinationX, destinationY) || !manager.canLookAlongLines) return false
        if (manager.isLineFree(this, destinationX, destinationY)) return true
        blockedX = destinationX
        blockedY = destinationY
        return false
    }

    /**
     * Whether going on to the next place gets the actor nearer to the destination, though the path was looked for with another.
     */
    private fun leadsNearer() = (path.xs[next] - x) * (destinationX - x) + (path.ys[next] - y) * (destinationY - y) > 0f

    private fun waitHere(deltaTimeInMilliseconds: Int): SceneOffset {
        requestPlan(isWaiting = true)
        if (progress.noteWaiting(deltaTimeInMilliseconds)) manager.onLongWait(this)
        hasArrived = false
        return SceneOffset(x.sceneUnit, y.sceneUnit)
    }

    /**
     * Returns the place on the path that is [step] ahead, past the next place on it.
     */
    private fun goAround(step: Float): SceneOffset {
        var fromX = x
        var fromY = y
        var left = step
        var distance = distanceBetween(fromX, fromY, path.xs[next], path.ys[next])
        while (next < path.count - 1 && distance < left) {
            left -= distance
            fromX = path.xs[next]
            fromY = path.ys[next]
            next++
            distance = distanceBetween(fromX, fromY, path.xs[next], path.ys[next])
        }
        progress.onNextChanged()
        val share = if (distance > left) left / distance else 1f
        return SceneOffset((fromX + (path.xs[next] - fromX) * share).sceneUnit, (fromY + (path.ys[next] - fromY) * share).sceneUnit)
    }

    /**
     * Changes how much room the actor needs, as `NavigationManager.newNavigator` takes it, and has its way looked for again if it does.
     */
    fun resize(radius: SceneUnit, reach: SceneUnit = radius) {
        requireWalkerSize(radius, reach)
        if (radius == this.radius && reach == this.reach) return
        this.radius = radius
        this.reach = reach
        tolerance = CellLayer.toleranceOf(radius.raw)
        slack = slackOf(radius.raw, reach.raw)
        area.resize(range)
        reset()
    }

    /**
     * Keeps the actor's ways within an area, such as the scene's bounds, with all of its [radius]. A destination outside it is
     * one that can't be reached, and an actor that is outside goes in. Nothing limits them until this is called.
     *
     * It may be called right after the navigator is made, in `Actor.onAdded` as well, and on every frame, with an area that keeps
     * changing: the way is looked for again at once if it leads out of it, and otherwise after a while, in case there is a better one.
     *
     * @param topLeft The corner of the area with the lowest coordinates, in scene units.
     * @param bottomRight The corner of the area with the highest coordinates.
     */
    fun confineTo(topLeft: SceneOffset, bottomRight: SceneOffset) {
        if (area.isWithin(topLeft.x.raw, topLeft.y.raw, bottomRight.x.raw, bottomRight.y.raw)) return
        require(topLeft.x.raw <= bottomRight.x.raw && topLeft.y.raw <= bottomRight.y.raw) { "The area from $topLeft to $bottomRight has its corners the wrong way around." }
        val wasInArea = area.isAboutInside(x, y, tolerance)
        area.set(topLeft.x.raw, topLeft.y.raw, bottomRight.x.raw, bottomRight.y.raw, range)
        hasAreaChanged = true
        blockedX = Float.NaN
        if (path.count == 0) return
        val isLeftOutside = wasInArea && !area.isAboutInside(x, y, tolerance)
        if (isLeftOutside || area.isLeftBy(path, next, x, y, tolerance)) tryAgain() else retry.onChanged(isLater = true)
    }

    /**
     * Forgets the way, so that the next [update] looks for one anew.
     */
    fun reset() {
        path.clear()
        hasArrived = false
        isPlanNeeded = false
        isSearchOutdated = isQueued
        blockedX = Float.NaN
        retry.reset()
        progress.reset()
    }

    private fun requestPlan(isWaiting: Boolean = false) {
        isPlanNeeded = isQueued && isSearchOutdated
        if (isQueued && (this.isWaiting || !isWaiting)) return
        manager.enqueue(this, isWaiting)
        isQueued = true
        this.isWaiting = isWaiting
    }

    /**
     * Goes on to the next place of the path at each it gets to, and asks for a new one if it is no longer on it.
     */
    private fun goOn() {
        val last = path.count - 1
        while (next < last && distanceBetween(x, y, path.xs[next], path.ys[next]) <= maxOf(tolerance, slack, minOf(arrivalDistance, range))) {
            next++
            progress.onNextReached()
        }
        if (next > 0 && distanceToSegment(x, y, path.xs[next - 1], path.ys[next - 1], path.xs[next], path.ys[next]) > range * OFF_THE_PATH_IN_RADII + slack) requestPlan()
    }

    private fun lookAtChanges(deltaTimeInMilliseconds: Int) {
        val changes = manager.changes
        if (!changes.isKnown(seenChangeCount)) {
            requestPlan()
        } else {
            for (number in seenChangeCount until changes.count) {
                if (walker != null && changes.maskOf(number) === walker.collisionMask) continue
                if (changes.isBlocked(number)) {
                    if (changes.isInTheWay(number, path, next, x, y, range)) {
                        blockade.add(changes.minX(number), changes.minY(number), changes.maxX(number), changes.maxY(number))
                        tryAgain()
                    }
                } else if (!path.reachesDestination) {
                    retry.onChanged()
                } else if (changes.isShortcut(number, path, next, x, y, range)) {
                    tryAgain()
                }
            }
        }
        seenChangeCount = changes.count
        if (retry.isDue(deltaTimeInMilliseconds)) requestPlan()
    }

    /**
     * Looks for another way since the one there is isn't the best any more, which one that gave up on it may get ahead on.
     */
    private fun tryAgain() {
        progress.tryAgain()
        requestPlan()
    }

    /**
     * Called as the manager starts looking for the way.
     */
    internal fun onPlanning(area: WalkingArea) {
        area.copyFrom(this.area, range)
        hasAreaChanged = false
        isSearchOutdated = false
        plannedX = destinationX
        plannedY = destinationY
        plannedChangeCount = manager.changes.count
    }

    /**
     * Called when the manager gives up looking since the actor doesn't ask where to go any more.
     */
    internal fun onLeft() {
        isQueued = false
        isPlanNeeded = true
    }

    /**
     * Called with the way the manager found from where the actor was as it started to look.
     */
    internal fun onPlanned(found: NavigationPath) {
        isQueued = false
        if (isSearchOutdated) return
        val previousDistance = path.distanceFromEnd(destinationX, destinationY)
        path.copyFrom(found)
        // It looks again from there before it counts as arrived, unless it looked from about there already.
        if (path.mayLeadOn && path.gainTowards(plannedX, plannedY) > 2 * range + arrivalDistance) path.isComplete = false
        // What changed meanwhile was only looked at for the way before, and the search may have been past it already.
        onPathReplaced(plannedX, plannedY, plannedChangeCount)
        val isNearer = previousDistance - path.distanceFromEnd(destinationX, destinationY) > range
        if (isNearer) progress.tryAgain()
        retry.onPlanned(path.reachesDestination, isNearer)
        if (hasAreaChanged) retry.onChanged(isLater = true)
        isPathToJoin = true
    }

    private fun onPathReplaced(leadsToX: Float, leadsToY: Float, changeCount: Int) {
        pathDestinationX = leadsToX
        pathDestinationY = leadsToY
        seenChangeCount = changeCount
        retry.onPathReplaced()
        blockade.clear()
        next = if (path.count > 1) 1 else 0
        progress.onWayFound()
    }

    /**
     * Makes the path start from where the actor is, if it can walk straight onto it, since it went on while the search did and may be
     * past its first places already. If it can't, it goes back to where the path starts, or has the way looked for from here.
     */
    private fun joinPath() {
        isPathToJoin = false
        if (path.count == 0 || (path.xs[0] == x && path.ys[0] == y)) return
        if (path.count == 1 || !manager.isLineFree(this, path.xs[1], path.ys[1])) {
            when {
                manager.isLineFree(this, path.xs[0], path.ys[0]) -> next = 0
                manager.isAboutWhereItFits(this) -> path.clear()
            }
            return
        }
        var joinedAt = 1
        while (joinedAt < path.count - 1 && joinedAt <= MAXIMUM_SKIP_COUNT && manager.isLineFree(this, path.xs[joinedAt + 1], path.ys[joinedAt + 1])) joinedAt++
        path.removeFirst(joinedAt - 1)
        path.set(0, x, y)
    }

    private companion object {
        const val NEVER = -2

        /**
         * How far the destination has to move, in radii, for the way to where it was not to be worth following any more.
         */
        const val FORGOTTEN_AFTER_RADII = 8f
        const val OFF_THE_PATH_IN_RADII = 1.5f
        const val MAXIMUM_SKIP_COUNT = 4
    }
}

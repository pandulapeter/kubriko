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
import com.pandulapeter.kubriko.navigation.implementation.CellLayer
import com.pandulapeter.kubriko.navigation.implementation.WalkingArea
import com.pandulapeter.kubriko.navigation.implementation.distanceBetween
import com.pandulapeter.kubriko.navigation.implementation.distanceToBounds
import com.pandulapeter.kubriko.navigation.implementation.distanceToSegment
import com.pandulapeter.kubriko.navigation.implementation.isSegmentNearBounds
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneUnit
import kotlin.math.sqrt

/**
 * Finds the way for one actor, which keeps it and asks it on every frame where to go next. Made by
 * [NavigationManager.newNavigator].
 *
 * ```kotlin
 * override fun update(deltaTimeInMilliseconds: Int) {
 *     val step = speed * deltaTimeInMilliseconds
 *     val next = navigator.update(body.position, destination, step, deltaTimeInMilliseconds)
 *     // Move straight towards next by step, but no farther than it.
 * }
 * ```
 *
 * A way is looked for again once the destination moved by more than the radius (or at all, if the way doesn't lead all the way to
 * it), something came to stand on the way, something that was in the way of a shorter one, or of any, is gone, or the actor doesn't
 * get ahead on it. Until it is found, the actor goes on
 * along the one it has, or straight if it has none. Nothing here allocates once the path's buffers have grown.
 *
 * Only to be used on the thread the game ticks on, except for being made, which `Actor.onAdded` is the place for.
 */
class Navigator internal constructor(
    private val manager: NavigationManagerImpl,
    radius: SceneUnit,
    reach: SceneUnit,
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

    init {
        requireSize(radius, reach)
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
     * The destination the path was looked for with.
     */
    private var plannedX = 0f
    private var plannedY = 0f
    private var plannedRadius = radius.raw

    /**
     * What the actor keeps within, and whether that changed since the manager last started looking for the way.
     */
    private var minX = Float.NEGATIVE_INFINITY
    private var minY = Float.NEGATIVE_INFINITY
    private var maxX = Float.POSITIVE_INFINITY
    private var maxY = Float.POSITIVE_INFINITY
    private var hasAreaChanged = false
    private val area = WalkingArea()

    /**
     * Whether the manager stopped looking for a path that is still needed, and whether it has this in its queue.
     */
    private var isPlanNeeded = false
    private var isQueued = false

    /**
     * The manager's tick of the last [update].
     */
    internal var lastTick = NEVER
        private set
    private var seenChangeCount = 0

    /**
     * How many changes there were as the manager started looking for the way.
     */
    private var plannedChangeCount = 0

    private var nearestToNext = Float.POSITIVE_INFINITY
    private var heldUpFor = 0

    /**
     * How far the actor could have moved since it last got nearer to the next place.
     */
    private var couldMoveBy = 0f

    /**
     * How many times in a row it was held up around the same place, which is (heldUpX, heldUpY).
     */
    private var heldUpCount = 0
    private var heldUpX = 0f
    private var heldUpY = 0f
    private val hasGivenUp get() = heldUpCount >= HELD_UP_COUNT_TO_GIVE_UP
    private var retryIn = 0
    private var shouldRetry = false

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
            hasGivenUp -> SceneOffset(x.sceneUnit, y.sceneUnit)
            path.count == 0 || path.reachesDestination || !path.isComplete -> SceneOffset(destinationX.sceneUnit, destinationY.sceneUnit)
            else -> path.pointAt(path.count - 1)
        }

    /**
     * Returns the place to go straight to now on the way from [position] to [destination], without passing it. To be called on
     * every frame the actor is to move on, before it moves.
     *
     * @param position Where the actor is, in scene units.
     * @param destination Where it is to get to, which may change at any time.
     * @param maximumStep How far the actor moves on this frame at most, so that it goes on around a corner within a step instead
     * of stopping at it.
     * @param deltaTimeInMilliseconds The time since the last frame.
     */
    fun update(position: SceneOffset, destination: SceneOffset, maximumStep: SceneUnit, deltaTimeInMilliseconds: Int): SceneOffset {
        // Whoever wasn't asked to move meanwhile wasn't held up either.
        if (manager.tick - lastTick > 1) resetProgress()
        lastTick = manager.tick
        x = position.x.raw
        y = position.y.raw
        destinationX = destination.x.raw
        destinationY = destination.y.raw
        if (!x.isFinite() || !y.isFinite() || !destinationX.isFinite() || !destinationY.isFinite()) {
            reset()
            return destination
        }
        val destinationMovedBy = distanceBetween(destinationX, destinationY, plannedX, plannedY)
        if (path.count > 0 && destinationMovedBy > range * FORGOTTEN_AFTER_RADII) reset()
        if (path.count == 0) {
            requestPlan()
            return destination
        }
        if (destinationMovedBy > range) {
            heldUpCount = 0
            requestPlan()
        }
        val endsShort = path.isComplete && !path.reachesDestination
        if (endsShort && destinationMovedBy > tolerance) shouldRetry = true
        lookAtChanges(deltaTimeInMilliseconds)
        goOn()
        val last = path.count - 1
        val isFollowingDestination = next == last && path.reachesDestination
        // It may have moved out of the area by too little to be looked for again otherwise.
        val hasDestinationLeft = path.reachesDestination && !area.isInside(destinationX, destinationY)
        if (hasDestinationLeft) requestPlan()
        val nextX = if (isFollowingDestination) area.nearestX(destinationX) else path.xs[next]
        val nextY = if (isFollowingDestination) area.nearestY(destinationY) else path.ys[next]
        val distance = distanceBetween(x, y, nextX, nextY)
        val isAtEnd = next == last && distance <= tolerance
        if (!path.isComplete && next == last && distance < 2 * range) requestPlan()
        if (!isAtEnd && maximumStep.raw > 0f) noteProgress(distance, maximumStep.raw, deltaTimeInMilliseconds)
        hasArrived = !hasDestinationLeft && destinationMovedBy <= (if (endsShort) tolerance else range) && (hasGivenUp || (isAtEnd && path.isComplete))
        if (isPlanNeeded) requestPlan()
        return if (next < last && distance < maximumStep.raw) goAround(maximumStep.raw) else SceneOffset(nextX.sceneUnit, nextY.sceneUnit)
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
        // Setting off for the place after that isn't any progress yet.
        nearestToNext = Float.POSITIVE_INFINITY
        val share = if (distance > left) left / distance else 1f
        return SceneOffset((fromX + (path.xs[next] - fromX) * share).sceneUnit, (fromY + (path.ys[next] - fromY) * share).sceneUnit)
    }

    /**
     * Changes how much room the actor needs, as `NavigationManager.newNavigator` takes it, and has its way looked for again if it does.
     */
    fun resize(radius: SceneUnit, reach: SceneUnit = radius) {
        requireSize(radius, reach)
        if (radius == this.radius && reach == this.reach) return
        this.radius = radius
        this.reach = reach
        tolerance = CellLayer.toleranceOf(radius.raw)
        slack = slackOf(radius.raw, reach.raw)
        area.set(minX, minY, maxX, maxY, range)
        reset()
    }

    /**
     * Keeps the actor's ways within an area, such as the scene's bounds, with all of its [radius]. A destination outside it is
     * one that can't be reached, and an actor that is outside goes in. Nothing limits them until this is called.
     *
     * It may be called on every frame, with an area that keeps changing: the way is looked for again at once if it leads out of
     * it, and otherwise after a while, in case there is a better one.
     *
     * @param topLeft The corner of the area with the lowest coordinates, in scene units.
     * @param bottomRight The corner of the area with the highest coordinates.
     */
    fun confineTo(topLeft: SceneOffset, bottomRight: SceneOffset) {
        if (topLeft.x.raw == minX && topLeft.y.raw == minY && bottomRight.x.raw == maxX && bottomRight.y.raw == maxY) return
        require(topLeft.x.raw <= bottomRight.x.raw && topLeft.y.raw <= bottomRight.y.raw) { "The area from $topLeft to $bottomRight has its corners the wrong way around." }
        val wasInArea = isAboutInArea(x, y)
        minX = topLeft.x.raw
        minY = topLeft.y.raw
        maxX = bottomRight.x.raw
        maxY = bottomRight.y.raw
        area.set(minX, minY, maxX, maxY, range)
        hasAreaChanged = true
        if (path.count == 0) return
        val isLeftOutside = wasInArea && !isAboutInArea(x, y)
        if (isLeftOutside || leadsOutside()) tryAgain() else retryLater()
    }

    /**
     * Whether the way leads out of the area from inside it. Until an actor that is outside gets in, its way may lead anywhere.
     */
    private fun leadsOutside(): Boolean {
        var hasEntered = isAboutInArea(x, y)
        for (index in next until path.count) {
            val isInside = isAboutInArea(path.xs[index], path.ys[index])
            if (hasEntered && !isInside) return true
            hasEntered = isInside
        }
        return false
    }

    /**
     * Whether the place is in the area, or as little outside as one that was on the edge of an area that has hardly changed.
     */
    private fun isAboutInArea(x: Float, y: Float) = area.distanceOutside(x, y) <= tolerance

    private fun retryLater() {
        shouldRetry = true
        if (retryIn <= 0) retryIn = RETRY_AFTER_IN_MILLISECONDS
    }

    /**
     * Forgets the way, so that the next [update] looks for one anew.
     */
    fun reset() {
        path.clear()
        hasArrived = false
        isPlanNeeded = false
        shouldRetry = false
        retryIn = 0
        resetProgress()
    }

    private fun resetProgress() {
        nearestToNext = Float.POSITIVE_INFINITY
        heldUpFor = 0
        heldUpCount = 0
    }

    private fun requestPlan() {
        if (isQueued) return
        isPlanNeeded = false
        isQueued = true
        manager.enqueue(this)
    }

    /**
     * Goes on to the next place of the path at each it gets to, and asks for a new one if it is no longer on it.
     */
    private fun goOn() {
        val last = path.count - 1
        while (next < last && distanceBetween(x, y, path.xs[next], path.ys[next]) <= maxOf(tolerance, slack)) {
            next++
            nearestToNext = Float.POSITIVE_INFINITY
            heldUpFor = 0
        }
        if (next > 0 && distanceToSegment(x, y, path.xs[next - 1], path.ys[next - 1], path.xs[next], path.ys[next]) > range * OFF_THE_PATH_IN_RADII + slack) requestPlan()
    }

    private fun noteProgress(distance: Float, maximumStep: Float, deltaTimeInMilliseconds: Int) {
        if (heldUpCount > 0 && distanceBetween(x, y, heldUpX, heldUpY) > range) heldUpCount = 0
        // A slow actor gets ahead by less than the tolerance in the time it takes to count as held up.
        if (distance < nearestToNext - minOf(tolerance, couldMoveBy * PROGRESS_SHARE)) {
            // The first distance measured on a new way isn't any progress yet.
            if (nearestToNext.isFinite()) heldUpFor = 0
            nearestToNext = distance
            couldMoveBy = 0f
        }
        couldMoveBy += maximumStep
        heldUpFor += deltaTimeInMilliseconds
        if (heldUpFor < HELD_UP_AFTER_IN_MILLISECONDS) return
        heldUpFor = 0
        if (heldUpCount == 0) {
            heldUpX = x
            heldUpY = y
        }
        heldUpCount++
        requestPlan()
    }

    private fun lookAtChanges(deltaTimeInMilliseconds: Int) {
        val changes = manager.changes
        if (!changes.isKnown(seenChangeCount)) {
            requestPlan()
        } else {
            for (number in seenChangeCount until changes.count) {
                if (walker != null && changes.maskOf(number) === walker.collisionMask) continue
                if (changes.isBlocked(number)) {
                    if (isInTheWay(number)) tryAgain()
                } else if (!path.reachesDestination) {
                    shouldRetry = true
                } else if (isShortcut(number)) {
                    tryAgain()
                }
            }
        }
        seenChangeCount = changes.count
        if (retryIn > 0) retryIn -= deltaTimeInMilliseconds
        if (shouldRetry && retryIn <= 0) requestPlan()
    }

    /**
     * Looks for another way since the one there is isn't the best any more, which one that gave up on it may get ahead on.
     */
    private fun tryAgain() {
        heldUpCount = 0
        requestPlan()
    }

    private fun isInTheWay(number: Int): Boolean {
        val changes = manager.changes
        var fromX = x
        var fromY = y
        for (index in next until path.count) {
            val isNear = isSegmentNearBounds(
                fromX, fromY, path.xs[index], path.ys[index],
                changes.minX(number), changes.minY(number), changes.maxX(number), changes.maxY(number),
                distance = range,
            )
            if (isNear) return true
            fromX = path.xs[index]
            fromY = path.ys[index]
        }
        return false
    }

    /**
     * Whether a way through the place that isn't blocked any more could be shorter than what is left of the one there is.
     */
    private fun isShortcut(number: Int): Boolean {
        val changes = manager.changes
        val last = path.count - 1
        var left = distanceBetween(x, y, path.xs[next], path.ys[next])
        for (index in next until last) left += distanceBetween(path.xs[index], path.ys[index], path.xs[index + 1], path.ys[index + 1])
        val through = distanceToBounds(x, y, changes.minX(number), changes.minY(number), changes.maxX(number), changes.maxY(number)) +
            distanceToBounds(path.xs[last], path.ys[last], changes.minX(number), changes.minY(number), changes.maxX(number), changes.maxY(number))
        return through + range < left
    }

    /**
     * Called as the manager starts looking for the way.
     */
    internal fun onPlanning(area: WalkingArea) {
        area.set(minX, minY, maxX, maxY, range)
        hasAreaChanged = false
        plannedX = destinationX
        plannedY = destinationY
        plannedRadius = range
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
        // A way for the size it had leads through where it doesn't fit, or not through where it does.
        if (plannedRadius != range) return
        val previousDistance = distanceFromEnd()
        path.copyFrom(found)
        // What changed meanwhile was only looked at for the way before, and the search may have been past it already.
        seenChangeCount = plannedChangeCount
        shouldRetry = false
        if (previousDistance - distanceFromEnd() > range) heldUpCount = 0
        next = if (path.count > 1) 1 else 0
        nearestToNext = Float.POSITIVE_INFINITY
        if (!path.reachesDestination) retryIn = RETRY_AFTER_IN_MILLISECONDS
        if (hasAreaChanged) retryLater()
        if (path.count > 1 && (path.xs[0] != x || path.ys[0] != y)) joinPath()
    }

    /**
     * Makes the path start from where the actor is, if it can walk straight onto it, since it went on while the search did and may be
     * past its first places already.
     */
    private fun joinPath() {
        if (!manager.isLineFree(this, path.xs[1], path.ys[1])) return
        var joinedAt = 1
        while (joinedAt < path.count - 1 && joinedAt <= MAXIMUM_SKIP_COUNT && manager.isLineFree(this, path.xs[joinedAt + 1], path.ys[joinedAt + 1])) joinedAt++
        path.removeFirst(joinedAt - 1)
        path.set(0, x, y)
    }

    private fun distanceFromEnd() = (path.count - 1).let { last ->
        if (last < 0) Float.POSITIVE_INFINITY else distanceBetween(path.xs[last], path.ys[last], destinationX, destinationY)
    }

    private companion object {
        const val NEVER = -2

        /**
         * How far the destination has to move, in radii, for the way to where it was not to be worth following any more.
         */
        const val FORGOTTEN_AFTER_RADII = 8f
        const val OFF_THE_PATH_IN_RADII = 1.5f

        // Longer than something has to stand still to be in the way, so what holds it up is by then.
        const val HELD_UP_AFTER_IN_MILLISECONDS = 600
        const val HELD_UP_COUNT_TO_GIVE_UP = 3

        /**
         * The share of what the actor could have moved by that counts as getting ahead.
         */
        const val PROGRESS_SHARE = 0.1f
        const val RETRY_AFTER_IN_MILLISECONDS = 500
        const val MAXIMUM_SKIP_COUNT = 4

        fun slackOf(radius: Float, reach: Float) = sqrt(reach * reach - radius * radius)

        fun requireSize(radius: SceneUnit, reach: SceneUnit) {
            require(radius.raw > 0f && radius.raw.isFinite()) { "A walker's radius has to be more than zero, not ${radius.raw}." }
            require(reach.raw >= radius.raw && reach.raw.isFinite()) { "A walker's reach can't be less than its radius of ${radius.raw}, as ${reach.raw} is." }
        }
    }
}

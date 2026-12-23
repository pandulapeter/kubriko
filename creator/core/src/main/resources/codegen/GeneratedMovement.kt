/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.generated

import com.pandulapeter.kubriko.helpers.extensions.rad
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit

/**
 * The movement step the Blocks moving an Actor in relation to a place share: the velocity that takes it there, or to a
 * distance from it, on a frame, landing rather than passing it, as the Actor's update moves it by its velocity. Nothing
 * here allocates.
 */
object GeneratedMovement {
    /**
     * How near a place counts as there, in scene units.
     */
    const val ARRIVAL_DISTANCE = 0.01f

    /**
     * The longest step a frame moves an Actor by, in milliseconds, as its update takes it, so that a hitch, not a slow
     * frame rate, is what is capped. Below 30 frames per second a fast Actor can pass through a thin one it would hit at
     * 30 and up, since collisions are checked once a frame.
     */
    const val MAXIMUM_STEP_IN_MILLISECONDS = 100

    /**
     * Whether [position] is at [x] and [y]; a place that is no number, or endlessly far, counts as there, since there is no
     * way to it.
     */
    fun isThere(position: com.pandulapeter.kubriko.types.SceneOffset, x: Float, y: Float): Boolean {
        val offsetX = x - position.x.raw
        val offsetY = y - position.y.raw
        return !offsetX.isFinite() || !offsetY.isFinite() || !(offsetX * offsetX + offsetY * offsetY > ARRIVAL_DISTANCE * ARRIVAL_DISTANCE)
    }

    /**
     * The velocity, in scene units per second, that moves an Actor at [position] towards [x] and [y] at [speed] over a
     * frame of [deltaTimeInMilliseconds], slowing to land on the place where it would pass it. A speed of 0 or less, or
     * none, and a frame taking no time, stand still.
     */
    fun velocityTowards(
        position: com.pandulapeter.kubriko.types.SceneOffset,
        x: Float,
        y: Float,
        speed: Float,
        deltaTimeInMilliseconds: Int,
    ): com.pandulapeter.kubriko.types.SceneOffset {
        val offsetX = x - position.x.raw
        val offsetY = y - position.y.raw
        val distance = kotlin.math.sqrt(offsetX * offsetX + offsetY * offsetY)
        val seconds = deltaTimeInMilliseconds.coerceAtMost(MAXIMUM_STEP_IN_MILLISECONDS) / 1000f
        val step = if (speed > 0f && seconds > 0f) speed * seconds else 0f
        if (!(distance > 0f) || step == 0f) return com.pandulapeter.kubriko.types.SceneOffset.Zero
        val scale = if (distance <= step) 1f / seconds else speed / distance
        return com.pandulapeter.kubriko.types.SceneOffset((offsetX * scale).sceneUnit, (offsetY * scale).sceneUnit)
    }

    /**
     * The velocity that brings an Actor at [position] to [distance] from [x] and [y] at [speed] over a frame of
     * [deltaTimeInMilliseconds]: straight towards the place while it is farther, or, if [isAway], straight away from it
     * while it is nearer, landing at the distance rather than passing it. None otherwise, and none for a distance that is
     * no number or endless; one less than none is none. An Actor right on the place goes away from it to the right.
     */
    fun velocityToDistance(
        position: com.pandulapeter.kubriko.types.SceneOffset,
        x: Float,
        y: Float,
        distance: Float,
        speed: Float,
        deltaTimeInMilliseconds: Int,
        isAway: Boolean,
    ): com.pandulapeter.kubriko.types.SceneOffset {
        val kept = if (distance < 0f) 0f else distance
        var offsetX = x - position.x.raw
        var offsetY = y - position.y.raw
        var current = kotlin.math.sqrt(offsetX * offsetX + offsetY * offsetY)
        val isMoving = if (isAway) current < kept - ARRIVAL_DISTANCE else current > kept + ARRIVAL_DISTANCE
        if (!isMoving || !current.isFinite() || !kept.isFinite()) return com.pandulapeter.kubriko.types.SceneOffset.Zero
        if (!(current > 0f)) {
            offsetX = -1f
            offsetY = 0f
            current = 1f
        }
        return velocityTowards(position, x - offsetX / current * kept, y - offsetY / current * kept, speed, deltaTimeInMilliseconds)
    }

    /**
     * [velocity] shortened to stop where it takes an Actor at [position] to within [distance] of [x] and [y] over a frame of
     * [deltaTimeInMilliseconds], for one that goes there around something and is farther than that now.
     */
    fun velocityUntilWithin(
        velocity: com.pandulapeter.kubriko.types.SceneOffset,
        position: com.pandulapeter.kubriko.types.SceneOffset,
        x: Float,
        y: Float,
        distance: Float,
        deltaTimeInMilliseconds: Int,
    ): com.pandulapeter.kubriko.types.SceneOffset {
        val kept = if (distance < 0f) 0f else distance
        val seconds = deltaTimeInMilliseconds.coerceAtMost(MAXIMUM_STEP_IN_MILLISECONDS) / 1000f
        val offsetX = x - position.x.raw
        val offsetY = y - position.y.raw
        val current = kotlin.math.sqrt(offsetX * offsetX + offsetY * offsetY)
        val offsetAfterX = offsetX - velocity.x.raw * seconds
        val offsetAfterY = offsetY - velocity.y.raw * seconds
        val after = kotlin.math.sqrt(offsetAfterX * offsetAfterX + offsetAfterY * offsetAfterY)
        return if (after < kept && current > kept) velocity * ((current - kept) / (current - after)) else velocity
    }

    /**
     * How far from a place a random point within [distance] of it lies, for a [random] number from 0 to 1, spread so the
     * points fill the circle evenly rather than crowding at its center; none for a distance that is no number, endless, or
     * less than none.
     */
    fun reachWithin(distance: Float, random: Float): Float = if (distance > 0f && distance.isFinite()) distance * kotlin.math.sqrt(random) else 0f

    /**
     * [velocity] slowed down by [rate] scene units per second each second over a frame of [deltaTimeInMilliseconds],
     * keeping its direction and stopping rather than going backwards. A rate of 0 or less, or none, and a frame taking no
     * time keep it as it is, and a velocity that is no number or endless stops.
     */
    fun slowedDown(velocity: com.pandulapeter.kubriko.types.SceneOffset, rate: Float, deltaTimeInMilliseconds: Int): com.pandulapeter.kubriko.types.SceneOffset {
        val speed = kotlin.math.sqrt(velocity.x.raw * velocity.x.raw + velocity.y.raw * velocity.y.raw)
        if (!speed.isFinite()) return com.pandulapeter.kubriko.types.SceneOffset.Zero
        val step = if (rate > 0f) rate * (deltaTimeInMilliseconds.coerceAtMost(MAXIMUM_STEP_IN_MILLISECONDS) / 1000f) else 0f
        if (!(step > 0f)) return velocity
        if (speed <= step) return com.pandulapeter.kubriko.types.SceneOffset.Zero
        return velocity * ((speed - step) / speed)
    }

    /**
     * Whether [velocity] stands still.
     */
    fun isStill(velocity: com.pandulapeter.kubriko.types.SceneOffset): Boolean = velocity.x.raw == 0f && velocity.y.raw == 0f

    /**
     * How near a direction counts as faced, in radians.
     */
    const val FACING_TOLERANCE = 0.0001f

    /**
     * The rotation that turns an Actor at [position], rotated by [rotation], towards [x] and [y] at [degreesPerSecond] over
     * a frame of [deltaTimeInMilliseconds], the shorter way round, landing on the direction rather than passing it. A speed
     * of 0 or less, or none, a frame taking no time, and a place right on the Actor, no number, or endlessly far keep it as
     * it is. Only the turn is folded into one turn, never the rotation, which goes on from where it was.
     */
    fun rotationTowards(
        rotation: com.pandulapeter.kubriko.types.AngleRadians,
        position: com.pandulapeter.kubriko.types.SceneOffset,
        x: Float,
        y: Float,
        degreesPerSecond: Float,
        deltaTimeInMilliseconds: Int,
    ): com.pandulapeter.kubriko.types.AngleRadians {
        val turn = turnTo(rotation, position, x, y)
        val step = if (degreesPerSecond > 0f) degreesPerSecond * DEGREES_TO_RADIANS * (deltaTimeInMilliseconds.coerceAtMost(MAXIMUM_STEP_IN_MILLISECONDS) / 1000f) else 0f
        if (!(step > 0f) || turn == 0f) return rotation
        return (rotation.raw + if (kotlin.math.abs(turn) <= step) turn else kotlin.math.sign(turn) * step).rad
    }

    /**
     * Whether an Actor at [position], rotated by [rotation], faces [x] and [y]; a place it can't turn to counts as faced.
     */
    fun isFacing(rotation: com.pandulapeter.kubriko.types.AngleRadians, position: com.pandulapeter.kubriko.types.SceneOffset, x: Float, y: Float): Boolean =
        kotlin.math.abs(turnTo(rotation, position, x, y)) <= FACING_TOLERANCE

    /**
     * The shorter turn, in radians from -π to π, from [rotation] to the direction of [x] and [y] from [position]: 0 where
     * there is no direction to turn to.
     */
    private fun turnTo(rotation: com.pandulapeter.kubriko.types.AngleRadians, position: com.pandulapeter.kubriko.types.SceneOffset, x: Float, y: Float): Float {
        val offsetX = x - position.x.raw
        val offsetY = y - position.y.raw
        if (!offsetX.isFinite() || !offsetY.isFinite() || (offsetX == 0f && offsetY == 0f) || !rotation.raw.isFinite()) return 0f
        return wrapped(kotlin.math.atan2(offsetY, offsetX) - rotation.raw)
    }

    private fun wrapped(radians: Float): Float {
        val turn = radians % FULL_TURN
        return when {
            turn > kotlin.math.PI.toFloat() -> turn - FULL_TURN
            turn <= -kotlin.math.PI.toFloat() -> turn + FULL_TURN
            else -> turn
        }
    }

    private const val FULL_TURN = 6.2831855f
    private const val DEGREES_TO_RADIANS = 0.017453292f
}

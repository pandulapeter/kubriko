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
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.navigation.NavigationGround
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Everything one can't walk through: the [obstacles] and what the [ground] blocks. Nothing here allocates, and its last
 * answer is kept in fields.
 */
internal class Surroundings(
    private val obstacles: SpatialHashGrid,
    private val ground: NavigationGround?,
) {
    private val maskDistance = MaskDistance()

    /**
     * The mask of the one walking, which isn't in its own way.
     */
    var excluded: CollisionMask? = null

    /**
     * The place [findPlace] found, and the room around it.
     */
    var placeX = 0f
        private set
    var placeY = 0f
        private set
    var placeRoom = 0f
        private set

    /**
     * The direction [findWayOffGround] found.
     */
    private var offGroundX = 0f
    private var offGroundY = 0f

    /**
     * Finds the place nearest to ([x], [y]) with [radius] of room around it, stepping out of what is too near a few times
     * without going farther than [reach] on either axis, or the roomiest it came across if none has that much.
     *
     * @param farthestRoom The most room worth knowing about: a place with more is said to have this much.
     */
    fun findPlace(x: Float, y: Float, radius: Float, reach: Float, farthestRoom: Float) {
        val searched = reach + farthestRoom
        val count = obstacles.findCandidates((x - searched).sceneUnit, (y - searched).sceneUnit, (x + searched).sceneUnit, (y + searched).sceneUnit)
        val pushedRoom = radius * (1f + ROUNDING_SHARE)
        var atX = x
        var atY = y
        placeRoom = Float.NEGATIVE_INFINITY
        for (push in 0..MAXIMUM_PUSH_COUNT) {
            var nearest = farthestRoom
            var awayX = 0f
            var awayY = 0f
            val candidates = obstacles.candidateIndices
            for (index in 0 until count) {
                val mask = obstacles.maskAt(candidates[index])
                if (mask === excluded) continue
                maskDistance.measure(mask, atX, atY)
                if (maskDistance.distance < nearest) {
                    nearest = maskDistance.distance
                    awayX = maskDistance.awayX
                    awayY = maskDistance.awayY
                }
            }
            val groundRoom = groundRoomAt(atX, atY)
            val room = min(nearest, groundRoom)
            if (room > placeRoom) {
                placeX = atX
                placeY = atY
                placeRoom = room
            }
            if (room >= radius || reach <= 0f) return
            if (groundRoom < nearest && findWayOffGround(atX, atY, step = radius * GROUND_SLOPE_STEP_IN_RADII)) {
                atX += offGroundX * (pushedRoom - groundRoom)
                atY += offGroundY * (pushedRoom - groundRoom)
            } else {
                if (nearest >= radius) return
                atX += awayX * (pushedRoom - nearest)
                atY += awayY * (pushedRoom - nearest)
            }
            if (abs(atX - x) > reach || abs(atY - y) > reach) return
        }
    }

    /**
     * Finds the place right beside ([x], [y]) that has enough room if this one, which has [room], is only a little short of it, and returns
     * whether there is one. A walker gets to such a place along the ground, as that is only asked about in places, but isn't
     * inside of anything it would have to be let through.
     */
    fun findFittingPlaceBeside(x: Float, y: Float, room: Float, radius: Float, tolerance: Float, groundStep: Float): Boolean {
        val fittingRoom = radius - tolerance
        if (room >= fittingRoom || room < radius * ABOUT_FITTING_SHARE) return false
        findPlace(x, y, radius, reach = radius * (1f - ABOUT_FITTING_SHARE), farthestRoom = radius)
        return placeRoom >= fittingRoom && isClear(x, y, placeX, placeY, room - tolerance, groundStep)
    }

    /**
     * Finds the direction, of length 1, that leads away from the blocked ground the fastest, and returns whether there is one: a
     * ground that only knows yes and no tells of none.
     */
    private fun findWayOffGround(x: Float, y: Float, step: Float): Boolean {
        val slopeX = groundRoomAt(x + step, y) - groundRoomAt(x - step, y)
        val slopeY = groundRoomAt(x, y + step) - groundRoomAt(x, y - step)
        val steepness = sqrt(slopeX * slopeX + slopeY * slopeY)
        if (!steepness.isFinite() || steepness == 0f) return false
        offGroundX = slopeX / steepness
        offGroundY = slopeY / steepness
        return true
    }

    fun roomAt(x: Float, y: Float, farthestRoom: Float): Float {
        findPlace(x, y, radius = farthestRoom, reach = 0f, farthestRoom = farthestRoom)
        return placeRoom
    }

    // A safe call would box the answer.
    private fun groundRoomAt(x: Float, y: Float) = if (ground == null) Float.POSITIVE_INFINITY else ground.roomAt(SceneOffset(x.sceneUnit, y.sceneUnit)).raw

    /**
     * Whether everything on the segment from ([ax], [ay]) to ([bx], [by]) has at least [room] around it. The ground is
     * asked about every [groundStep] of it.
     */
    fun isClear(ax: Float, ay: Float, bx: Float, by: Float, room: Float, groundStep: Float): Boolean {
        val length = distanceBetween(ax, ay, bx, by)
        // The part's bounds are what is looked through, so a long diagonal is taken in parts.
        val partCount = max(1f, ceil(length / (groundStep * GROUND_STEPS_PER_PART))).toInt()
        var fromX = ax
        var fromY = ay
        for (part in 1..partCount) {
            val share = part.toFloat() / partCount
            val toX = if (part == partCount) bx else ax + (bx - ax) * share
            val toY = if (part == partCount) by else ay + (by - ay) * share
            if (!isPartClear(fromX, fromY, toX, toY, room)) return false
            fromX = toX
            fromY = toY
        }
        return ground == null || isGroundClear(ax, ay, bx, by, length, room, groundStep)
    }

    /**
     * Whether the segment keeps [margin] of room to everything that ([ax], [ay]) isn't inside of already. The ground isn't asked about.
     */
    fun leadsIntoNothingElse(ax: Float, ay: Float, bx: Float, by: Float, margin: Float): Boolean {
        val count = obstacles.findCandidates(min(ax, bx).sceneUnit, min(ay, by).sceneUnit, max(ax, bx).sceneUnit, max(ay, by).sceneUnit)
        val candidates = obstacles.candidateIndices
        for (index in 0 until count) {
            val mask = obstacles.maskAt(candidates[index])
            if (mask === excluded) continue
            maskDistance.measure(mask, ax, ay)
            val distance = maskDistance.distance
            // One right at the edge of something isn't inside of it, and keeps half of what little room it has.
            if (distance > 0f && !maskDistance.isSegmentClear(mask, ax, ay, bx, by, min(margin, distance / 2))) return false
        }
        return true
    }

    private fun isPartClear(ax: Float, ay: Float, bx: Float, by: Float, room: Float): Boolean {
        val count = obstacles.findCandidates(
            minX = (min(ax, bx) - room).sceneUnit,
            minY = (min(ay, by) - room).sceneUnit,
            maxX = (max(ax, bx) + room).sceneUnit,
            maxY = (max(ay, by) + room).sceneUnit,
        )
        val candidates = obstacles.candidateIndices
        for (index in 0 until count) {
            val mask = obstacles.maskAt(candidates[index])
            if (mask !== excluded && !maskDistance.isSegmentClear(mask, ax, ay, bx, by, room)) return false
        }
        return true
    }

    private fun isGroundClear(ax: Float, ay: Float, bx: Float, by: Float, length: Float, room: Float, groundStep: Float): Boolean {
        val stepCount = max(1f, ceil(length / groundStep)).toInt()
        for (step in 0..stepCount) {
            val share = step.toFloat() / stepCount
            if (!(groundRoomAt(ax + (bx - ax) * share, ay + (by - ay) * share) >= room)) return false
        }
        return true
    }

    private companion object {
        const val MAXIMUM_PUSH_COUNT = 5
        const val GROUND_SLOPE_STEP_IN_RADII = 0.05f
        const val GROUND_STEPS_PER_PART = 16

        /**
         * The share of its radius one has to have around it to be only a little short of room, rather than inside of something.
         */
        const val ABOUT_FITTING_SHARE = 0.9f

        /**
         * The share of its radius one is pushed farther out than needed, so that rounding doesn't leave it short.
         */
        const val ROUNDING_SHARE = 0.0005f
    }
}

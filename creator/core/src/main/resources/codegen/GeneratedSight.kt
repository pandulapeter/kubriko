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

/**
 * Whether an Actor can see others: within a distance and an angle around the direction it faces, between their
 * positions, with nothing in the way that blocks its sight, by the box around each. Nothing here allocates.
 */
object GeneratedSight {
    /**
     * Whether any of [actors] other than [from], that [isRemoved] doesn't tell apart, is within [distance] of it and
     * within [angle] degrees around [facing] (0 is right, 90 is down), and [isBlocked] doesn't say something is in between.
     */
    inline fun <T : com.pandulapeter.kubriko.actor.traits.Positionable> canSee(
        from: com.pandulapeter.kubriko.actor.traits.Positionable,
        actors: List<T>,
        distance: Float,
        angle: Float,
        facing: Float,
        isRemoved: (T) -> Boolean,
        isBlocked: (T) -> Boolean,
    ): Boolean {
        if (!(distance >= 0f) || !(angle > 0f)) return false
        val limit = distance * distance
        for (index in actors.indices) {
            val actor = actors[index]
            if (actor === from || isRemoved(actor)) continue
            val offset = actor.body.position - from.body.position
            val x = offset.x.raw
            val y = offset.y.raw
            if (x * x + y * y > limit || !isInView(x, y, angle, facing)) continue
            if (!isBlocked(actor)) return true
        }
        return false
    }

    /**
     * Whether any of [blockers] other than [from] and [target], that [isRemoved] doesn't tell apart, is in the way between
     * their positions.
     */
    inline fun <T : com.pandulapeter.kubriko.actor.traits.Positionable> isBlocked(
        from: com.pandulapeter.kubriko.actor.traits.Positionable,
        target: com.pandulapeter.kubriko.actor.traits.Positionable,
        blockers: List<T>,
        isRemoved: (T) -> Boolean,
    ): Boolean {
        for (index in blockers.indices) {
            val blocker = blockers[index]
            if (blocker === from || blocker === target || isRemoved(blocker)) continue
            if (crosses(from, target, blocker.body.axisAlignedBoundingBox)) return true
        }
        return false
    }

    /**
     * Whether the direction of an offset of [x] and [y] is within [angle] degrees around [facing]. An offset of nothing,
     * an Actor right here, is always in view, and so is every direction for an angle of 360 or more.
     */
    fun isInView(x: Float, y: Float, angle: Float, facing: Float): Boolean {
        if (angle >= 360f || (x == 0f && y == 0f)) return true
        var turn = (kotlin.math.atan2(y, x) * 57.29578f - facing) % 360f
        if (turn > 180f) turn -= 360f else if (turn < -180f) turn += 360f
        return kotlin.math.abs(turn) <= angle / 2f
    }

    /**
     * Whether the line from [from]'s position to [target]'s goes through [box]: one only touching it doesn't, and neither
     * does one starting or ending inside it, so an Actor standing in or against a box still sees and is seen.
     */
    fun crosses(
        from: com.pandulapeter.kubriko.actor.traits.Positionable,
        target: com.pandulapeter.kubriko.actor.traits.Positionable,
        box: com.pandulapeter.kubriko.actor.body.AxisAlignedBoundingBox,
    ): Boolean {
        val fromX = from.body.position.x.raw
        val fromY = from.body.position.y.raw
        val deltaX = target.body.position.x.raw - fromX
        val deltaY = target.body.position.y.raw - fromY
        if (contains(box, fromX, fromY) || contains(box, fromX + deltaX, fromY + deltaY)) return false
        var enter = 0f
        var exit = 1f
        if (deltaX == 0f) {
            if (fromX < box.minXRaw || fromX > box.maxXRaw) return false
        } else {
            val first = (box.minXRaw - fromX) / deltaX
            val second = (box.maxXRaw - fromX) / deltaX
            enter = maxOf(enter, minOf(first, second))
            exit = minOf(exit, maxOf(first, second))
        }
        if (deltaY == 0f) {
            if (fromY < box.minYRaw || fromY > box.maxYRaw) return false
        } else {
            val first = (box.minYRaw - fromY) / deltaY
            val second = (box.maxYRaw - fromY) / deltaY
            enter = maxOf(enter, minOf(first, second))
            exit = minOf(exit, maxOf(first, second))
        }
        return enter < exit
    }

    /**
     * Whether [box] holds the point at [x] and [y], its edges included.
     */
    fun contains(box: com.pandulapeter.kubriko.actor.body.AxisAlignedBoundingBox, x: Float, y: Float): Boolean =
        x >= box.minXRaw && x <= box.maxXRaw && y >= box.minYRaw && y <= box.maxYRaw
}

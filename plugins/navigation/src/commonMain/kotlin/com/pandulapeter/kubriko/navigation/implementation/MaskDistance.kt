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

import com.pandulapeter.kubriko.collision.mask.CircleCollisionMask
import com.pandulapeter.kubriko.collision.mask.CollisionMask
import com.pandulapeter.kubriko.collision.mask.PolygonCollisionMask

/**
 * Measures how far places and segments are from collision masks. The last measurement's result is kept in fields, so that
 * measuring allocates nothing.
 */
internal class MaskDistance {

    /**
     * How far the last measured place is from the outline of the mask, negative inside.
     */
    var distance = 0f
        private set

    /**
     * The direction, one unit long, that leads away from the mask the shortest way from the last measured place.
     */
    var awayX = 0f
        private set
    var awayY = 0f
        private set

    fun measure(mask: CollisionMask, x: Float, y: Float) {
        if (mask is PolygonCollisionMask && mask.vertexCount > 0) {
            measurePolygon(mask, x, y)
        } else {
            val offsetX = x - mask.position.x.raw
            val offsetY = y - mask.position.y.raw
            val length = distanceBetween(0f, 0f, offsetX, offsetY)
            distance = length - if (mask is CircleCollisionMask) mask.radius.raw else 0f
            setAway(offsetX, offsetY, length)
        }
    }

    private fun setAway(x: Float, y: Float, length: Float) {
        awayX = if (length > 0f) x / length else 1f
        awayY = if (length > 0f) y / length else 0f
    }

    private fun measurePolygon(mask: PolygonCollisionMask, x: Float, y: Float) {
        val count = mask.vertexCount
        val centerX = mask.position.x.raw
        val centerY = mask.position.y.raw
        val last = mask.rotationMatrix * mask.vertexAt(count - 1)
        var fromX = centerX + last.x.raw
        var fromY = centerY + last.y.raw
        var nearest = Float.POSITIVE_INFINITY
        var nearestX = centerX
        var nearestY = centerY
        var isOnOneSide = false
        var isOnOtherSide = false
        for (index in 0 until count) {
            val vertex = mask.rotationMatrix * mask.vertexAt(index)
            val toX = centerX + vertex.x.raw
            val toY = centerY + vertex.y.raw
            val side = sideOf(fromX, fromY, toX, toY, x, y)
            if (side > 0f) isOnOneSide = true
            if (side < 0f) isOnOtherSide = true
            val share = nearestShareOfSegment(x, y, fromX, fromY, toX, toY)
            val onEdgeX = fromX + (toX - fromX) * share
            val onEdgeY = fromY + (toY - fromY) * share
            val edgeDistance = distanceBetween(x, y, onEdgeX, onEdgeY)
            if (edgeDistance < nearest) {
                nearest = edgeDistance
                nearestX = onEdgeX
                nearestY = onEdgeY
            }
            fromX = toX
            fromY = toY
        }
        val isInside = isOnOneSide != isOnOtherSide
        distance = if (isInside) -nearest else nearest
        when {
            !(nearest > 0f) -> setAway(x - centerX, y - centerY, distanceBetween(centerX, centerY, x, y))
            isInside -> setAway(nearestX - x, nearestY - y, nearest)
            else -> setAway(x - nearestX, y - nearestY, nearest)
        }
    }

    /**
     * Whether everything on the segment from ([ax], [ay]) to ([bx], [by]) is at least [room] from [mask].
     */
    fun isSegmentClear(mask: CollisionMask, ax: Float, ay: Float, bx: Float, by: Float, room: Float): Boolean {
        if (mask !is PolygonCollisionMask || mask.vertexCount == 0) {
            val radius = if (mask is CircleCollisionMask) mask.radius.raw else 0f
            return !(distanceToSegment(mask.position.x.raw, mask.position.y.raw, ax, ay, bx, by) < room + radius)
        }
        measurePolygon(mask, ax, ay)
        if (distance < room) return false
        val centerX = mask.position.x.raw
        val centerY = mask.position.y.raw
        val last = mask.rotationMatrix * mask.vertexAt(mask.vertexCount - 1)
        var fromX = centerX + last.x.raw
        var fromY = centerY + last.y.raw
        for (index in 0 until mask.vertexCount) {
            val vertex = mask.rotationMatrix * mask.vertexAt(index)
            val toX = centerX + vertex.x.raw
            val toY = centerY + vertex.y.raw
            if (distanceBetweenSegments(ax, ay, bx, by, fromX, fromY, toX, toY) < room) return false
            fromX = toX
            fromY = toY
        }
        return true
    }
}

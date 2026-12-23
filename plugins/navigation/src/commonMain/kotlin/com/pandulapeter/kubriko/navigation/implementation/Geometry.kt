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

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

internal fun distanceBetween(ax: Float, ay: Float, bx: Float, by: Float): Float {
    val x = bx - ax
    val y = by - ay
    return sqrt(x * x + y * y)
}

/**
 * How far along the segment from ([ax], [ay]) to ([bx], [by]) its nearest place to ([x], [y]) is, from 0 to 1.
 */
internal fun nearestShareOfSegment(x: Float, y: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
    val directionX = bx - ax
    val directionY = by - ay
    val lengthSquared = directionX * directionX + directionY * directionY
    if (!(lengthSquared > 0f)) return 0f
    return (((x - ax) * directionX + (y - ay) * directionY) / lengthSquared).coerceIn(0f, 1f)
}

internal fun distanceToSegment(x: Float, y: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
    val share = nearestShareOfSegment(x, y, ax, ay, bx, by)
    return distanceBetween(x, y, ax + (bx - ax) * share, ay + (by - ay) * share)
}

internal fun distanceBetweenSegments(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float, dx: Float, dy: Float): Float {
    val c = sideOf(ax, ay, bx, by, cx, cy)
    val d = sideOf(ax, ay, bx, by, dx, dy)
    val a = sideOf(cx, cy, dx, dy, ax, ay)
    val b = sideOf(cx, cy, dx, dy, bx, by)
    if (((c > 0f && d < 0f) || (c < 0f && d > 0f)) && ((a > 0f && b < 0f) || (a < 0f && b > 0f))) return 0f
    return min(
        min(distanceToSegment(ax, ay, cx, cy, dx, dy), distanceToSegment(bx, by, cx, cy, dx, dy)),
        min(distanceToSegment(cx, cy, ax, ay, bx, by), distanceToSegment(dx, dy, ax, ay, bx, by)),
    )
}

/**
 * Which side of the line from ([ax], [ay]) to ([bx], [by]) the place ([x], [y]) is on, by its sign.
 */
internal fun sideOf(ax: Float, ay: Float, bx: Float, by: Float, x: Float, y: Float) = (bx - ax) * (y - ay) - (by - ay) * (x - ax)

internal fun distanceToBounds(x: Float, y: Float, minX: Float, minY: Float, maxX: Float, maxY: Float): Float {
    val outsideX = max(0f, max(minX - x, x - maxX))
    val outsideY = max(0f, max(minY - y, y - maxY))
    return sqrt(outsideX * outsideX + outsideY * outsideY)
}

/**
 * Whether the segment from ([ax], [ay]) to ([bx], [by]) comes nearer than [distance] to the bounds.
 */
internal fun isSegmentNearBounds(ax: Float, ay: Float, bx: Float, by: Float, minX: Float, minY: Float, maxX: Float, maxY: Float, distance: Float): Boolean {
    if (max(ax, bx) < minX - distance || min(ax, bx) > maxX + distance || max(ay, by) < minY - distance || min(ay, by) > maxY + distance) return false
    if (distanceToBounds(ax, ay, minX, minY, maxX, maxY) < distance || distanceToBounds(bx, by, minX, minY, maxX, maxY) < distance) return true
    return distanceBetweenSegments(ax, ay, bx, by, minX, minY, maxX, maxY) < distance ||
        distanceBetweenSegments(ax, ay, bx, by, minX, maxY, maxX, minY) < distance ||
        distanceToSegment(minX, minY, ax, ay, bx, by) < distance ||
        distanceToSegment(maxX, minY, ax, ay, bx, by) < distance ||
        distanceToSegment(minX, maxY, ax, ay, bx, by) < distance ||
        distanceToSegment(maxX, maxY, ax, ay, bx, by) < distance
}

/**
 * The length of the shortest way between two places [x] and [y] apart that only goes straight and diagonally.
 */
internal fun octileLength(x: Float, y: Float): Float {
    val absoluteX = abs(x)
    val absoluteY = abs(y)
    return max(absoluteX, absoluteY) + min(absoluteX, absoluteY) * (SQUARE_ROOT_OF_TWO - 1f)
}

private const val SQUARE_ROOT_OF_TWO = 1.4142135f

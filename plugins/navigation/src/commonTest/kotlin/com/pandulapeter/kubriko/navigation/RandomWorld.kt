/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.navigation

import com.pandulapeter.kubriko.collision.SpatialHashGrid
import com.pandulapeter.kubriko.collision.mask.BoxCollisionMask
import com.pandulapeter.kubriko.collision.mask.CircleCollisionMask
import com.pandulapeter.kubriko.collision.mask.CollisionMask
import com.pandulapeter.kubriko.collision.mask.EllipseCollisionMask
import com.pandulapeter.kubriko.collision.mask.PolygonCollisionMask
import com.pandulapeter.kubriko.helpers.extensions.rad
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import kotlin.math.hypot
import kotlin.math.min
import kotlin.random.Random

/**
 * A scene of shapes at random places, some of which overlap, that can be changed at random too.
 */
internal class RandomWorld(private val random: Random, maskCount: Int, val size: Float = 1_000f) {
    val masks = MutableList(maskCount) { newMask() }
    val grid = SpatialHashGrid().also(::fill)

    fun place() = at(random.nextFloat() * size, random.nextFloat() * size)

    /**
     * A place with at least [room] around it, or null if a few tries came across none.
     */
    fun freePlace(room: Float): SceneOffset? = generateSequence(::place).take(50).firstOrNull { roomAt(it.x.raw, it.y.raw) >= room }

    private fun newMask(): CollisionMask {
        val place = place()
        val size = SceneSize((random.nextFloat() * 200 + 2).sceneUnit, (random.nextFloat() * 200 + 2).sceneUnit)
        return when (random.nextInt(3)) {
            0 -> CircleCollisionMask(place, (random.nextFloat() * 80 + 2).sceneUnit)
            1 -> EllipseCollisionMask(place, size).apply { rotation = (random.nextFloat() * 6).rad }
            else -> BoxCollisionMask(place, size).apply { rotation = (random.nextFloat() * 6).rad }
        }
    }

    /**
     * Adds, removes, moves, or turns one of the masks, and tells [onChanged] about where it was and where it is.
     */
    fun change(onChanged: (SceneOffset, SceneOffset) -> Unit) {
        fun tell(mask: CollisionMask) = mask.axisAlignedBoundingBox.let { onChanged(it.min, it.max) }
        val changed = masks.random(random)
        when (random.nextInt(4)) {
            0 -> newMask().let {
                masks += it
                tell(it)
            }
            1 -> if (masks.size > 1) {
                masks -= changed
                tell(changed)
            }
            2 -> {
                tell(changed)
                changed.position = place()
                tell(changed)
            }
            else -> if (changed is PolygonCollisionMask) {
                tell(changed)
                changed.rotation = (random.nextFloat() * 6).rad
                tell(changed)
            }
        }
        fill(grid)
    }

    private fun fill(grid: SpatialHashGrid) {
        grid.clear()
        masks.forEach(grid::add)
        grid.rebuild()
    }

    /**
     * How far the place is from the nearest mask that [isThere], negative inside, worked out in doubles and without anything the
     * plugin measures with.
     */
    fun roomAt(x: Float, y: Float, isThere: (CollisionMask) -> Boolean = { true }) =
        masks.minOfOrNull { if (isThere(it)) distanceTo(it, x.toDouble(), y.toDouble()) else Double.POSITIVE_INFINITY } ?: Double.POSITIVE_INFINITY

    fun keepOnly(kept: List<CollisionMask>) {
        masks.clear()
        masks += kept
        fill(grid)
    }

    fun distanceTo(mask: CollisionMask, x: Double, y: Double): Double {
        if (mask is CircleCollisionMask) return hypot(x - mask.position.x.raw, y - mask.position.y.raw) - mask.radius.raw
        mask as PolygonCollisionMask
        val corners = List(mask.vertexCount) { index -> mask.position + mask.rotationMatrix * mask.vertexAt(index) }
        var nearest = Double.POSITIVE_INFINITY
        var isInside = false
        for (index in corners.indices) {
            val ax = corners[index].x.raw.toDouble()
            val ay = corners[index].y.raw.toDouble()
            val bx = corners[(index + 1) % corners.size].x.raw.toDouble()
            val by = corners[(index + 1) % corners.size].y.raw.toDouble()
            val lengthSquared = (bx - ax) * (bx - ax) + (by - ay) * (by - ay)
            val share = if (lengthSquared == 0.0) 0.0 else (((x - ax) * (bx - ax) + (y - ay) * (by - ay)) / lengthSquared).coerceIn(0.0, 1.0)
            nearest = min(nearest, hypot(x - ax - (bx - ax) * share, y - ay - (by - ay) * share))
            if ((ay > y) != (by > y) && x < (bx - ax) * (y - ay) / (by - ay) + ax) isInside = !isInside
        }
        return if (isInside) -nearest else nearest
    }
}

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

import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.body.PointBody
import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.collision.SpatialHashGrid
import com.pandulapeter.kubriko.collision.extensions.slidingMovement
import com.pandulapeter.kubriko.collision.mask.BoxCollisionMask
import com.pandulapeter.kubriko.collision.mask.CircleCollisionMask
import com.pandulapeter.kubriko.collision.mask.CollisionMask
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.navigation.implementation.MaskDistance
import com.pandulapeter.kubriko.navigation.implementation.distanceBetween
import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize

internal fun at(x: Float, y: Float) = SceneOffset(x.sceneUnit, y.sceneUnit)

/**
 * A box from its edges.
 */
internal fun box(left: Float, top: Float, right: Float, bottom: Float) = BoxCollisionMask(
    initialPosition = at((left + right) / 2, (top + bottom) / 2),
    initialSize = SceneSize((right - left).sceneUnit, (bottom - top).sceneUnit),
)

internal fun circle(x: Float, y: Float, radius: Float) = CircleCollisionMask(at(x, y), radius.sceneUnit)

internal fun gridOf(vararg masks: CollisionMask) = SpatialHashGrid().also { grid ->
    masks.forEach(grid::add)
    grid.rebuild()
}

internal val NavigationPath.points get() = List(count, ::pointAt)

internal val NavigationPath.length get() = points.zipWithNext { a, b -> distance(a, b) }.sum()

internal fun distance(a: SceneOffset, b: SceneOffset) = distanceBetween(a.x.raw, a.y.raw, b.x.raw, b.y.raw)

/**
 * How near the path comes to [mask], measured at many places along it, independently of how the search checks lines.
 */
internal fun NavigationPath.nearestTo(mask: CollisionMask): Float {
    val measure = MaskDistance()
    return points.zipWithNext().minOf { (a, b) ->
        val count = (distance(a, b) / 0.5f).toInt() + 1
        (0..count).minOf { step ->
            val place = a + (b - a) * (step.toFloat() / count)
            measure.measure(mask, place.x.raw, place.y.raw)
            measure.distance
        }
    }
}

internal class Wall(override val collisionMask: CollisionMask, override var isNavigationObstacle: Boolean = true) : Actor, NavigationObstacle {
    override val body = PointBody(collisionMask.position)
}

/**
 * Walks to [destination] at [speed] a second, stopped by the [walls] and walkers it runs into, as a game would move it.
 */
internal class Walker(
    manager: NavigationManager,
    start: SceneOffset,
    var destination: SceneOffset,
    radius: Float = 20f,
    private val speed: Float = 200f,
    private val walls: List<CollisionMask> = emptyList(),
    override val collisionMask: CollisionMask = CircleCollisionMask(start, radius.sceneUnit),
    reach: Float = radius,
) : Actor, Dynamic, NavigationObstacle {
    override val body = PointBody(start)
    val navigator = manager.newNavigator(radius.sceneUnit, walker = this, reach = reach.sceneUnit)
    var isWalking = true
    val position get() = collisionMask.position

    override fun update(deltaTimeInMilliseconds: Int) {
        if (!isWalking) return
        val step = speed * deltaTimeInMilliseconds / 1000f
        val next = navigator.update(position, destination, step.sceneUnit, deltaTimeInMilliseconds)
        if (navigator.hasArrived) return
        val offset = next - position
        val length = distance(next, position)
        val movement = if (length <= step) offset else offset * (step / length)
        collisionMask.position += if (walls.isEmpty()) movement else collisionMask.slidingMovement(movement, walls)
    }
}

internal class Scene(val manager: NavigationManager, val kubriko: ManualKubriko) {
    fun add(vararg actors: Actor) {
        kubriko.actorManager.add(*actors)
        kubriko.actorManager.awaitProcessed()
        settle()
    }

    fun remove(vararg actors: Actor) {
        kubriko.actorManager.remove(*actors)
        kubriko.actorManager.awaitProcessed()
        settle()
    }

    /**
     * Lets the lists kept for each type of actors catch up, which they do on a thread of their own.
     */
    private fun settle() = Thread.sleep(50)

    fun tick(milliseconds: Int = 16) = kubriko.tick(count = milliseconds / 16)

    /**
     * Ticks until [condition] holds, for as many milliseconds of the game at most, and returns whether it did.
     */
    fun tickUntil(milliseconds: Int, condition: () -> Boolean): Boolean {
        repeat(milliseconds / 16) {
            if (condition()) return true
            kubriko.tick()
        }
        return condition()
    }
}

internal fun scene(manager: NavigationManager = NavigationManager.newInstance(), test: Scene.() -> Unit) =
    newManualKubriko(manager).use { Scene(manager, it).test() }

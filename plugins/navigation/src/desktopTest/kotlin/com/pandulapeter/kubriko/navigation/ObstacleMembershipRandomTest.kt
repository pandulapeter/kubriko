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
import com.pandulapeter.kubriko.actor.traits.Group
import com.pandulapeter.kubriko.collision.SpatialHashGrid
import com.pandulapeter.kubriko.collision.mask.CollisionMask
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.testFixtures.applyAsOneBatch
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import com.pandulapeter.kubriko.types.SceneOffset
import org.junit.Assume
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Lets obstacles come, go, come back, take the place of equal ones, and change their masks, in two instances that share them, and expects each
 * manager to know of exactly those in its own scene, and those who walk there never to walk into one.
 * `KUBRIKO_STRESS=1` tries many more seeds; a failure message starts with the one that reproduces it.
 */
class ObstacleMembershipRandomTest {

    private open class Rock(override var collisionMask: CollisionMask) : NavigationObstacle {
        override val body = PointBody(collisionMask.position)
    }

    private class Twin(private val kind: Int, mask: CollisionMask) : Rock(mask) {
        override fun equals(other: Any?) = other is Twin && other.kind == kind

        override fun hashCode() = kind
    }

    private class Rocks(override var actors: List<Actor>) : Group

    private class Instance(val manager: NavigationManager) {
        val real = newManualKubriko(manager)
        val masks get() = real.actorManager.allActors.value.filterIsInstance<NavigationObstacle>().map { it.collisionMask }
    }

    private class Wanderer(val navigator: Navigator, var position: SceneOffset, val radius: Float) {
        var destination = position
    }

    private fun checkWhatIsInTheWay(seed: Int) {
        val random = Random(seed)
        val world = RandomWorld(random, maskCount = 24)
        val rocks = world.masks.mapIndexed { index, mask -> if (index < 9) Twin(index / 3, mask) else Rock(mask) }
        rocks[10].collisionMask = rocks[11].collisionMask
        val groups = List(3) { Rocks(emptyList()) }
        val everyone: List<Actor> = rocks + groups
        val instances = List(2) { Instance(NavigationManager.newInstance()) }
        try {
            repeat(40) { round ->
                val name = "Seed $seed, round $round"
                groups.random(random).actors = List(random.nextInt(6)) { rocks.random(random) }
                instances.forEach { it.change(name, random, everyone) }
                val changed = rocks.random(random)
                when (random.nextInt(3)) {
                    0 -> changed.collisionMask.position = world.place()
                    1 -> changed.collisionMask = RandomWorld(random, maskCount = 1).masks.single()
                }
                instances.shuffled(random).forEach { instance ->
                    instance.real.tick(0)
                    instance.real.tick(500)
                    val masks = instance.masks
                    repeat(60) {
                        val place = world.place()
                        val radius = 5 + random.nextFloat() * 40
                        val room = masks.minOfOrNull { world.distanceTo(it, place.x.raw.toDouble(), place.y.raw.toDouble()) } ?: Double.POSITIVE_INFINITY
                        if (abs(room - radius) > 0.3) assertEquals(room > radius, instance.manager.isFree(place, radius.sceneUnit), "$name: whether one of $radius fits at $place, with $room of room")
                    }
                }
            }
        } finally {
            instances.forEach { it.real.dispose() }
        }
    }

    private fun Instance.change(name: String, random: Random, everyone: List<Actor>) = real.actorManager.applyAsOneBatch(name) {
        repeat(1 + random.nextInt(4)) {
            val actors = List(1 + random.nextInt(5)) { everyone.random(random) }
            when (random.nextInt(10)) {
                0 -> real.actorManager.removeAll()
                in 1..5 -> real.actorManager.add(actors)
                6 -> {
                    real.actorManager.remove(actors)
                    real.actorManager.add(actors)
                }
                else -> real.actorManager.remove(actors)
            }
        }
    }

    private fun checkWanderers(seed: Int) {
        val random = Random(seed)
        val world = RandomWorld(random, maskCount = 5 + random.nextInt(20))
        val rocks = world.masks.map { Rock(it) }
        val instance = Instance(NavigationManager.newInstance(maximumCellsPerTick = listOf(20, 200, 1_024).random(random)))
        try {
            val actorManager = instance.real.actorManager
            actorManager.applyAsOneBatch { actorManager.add(rocks) }
            instance.real.tick(0)
            fun roomAt(place: SceneOffset) = instance.masks.minOfOrNull { world.distanceTo(it, place.x.raw.toDouble(), place.y.raw.toDouble()) } ?: Double.POSITIVE_INFINITY
            val common = world.place()
            val wanderers = List(6) {
                val radius = listOf(4f, 10f, 20f, 35f).random(random)
                generateSequence(world::place).take(200).firstOrNull { roomAt(it) >= radius + 1 }?.let { Wanderer(instance.manager.newNavigator(radius.sceneUnit), it, radius) }
            }.filterNotNull()

            fun step(milliseconds: Int, name: String) {
                wanderers.forEachIndexed { index, wanderer ->
                    val before = wanderer.position
                    wanderer.position = wanderer.navigator.update(before, wanderer.destination, (0.3f * milliseconds).sceneUnit, milliseconds)
                    val room = roomAt(wanderer.position)
                    assertTrue(room >= wanderer.radius - 0.25, "$name: wanderer $index of ${wanderer.radius} has $room of room after going from $before to ${wanderer.position}")
                }
                instance.real.tick(milliseconds)
            }
            repeat(400) { frame ->
                if (random.nextInt(20) == 0) wanderers.forEach { it.destination = if (random.nextBoolean()) common else world.place() }
                if (random.nextInt(25) == 0) {
                    val present = actorManager.allActors.value
                    val changed = List(1 + random.nextInt(4)) { rocks.random(random) }.distinct()
                    val coming = changed.filter { rock ->
                        if (rock !in present && random.nextBoolean()) rock.collisionMask.position = world.place()
                        wanderers.none { world.distanceTo(rock.collisionMask, it.position.x.raw.toDouble(), it.position.y.raw.toDouble()) < it.radius + 1 }
                    }
                    actorManager.applyAsOneBatch {
                        if (random.nextInt(4) == 0) actorManager.removeAll() else actorManager.remove(changed)
                        if (random.nextBoolean()) actorManager.add(coming)
                    }
                    instance.real.tick(0)
                }
                step(listOf(8, 16, 33, 150).random(random), "Seed $seed, frame $frame")
            }
            wanderers.forEach { it.destination = common }
            var framesLeft = 6_000
            // The first step is what tells the navigators of the new destination.
            do step(16, "Seed $seed, going to one place") while (framesLeft-- > 0 && !wanderers.all { it.navigator.hasArrived })
            val grid = SpatialHashGrid().apply {
                instance.masks.forEach(::add)
                rebuild()
            }
            val path = NavigationPath()
            wanderers.forEachIndexed { index, wanderer ->
                assertTrue(wanderer.navigator.hasArrived, "Seed $seed: wanderer $index is still at ${wanderer.position}")
                PathFinder(grid).findPath(wanderer.position, common, wanderer.radius.sceneUnit, path)
                if (path.reachesDestination) assertEquals(common, wanderer.position, "Seed $seed: wanderer $index")
            }
        } finally {
            instance.real.dispose()
        }
    }

    @Test
    fun onlyWhatIsInTheSceneIsInTheWay() = (0 until 15).forEach(::checkWhatIsInTheWay)

    @Test
    fun nobodyWalksIntoWhatComesAndGoes() = (0 until 15).forEach(::checkWanderers)

    @Test
    fun obstaclesComeAndGoWithManySeeds() {
        Assume.assumeTrue(System.getenv("KUBRIKO_STRESS") == "1")
        val firstSeed = Random.nextInt(1_000_000)
        println("Obstacles come and go with the seeds from $firstSeed")
        repeat(500) {
            checkWhatIsInTheWay(firstSeed + it)
            checkWanderers(firstSeed + it)
        }
    }
}

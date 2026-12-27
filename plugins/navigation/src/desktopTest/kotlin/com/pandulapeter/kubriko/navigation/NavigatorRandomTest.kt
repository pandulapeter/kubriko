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

import com.pandulapeter.kubriko.collision.mask.CollisionMask
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.types.SceneOffset
import org.junit.Assume
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Lets actors walk through scenes nobody thought of, with nothing but their [Navigator]s to keep them out of what is in the way.
 */
class NavigatorRandomTest {

    @Test
    fun nobodyWalksIntoAnything() = checkCrowds(seeds = 0 until 25)

    @Test
    fun nobodyWalksThroughAWallFromATightPlaceBesideTheGround() = checkCrowds(seeds = 585_085..585_085)

    @Test
    fun nobodyEverWalksIntoAnything() {
        Assume.assumeTrue(System.getenv("KUBRIKO_STRESS") == "1")
        val seeds = Random.nextInt(1_000_000).let { it until it + 2_000 }
        println("Navigators walk with the seeds $seeds")
        checkCrowds(seeds)
        checkWhatIsKept(seeds)
        checkSearchesInParts(seeds)
        checkClearance(seeds)
        checkChangesMeanwhile(seeds)
        checkEscapes(seeds)
        checkAreas(seeds)
        checkOddInput(seeds)
    }

    /**
     * Sends actors that nothing stops to one place after another, in frames of any length and with searches that take any number of
     * ticks, while shapes and the ground they can't walk on change, and expects each to be clear of everything on every frame, and to
     * arrive once nothing changes any more.
     */
    private fun checkCrowds(seeds: IntRange) = seeds.forEach { seed ->
        val random = Random(seed)
        val world = RandomWorld(random, maskCount = 5 + random.nextInt(25))
        val lake = world.place()
        val lakeRadius = random.nextFloat() * 150
        val ground = if (random.nextBoolean()) NavigationGround { (distance(it, lake) - lakeRadius).sceneUnit } else null
        var isThere = { _: CollisionMask -> true }
        fun roomAt(place: SceneOffset) = world.roomAt(place.x.raw, place.y.raw, isThere)
        fun roomBeforeLake(place: SceneOffset) = if (ground == null) Float.POSITIVE_INFINITY else distance(place, lake) - lakeRadius
        scene(NavigationManager.newInstance(ground, maximumCellsPerTick = listOf(20, 200, 1_024).random(random))) {
            val walls = world.masks.map { Wall(it) }
            add(*walls.toTypedArray())
            isThere = { mask -> walls.first { it.collisionMask === mask }.isNavigationObstacle }
            val walkers = List(6) {
                val radius = listOf(4f, 10f, 20f, 35f).random(random)
                val start = generateSequence(world::place).take(200).firstOrNull { roomAt(it) >= radius + 1 && roomBeforeLake(it) >= radius + 1 }
                start?.let { SeededWalker(manager.newNavigator(radius.sceneUnit), it, radius, speed = 50 + random.nextFloat() * 500) }
            }.filterNotNull()

            fun step(milliseconds: Int, description: String) {
                walkers.forEachIndexed { index, walker ->
                    val before = walker.position
                    walker.walk(milliseconds)
                    val room = roomAt(walker.position)
                    val isClear = room >= walker.radius - 0.25 && roomBeforeLake(walker.position) >= walker.radius * GROUND_SHARE - 0.25
                    assertTrue(isClear, "Seed $seed, $description: walker $index of ${walker.radius} has $room of room, and ${roomBeforeLake(walker.position)} before the lake, after going from $before to ${walker.position} on ${walker.navigator.path.points}")
                }
                kubriko.tickSource.tick(milliseconds)
            }

            repeat(600) { frame ->
                walkers.forEach { walker ->
                    when (random.nextInt(60)) {
                        0 -> walker.destination = world.place()
                        1 -> walker.destination += at(random.nextFloat() * 60 - 30, random.nextFloat() * 60 - 30)
                    }
                }
                if (random.nextInt(40) == 0) {
                    val door = walls.random(random)
                    val isInUse = walkers.any { world.distanceTo(door.collisionMask, it.position.x.raw.toDouble(), it.position.y.raw.toDouble()) < it.radius + 1 }
                    if (door.isNavigationObstacle || !isInUse) door.isNavigationObstacle = !door.isNavigationObstacle
                    // Nobody can know of it any earlier.
                    kubriko.tickSource.tick(0)
                }
                step(milliseconds = if (random.nextInt(50) == 0) 100 + random.nextInt(400) else listOf(8, 16, 33).random(random), "frame $frame")
            }
            // What nobody is inside of is in the way in the end.
            walls.forEach { wall -> wall.isNavigationObstacle = walkers.none { world.distanceTo(wall.collisionMask, it.position.x.raw.toDouble(), it.position.y.raw.toDouble()) < it.radius + 1 } }
            world.keepOnly(walls.filter { it.isNavigationObstacle }.map { it.collisionMask })
            kubriko.tickSource.tick(0)
            walkers.forEach { it.destination = world.place() }
            var framesLeft = 6_000
            do step(16, "going home") while (framesLeft-- > 0 && !walkers.all { it.navigator.hasArrived })
            val path = NavigationPath()
            walkers.forEachIndexed { index, walker ->
                assertTrue(walker.navigator.hasArrived, "Seed $seed: walker $index is still at ${walker.position} on its way to ${walker.destination}")
                PathFinder(world.grid, ground).findPath(walker.position, walker.destination, walker.radius.sceneUnit, path)
                if (path.reachesDestination) assertEquals(walker.destination, walker.position, "Seed $seed: walker $index")
            }
        }
    }

    private class SeededWalker(val navigator: Navigator, var position: SceneOffset, val radius: Float, private val speed: Float) {
        var destination = position

        fun walk(milliseconds: Int) {
            val step = speed * milliseconds / 1_000
            val next = navigator.update(position, destination, step.sceneUnit, milliseconds)
            val distance = distance(position, next)
            position = if (distance <= step) next else position + (next - position) * (step / distance)
        }
    }

    private companion object {

        /**
         * The share of its radius an actor keeps of the ground, which is only asked about every half radius of a line.
         */
        const val GROUND_SHARE = 0.968f
    }
}

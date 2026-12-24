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
import com.pandulapeter.kubriko.navigation.implementation.CellLayer
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.math.hypot
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Holds [PathFinder] to what has to be true of every way, in scenes nobody thought of.
 */
class PathFinderRandomTest {

    @Test
    fun whatIsKeptOfTheSceneNeverChangesAWay() = checkWhatIsKept(seeds = 0 until 20)

    @Test
    fun aSearchTakenInPartsFindsTheSameWay() = checkSearchesInParts(seeds = 0 until 40)

    @Test
    fun aWayIsClearAllAlong() = checkClearance(seeds = 0 until 60)

    @Test
    fun aWayIsClearThoughTheSceneChangedWhileItWasLookedFor() = checkChangesMeanwhile(seeds = 0 until 60)

    @Test
    fun aWayOutOfSomethingLeadsIntoNothingAgain() = checkEscapes(seeds = 0 until 60)

    @Test
    fun aWayStaysInItsArea() = checkAreas(seeds = 0 until 40)

    @Test
    fun aWalkerHardlyOutsideOfItsAreaMayWalkAround() = checkAreas(seeds = 318_956..318_956)

    @Test
    fun noInputBreaksASearch() = checkOddInput(seeds = 0 until 40)
}

private val RADII = listOf(3f, 8f, 12f, 20f, 20.5f, 33f, 47f, 60f, 75f, 90f, 110f)

/**
 * Compares a finder that lived through many changes with one that never saw the scene before.
 */
internal fun checkWhatIsKept(seeds: IntRange) = seeds.forEach { seed ->
    val random = Random(seed)
    val world = RandomWorld(random, maskCount = 30)
    val finder = PathFinder(world.grid)
    val path = NavigationPath()
    val expected = NavigationPath()
    repeat(40) { round ->
        repeat(random.nextInt(3)) { world.change(finder::invalidate) }
        val walker = world.masks.random(random).takeIf { random.nextInt(3) == 0 }
        val from = walker?.position ?: world.place()
        val to = world.place()
        val radius = RADII.random(random).sceneUnit

        val isFound = finder.findPath(from, to, radius, path, walker)

        assertEquals(PathFinder(world.grid).findPath(from, to, radius, expected, walker), isFound, "Seed $seed, round $round")
        assertSameWay(expected, path, "Seed $seed, round $round")
    }
}

internal fun checkSearchesInParts(seeds: IntRange) = seeds.forEach { seed ->
    val random = Random(seed)
    val world = RandomWorld(random, maskCount = 45)
    val finder = PathFinder(world.grid)
    val path = NavigationPath()
    val expected = NavigationPath()
    repeat(10) { round ->
        val from = world.place()
        val to = world.place()
        val radius = RADII.random(random).sceneUnit
        PathFinder(world.grid).findPath(from, to, radius, expected)

        var isOver = finder.startSearch(from, to, radius, path)
        while (!isOver) {
            assertEquals(0, path.count, "Seed $seed, round $round has a way before its search is over")
            finder.isFree(world.place(), RADII.random(random).sceneUnit, world.masks.random(random))
            finder.isLineFree(world.place(), world.place(), RADII.random(random).sceneUnit, world.masks.random(random))
            isOver = finder.continueSearch(1 + random.nextInt(300))
        }

        assertSameWay(expected, path, "Seed $seed, round $round")
    }
}

/**
 * Checks ways from the first place on them where the walker fits: what is before leads it out of what it overlaps.
 */
internal fun checkClearance(seeds: IntRange) {
    var checkedCount = 0
    seeds.forEach { seed ->
        val random = Random(seed)
        val world = RandomWorld(random, maskCount = 10 + random.nextInt(40))
        val finder = PathFinder(world.grid)
        val path = NavigationPath()
        repeat(10) { round ->
            val radius = RADII.random(random)
            finder.findPath(world.place(), world.place(), radius.sceneUnit, path)
            val leastRoom = radius - (radius * 0.05f).coerceAtMost(0.1f)
            val fitting = path.points.dropWhile { world.roomAt(it.x.raw, it.y.raw) < leastRoom }
            if (fitting.size > 1) checkedCount++
            fitting.alongWay(step = 1f) { x, y ->
                val room = world.roomAt(x, y)
                assertTrue(room >= leastRoom - 0.02f, "Seed $seed, round $round: one of $radius has $room of room at $x, $y")
            }
        }
    }
    assertTrue(checkedCount > seeds.count() * 4, "Only $checkedCount ways were checked")
}

/**
 * Checks that a walker that starts inside of something gets out, and isn't led into anything again once it did.
 */
internal fun checkEscapes(seeds: IntRange) = seeds.forEach { seed ->
    val random = Random(seed)
    val world = RandomWorld(random, maskCount = 60)
    val finder = PathFinder(world.grid)
    val path = NavigationPath()
    repeat(10) { round ->
        val from = world.masks.random(random).position
        val radius = RADII.random(random)
        val to = world.freePlace(radius) ?: world.place()
        finder.findPath(from, to, radius.sceneUnit, path)
        path.points.dropWhile { world.roomAt(it.x.raw, it.y.raw) < radius }.alongWay(step = 1f) { x, y ->
            val room = world.roomAt(x, y)
            assertTrue(room >= radius - 0.12f, "Seed $seed, round $round: one of $radius going from $from to $to got out and has only $room of room again at $x, $y")
        }
    }
}

internal fun checkAreas(seeds: IntRange) = seeds.forEach { seed ->
    val random = Random(seed)
    val world = RandomWorld(random, maskCount = 25)
    val finder = PathFinder(world.grid)
    val path = NavigationPath()
    repeat(20) { round ->
        val radius = RADII.random(random)
        val left = random.nextFloat() * 400
        val top = random.nextFloat() * 400
        val right = left + 2 * radius + random.nextFloat() * 500
        val bottom = top + 2 * radius + random.nextFloat() * 500
        finder.confineTo(at(left, top), at(right, bottom))
        finder.findPath(world.place(), world.place(), radius.sceneUnit, path)
        fun isInside(x: Float, y: Float, tolerance: Float) = x >= left + radius - tolerance && x <= right - radius + tolerance && y >= top + radius - tolerance && y <= bottom - radius + tolerance
        // One farther outside than this may walk anywhere until it gets in.
        val entered = path.points.dropWhile { !isInside(it.x.raw, it.y.raw, tolerance = CellLayer.toleranceOf(radius) * 0.99f) }
        entered.alongWay(step = 5f) { x, y ->
            assertTrue(isInside(x, y, tolerance = 0.12f), "Seed $seed, round $round: one of $radius leaves the area at $x, $y")
        }
    }
}

internal fun checkOddInput(seeds: IntRange) = seeds.forEach { seed ->
    val random = Random(seed)
    val world = RandomWorld(random, maskCount = 15)
    val finder = PathFinder(world.grid, ground = { if (random.nextInt(500) == 0) ODD_VALUES.random(random).sceneUnit else 1_000f.sceneUnit })
    val path = NavigationPath()
    fun coordinate() = if (random.nextInt(3) == 0) ODD_VALUES.random(random) else random.nextFloat() * 1_000
    fun place() = at(coordinate(), coordinate())
    repeat(20) {
        val radius = if (random.nextInt(4) == 0) 1e-3f else RADII.random(random)
        finder.findPath(place(), place(), radius.sceneUnit, path)
        assertTrue(path.points.all { it.x.raw.isFinite() && it.y.raw.isFinite() }, "Seed $seed leads to ${path.points}")
        finder.isFree(place(), radius.sceneUnit)
        finder.isLineFree(place(), place(), radius.sceneUnit)
        finder.invalidate(place(), place())
    }
}

private val ODD_VALUES = listOf(
    0f, -0f, 1e-30f, -1f, 1e6f, -1e8f, 1e12f, 1e20f, -3e38f, Float.MAX_VALUE, Float.MIN_VALUE, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY,
)

private fun assertSameWay(expected: NavigationPath, actual: NavigationPath, message: String) {
    assertEquals(expected.points, actual.points, message)
    assertEquals(expected.reachesDestination, actual.reachesDestination, message)
    assertEquals(expected.isComplete, actual.isComplete, message)
}

private fun List<SceneOffset>.alongWay(step: Float, check: (x: Float, y: Float) -> Unit) = zipWithNext { a, b ->
    val count = (hypot(b.x.raw - a.x.raw, b.y.raw - a.y.raw) / step).toInt() + 1
    for (index in 0..count) {
        val place = a + (b - a) * (index.toFloat() / count)
        check(place.x.raw, place.y.raw)
    }
}

/**
 * Changes the scene while a way is looked for, and expects it to be clear in the scene there is once it is found, but for the steps out
 * of what the walker overlaps.
 */
internal fun checkChangesMeanwhile(seeds: IntRange) = seeds.forEach { seed ->
    val random = Random(seed)
    val world = RandomWorld(random, maskCount = 30)
    val finder = PathFinder(world.grid)
    val path = NavigationPath()
    repeat(20) { round ->
        val radius = RADII.random(random)
        val from = world.freePlace(radius) ?: return@repeat
        var isOver = finder.startSearch(from, world.place(), radius.sceneUnit, path)
        while (!isOver) {
            if (random.nextInt(4) == 0) world.change(finder::invalidate)
            isOver = finder.continueSearch(maximumCellCount = 1 + random.nextInt(100))
        }
        val clear = path.points.dropWhile { world.roomAt(it.x.raw, it.y.raw) < radius - 0.1 }
        clear.zipWithNext().forEach { (start, end) ->
            repeat(21) { sample ->
                val place = start + (end - start) * (sample / 20f)
                val room = world.roomAt(place.x.raw, place.y.raw)
                assertTrue(room >= radius - 0.25, "Seed $seed, round $round: $room of room for $radius at $place between $start and $end")
            }
        }
    }
}

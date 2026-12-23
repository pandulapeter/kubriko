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

import com.pandulapeter.kubriko.collision.mask.CollisionMask
import com.pandulapeter.kubriko.collision.mask.EllipseCollisionMask
import com.pandulapeter.kubriko.helpers.extensions.rad
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.navigation.implementation.MaskDistance
import com.pandulapeter.kubriko.navigation.implementation.distanceToSegment
import com.pandulapeter.kubriko.types.SceneSize
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PathFinderTest {
    private val path = NavigationPath()

    private fun find(vararg masks: CollisionMask, from: Pair<Float, Float>, to: Pair<Float, Float>, radius: Float = 20f, ground: NavigationGround? = null) =
        PathFinder(gridOf(*masks), ground).findPath(at(from.first, from.second), at(to.first, to.second), radius.sceneUnit, path)

    @Test
    fun openGroundIsWalkedStraight() {
        assertTrue(find(box(0f, 200f, 100f, 300f), from = 0f to 0f, to = 500f to 100f))

        assertEquals(listOf(at(0f, 0f), at(500f, 100f)), path.points)
        assertTrue(path.reachesDestination && path.isComplete)
    }

    @Test
    fun aWallIsWalkedAroundOnItsShorterSideWithoutTouchingIt() {
        val wall = box(200f, -300f, 220f, 100f)

        assertTrue(find(wall, from = 0f to 0f, to = 400f to 0f))

        assertEquals(at(400f, 0f), path.points.last())
        assertTrue(path.nearestTo(wall) >= 19.89f, "It comes as near as ${path.nearestTo(wall)}")
        assertTrue(path.points.maxOf { it.y.raw } >= 119f)
        // The shortest way bends around the two corners, 20 away from them.
        val shortest = 2 * hypot(200f, 120f)
        assertTrue(path.length < shortest * 1.05f, "${path.length} is long for $shortest")
    }

    @Test
    fun aGapJustWideEnoughIsWalkedThroughWhereverItIs() {
        val random = Random(1)
        repeat(300) {
            val middle = random.nextFloat() * 200 - 100
            val thickness = random.nextFloat() * 100 + 2
            val radius = random.nextFloat() * 30 + 5
            val isFound = find(
                box(200f, -3_000f, 200f + thickness, middle - radius * 1.03f),
                box(200f, middle + radius * 1.03f, 200f + thickness, 3_000f),
                from = 0f to 0f,
                to = 500f to 50f,
                radius = radius,
            )
            assertTrue(isFound && path.reachesDestination, "No way through a gap of $radius twice around $middle, $thickness thick")
        }
    }

    @Test
    fun aGapJustTooNarrowIsNot() {
        val random = Random(2)
        repeat(50) {
            val middle = random.nextFloat() * 200 - 100
            val thickness = random.nextFloat() * 100 + 2
            val radius = random.nextFloat() * 30 + 5
            // The walls end within the window, so the way around them is walked instead.
            find(
                box(200f, -12 * radius, 200f + thickness, middle - radius * 0.94f),
                box(200f, middle + radius * 0.94f, 200f + thickness, 12 * radius + 200),
                from = 0f to 0f,
                to = 500f to 50f,
                radius = radius,
            )
            val inTheGap = path.points.zipWithNext().any { (a, b) -> a.x.raw < 200f && b.x.raw > 200f && abs((a.y.raw + b.y.raw) / 2 - middle) < radius * 0.5f }
            assertFalse(inTheGap, "Walked through a gap too narrow for $radius: ${path.points}")
        }
    }

    @Test
    fun aGapAcrossTheCellsIsWalkedThrough() {
        val turned = 0.6f.rad
        val upper = box(-1_000f, -40f, 1_000f, 0f).apply {
            rotation = turned
            position = at(300f + kotlin.math.sin(0.6f) * 41.5f, 300f - kotlin.math.cos(0.6f) * 41.5f)
        }
        val lower = box(-1_000f, -40f, 1_000f, 0f).apply {
            rotation = turned
            position = at(300f - kotlin.math.sin(0.6f) * 41.5f, 300f + kotlin.math.cos(0.6f) * 41.5f)
        }
        val alongX = kotlin.math.cos(0.6f) * 1_100
        val alongY = kotlin.math.sin(0.6f) * 1_100

        assertTrue(find(upper, lower, box(0f, -500f, 60f, -400f), from = 300f - alongX to 300f - alongY, to = 300f + alongX to 300f + alongY))

        assertTrue(path.reachesDestination)
        assertTrue(minOf(path.nearestTo(upper), path.nearestTo(lower)) >= 19.89f)
    }

    @Test
    fun anEndNobodyFitsAtLeadsToTheNearestPlaceToIt() {
        val house = box(300f, -100f, 500f, 100f)

        assertTrue(find(house, from = 0f to 0f, to = 330f to 10f))

        assertFalse(path.reachesDestination)
        assertTrue(path.isComplete)
        assertTrue(distance(path.points.last(), at(280f, 10f)) < 10f, "${path.points}")
        assertTrue(path.nearestTo(house) in 19.89f..20.5f, "${path.nearestTo(house)}")
    }

    @Test
    fun anEndNoWayLeadsToLeadsToTheNearestPlaceThatCanBeReached() {
        val walls = arrayOf(box(300f, -200f, 320f, 200f), box(680f, -200f, 700f, 200f), box(300f, -200f, 700f, -180f), box(300f, 180f, 700f, 200f))

        assertTrue(find(*walls, from = 0f to 0f, to = 400f to 30f))

        assertFalse(path.reachesDestination)
        assertTrue(path.isComplete)
        assertTrue(distance(path.points.last(), at(280f, 30f)) < 15f, "${path.points}")
    }

    @Test
    fun aPlaceHardlyNearerThatTakesALongWayIsLeftOut() {
        val house = box(300f, -500f, 1_300f, 500f)

        find(house, from = 0f to 0f, to = 810f to 0f)
        assertTrue(path.isComplete && !path.reachesDestination)
        assertEquals(280f, path.points.last().x.raw, 0.2f)

        find(house, from = 0f to 0f, to = 1_250f to 0f)
        assertEquals(1_320f, path.points.last().x.raw, 0.2f)
    }

    @Test
    fun aWalkerInsideTheSameThingAsItsDestinationIsLedOutOfIt() {
        find(box(300f, -100f, 500f, 100f), from = 310f to 0f, to = 400f to 0f)

        assertTrue(path.isComplete && !path.reachesDestination)
        assertEquals(280f, path.points.last().x.raw, 0.2f)
    }

    @Test
    fun theWayOutOfSomethingLeadsAroundWhatStandsRightBeforeIt() {
        val house = box(0f, 0f, 160f, 120f)
        val fence = box(-50f, -12f, 210f, -4f)

        assertTrue(find(house, fence, from = 30f to 40f, to = 30f to -200f, radius = 10f))

        assertTrue(path.nearestTo(fence) > 0f, "It goes along ${path.points}")
    }

    @Test
    fun oneThatIsWalledInWhereItStandsGetsOutThroughTheWalls() {
        val walls = arrayOf(box(-20f, -20f, 120f, 10f), box(-20f, 90f, 120f, 120f), box(-20f, -20f, 10f, 120f), box(90f, -20f, 120f, 120f))

        assertTrue(find(box(0f, 0f, 100f, 100f), *walls, from = 40f to 50f, to = 400f to 50f, radius = 10f))
    }

    @Test
    fun aPlaceInsideSomethingIsLookedForNoFartherThanItIsWorth() {
        var askedCount = 0
        val ground = NavigationGround {
            askedCount++
            Float.POSITIVE_INFINITY.sceneUnit
        }

        find(box(300f, -100f, 500f, 100f), from = 0f to 0f, to = 400f to 0f, ground = ground)

        assertTrue(askedCount < 4_000, "The ground was asked about $askedCount places")
    }

    @Test
    fun aSearchTakenInPartsFindsTheSameWay() {
        val room = arrayOf(box(300f, -100f, 500f, -80f), box(300f, 80f, 500f, 100f), box(300f, -100f, 320f, 100f), box(480f, -100f, 500f, 100f))
        listOf(at(400f, 0f), at(600f, 0f)).forEach { destination ->
            val finder = PathFinder(gridOf(*room))
            val whole = NavigationPath()
            finder.findPath(at(0f, 0f), destination, 20f.sceneUnit, whole)
            val path = NavigationPath()
            var callCount = 1

            assertFalse(finder.startSearch(at(0f, 0f), destination, 20f.sceneUnit, path))
            while (!finder.continueSearch(maximumCellCount = 10)) {
                assertEquals(0, path.count)
                assertTrue(finder.isFree(at(0f, 0f), 20f.sceneUnit))
                callCount++
            }

            assertTrue(callCount > 3)
            assertEquals(whole.points, path.points)
            assertEquals(whole.reachesDestination, path.reachesDestination)
            assertTrue(finder.continueSearch(maximumCellCount = 10))
        }
    }

    @Test
    fun aSearchKeepsWithinItsArea() {
        // The way around its upper end is the shorter one, and leads out of the area.
        val finder = PathFinder(gridOf(box(200f, -100f, 220f, 300f)))
        finder.confineTo(at(-50f, -110f), at(500f, 500f))

        assertTrue(finder.findPath(at(0f, 0f), at(400f, 0f), 20f.sceneUnit, path))
        assertTrue(path.reachesDestination)
        assertTrue(path.points.minOf { it.y.raw } >= -90f)
        assertTrue(path.points.maxOf { it.y.raw } >= 319f)

        finder.confineTo(at(-50f, -110f), at(500f, 310f))
        assertTrue(finder.findPath(at(0f, 0f), at(400f, 0f), 20f.sceneUnit, path))
        assertTrue(path.isComplete && !path.reachesDestination)
        assertEquals(180f, path.points.last().x.raw, 0.2f)

        finder.confineTo(at(-50f, -500f), at(500f, 500f))
        assertTrue(finder.findPath(at(0f, 0f), at(400f, 0f), 20f.sceneUnit, path))
        assertTrue(path.reachesDestination)
        assertTrue(path.points.minOf { it.y.raw } <= -119f)
        assertFailsWith<IllegalArgumentException> { finder.confineTo(at(0f, 0f), at(-1f, 1f)) }
    }

    @Test
    fun aSearchThatIsGivenUpLeavesItsPathEmpty() {
        val finder = PathFinder(gridOf(box(200f, -300f, 220f, 100f)))
        val first = NavigationPath()
        val second = NavigationPath()
        finder.startSearch(at(0f, 0f), at(400f, 0f), 20f.sceneUnit, first)
        finder.continueSearch(maximumCellCount = 5)

        assertTrue(finder.startSearch(at(0f, 0f), at(100f, 0f), 20f.sceneUnit, second))

        assertTrue(finder.continueSearch(maximumCellCount = 5))
        assertEquals(0, first.count)
        assertEquals(2, second.count)
        finder.startSearch(at(0f, 0f), at(400f, 0f), 20f.sceneUnit, first)
        finder.cancelSearch()
        assertTrue(finder.continueSearch(maximumCellCount = 5))
        assertEquals(0, first.count)
        assertFailsWith<IllegalArgumentException> { finder.continueSearch(maximumCellCount = 0) }
    }

    @Test
    fun oneShutInGoesAsNearAsItGets() {
        val walls = arrayOf(box(-100f, -100f, 100f, -80f), box(-100f, 80f, 100f, 100f), box(-100f, -100f, -80f, 100f), box(80f, -100f, 100f, 100f))

        assertTrue(find(*walls, from = 0f to 0f, to = 400f to 0f))

        assertTrue(path.isComplete)
        assertTrue(distance(path.points.last(), at(60f, 0f)) < 5f, "${path.points}")
    }

    @Test
    fun oneThatOverlapsSomethingWalksOutOfIt() {
        val stone = circle(0f, 0f, 60f)
        listOf(0f to 0f, 30f to 5f, 65f to 0f).forEach { from ->
            assertTrue(find(stone, from = from, to = -300f to 0f), "From $from")
            assertTrue(path.reachesDestination)
        }
    }

    @Test
    fun aFarEndIsWalkedToInStages() {
        val finder = PathFinder(gridOf(box(300f, -200f, 320f, 200f), box(9_000f, -200f, 9_020f, 200f)))
        var position = at(0f, 0f)
        var stages = 0
        do {
            assertTrue(finder.findPath(position, at(12_000f, 0f), 20f.sceneUnit, path))
            assertTrue(path.isComplete == path.reachesDestination)
            position = path.points.last()
            stages++
        } while (!path.isComplete && stages < 20)

        assertEquals(at(12_000f, 0f), position)
        assertTrue(stages in 2..8, "It took $stages")
    }

    @Test
    fun aFarEndBehindAWideWallIsNotWalkedAwayFrom() {
        assertTrue(find(box(100f, -1_000f, 120f, 1_000f), from = 0f to 0f, to = 6_000f to 0f))

        assertTrue(path.points.minOf { it.x.raw } >= -1f, "${path.points}")
        assertTrue(path.points.last().x.raw > 1_000f, "${path.points}")
    }

    @Test
    fun aFarEndBehindAWallWiderThanASearchIsWalkedTowardsItsEdge() {
        assertTrue(find(box(100f, -5_000f, 120f, 5_000f), from = 0f to 0f, to = 6_000f to 0f))

        assertFalse(path.isComplete)
        assertTrue(path.length > 300f, "${path.points}")
    }

    @Test
    fun theGroundIsWalkedAround() {
        // A lake with a bridge over it.
        val lake = NavigationGround { place ->
            val outside = maxOf(200f - place.x.raw, place.x.raw - 400f)
            val onBridge = 30f - abs(place.y.raw - 300f)
            maxOf(outside, onBridge).sceneUnit
        }

        assertTrue(find(from = 0f to 0f, to = 600f to 0f, ground = lake))

        assertTrue(path.reachesDestination)
        val crossing = path.points.zipWithNext().first { (a, b) -> a.x.raw < 300f && b.x.raw >= 300f }
        assertTrue(abs(crossing.first.y.raw - 300f) < 10.5f && abs(crossing.second.y.raw - 300f) < 10.5f, "${path.points}")
    }

    @Test
    fun aBridgeJustWideEnoughIsWalkedOverWhereverItIs() {
        val random = Random(4)
        repeat(200) {
            val middle = random.nextFloat() * 200 - 100
            val slope = random.nextFloat() - 0.5f
            val lake = lakeWithBridge(middle, slope, halfWidth = 20 * 1.03f)

            find(from = 0f to 0f, to = 600f to 50f, ground = lake)

            assertTrue(path.reachesDestination, "No way over a bridge around $middle with a slope of $slope")
            // The ground is asked about every half radius of a line, so a corner of it may be nearer by 3% between two of them.
            path.points.zipWithNext().forEach { (a, b) ->
                for (step in 0..100) assertTrue(lake.roomAt(a + (b - a) * (step / 100f)).raw >= 19.2f, "${path.points}")
            }
        }
    }

    /**
     * A lake between 200 and 400 with a bridge that goes through (300, [middle]).
     */
    private fun lakeWithBridge(middle: Float, slope: Float, halfWidth: Float) = NavigationGround { place ->
        val x = place.x.raw
        val y = place.y.raw
        val halfHeight = halfWidth * hypot(1f, slope)
        val nearest = listOf(-halfHeight to -5_000f, halfHeight to 5_000f).minOf { (edge, shore) ->
            val left = middle - 100 * slope + edge
            val right = middle + 100 * slope + edge
            minOf(
                distanceToSegment(x, y, 200f, left, 400f, right),
                distanceToSegment(x, y, 200f, left, 200f, shore),
                distanceToSegment(x, y, 400f, right, 400f, shore),
            )
        }
        val isInLake = x in 200f..400f && abs(y - middle - (x - 300f) * slope) > halfHeight
        (if (isInLake) -nearest else nearest).sceneUnit
    }

    @Test
    fun aPassageBetweenTheGroundAndAWallIsWalkedThrough() {
        val shore = NavigationGround { place -> (if (place.x.raw in 180f..420f) place.y.raw - 12f else Float.POSITIVE_INFINITY).sceneUnit }

        assertTrue(find(box(200f, 53.5f, 400f, 5_000f), from = 0f to 40f, to = 600f to 200f, ground = shore))

        assertTrue(path.reachesDestination)
    }

    @Test
    fun aGroundThatOnlyKnowsYesAndNoIsWalkedAround() {
        val lake = NavigationGround { place -> (if (place.x.raw in 200f..260f && place.y.raw < 100f) 0f else Float.POSITIVE_INFINITY).sceneUnit }

        assertTrue(find(from = 0f to 0f, to = 500f to 0f, ground = lake))

        assertTrue(path.reachesDestination)
        assertTrue(path.points.maxOf { it.y.raw } >= 90f, "${path.points}")
    }

    @Test
    fun whatIsKnownIsKeptUntilItIsSaidToHaveChanged() {
        val wall = box(200f, -300f, 220f, 100f)
        val grid = gridOf(wall)
        val finder = PathFinder(grid)
        val search = { finder.findPath(at(0f, 0f), at(400f, 0f), 20f.sceneUnit, path) }
        search()
        val around = path.points

        wall.position = at(210f, 100f)
        grid.rebuild()
        finder.invalidate(at(200f, -300f), at(220f, 300f))
        search()

        assertTrue(path.points.minOf { it.y.raw } <= -119f, "${path.points} after $around")
    }

    @Test
    fun aWalkersOwnMaskIsNotInItsWay() {
        val own = circle(0f, 0f, 20f)
        val finder = PathFinder(gridOf(own, box(200f, -300f, 220f, 100f)))

        assertTrue(finder.findPath(at(0f, 0f), at(400f, 0f), 20f.sceneUnit, path, walker = own))
        assertTrue(path.reachesDestination)
        // Another one still walks around it.
        assertTrue(finder.findPath(at(-100f, 0f), at(100f, 0f), 20f.sceneUnit, path))
        assertTrue(path.nearestTo(own) >= 19.89f)
        assertFalse(finder.isFree(at(10f, 0f), 20f.sceneUnit))
        assertTrue(finder.isFree(at(10f, 0f), 20f.sceneUnit, walker = own))
    }

    @Test
    fun placesThatAreNowhereHaveNoWay() {
        assertFalse(find(from = Float.NaN to 0f, to = 1f to 1f))
        assertFalse(find(from = 0f to 0f, to = Float.POSITIVE_INFINITY to 1f))
        assertFalse(find(circle(0f, 0f, 1f), from = 1e30f to 0f, to = 0f to 0f))
        assertEquals(0, path.count)
        assertTrue(find(box(50f, -10f, 60f, 10f), from = 0f to 0f, to = 1e30f to 0f))
        assertFailsWith<IllegalArgumentException> { find(from = 0f to 0f, to = 1f to 1f, radius = 0f) }
        assertFailsWith<IndexOutOfBoundsException> { NavigationPath().pointAt(0) }
    }

    /**
     * Compares with a flood over places much nearer to each other than the search's cells: what one with a little more room
     * reaches there is found, and nothing found comes too near to anything.
     */
    @Test
    fun inAnyMazeAWayIsFoundWhereThereIsOneAndIsClear() {
        val random = Random(3)
        val measure = MaskDistance()
        var reachedCount = 0
        repeat(80) { round ->
            val masks = Array<CollisionMask>(35) {
                val x = random.nextFloat() * 1_000
                val y = random.nextFloat() * 1_000
                val size = SceneSize((random.nextFloat() * 200 + 10).sceneUnit, (random.nextFloat() * 200 + 10).sceneUnit)
                when (it % 3) {
                    0 -> circle(x, y, random.nextFloat() * 80 + 5)
                    1 -> EllipseCollisionMask(at(x, y), size).apply { rotation = (random.nextFloat() * 6).rad }
                    else -> box(x, y, x + size.width.raw, y + size.height.raw).apply { rotation = (random.nextFloat() * 6).rad }
                }
            } + arrayOf(box(-60f, -60f, 1_060f, -50f), box(-60f, 1_050f, 1_060f, 1_060f), box(-60f, -60f, -50f, 1_060f), box(1_050f, -60f, 1_060f, 1_060f))
            fun roomAt(x: Float, y: Float) = masks.minOf { mask ->
                measure.measure(mask, x, y)
                measure.distance
            }
            val free = Array(COUNT) { row -> BooleanArray(COUNT) { column -> roomAt(column * STEP, row * STEP) >= 20f * 1.08f } }
            val places = (0 until COUNT * COUNT).filter { free[it / COUNT][it % COUNT] }
            if (places.isEmpty()) return@repeat
            val start = places.random(random)
            val end = places.random(random)
            val isReached = flood(free, start)[end]

            find(*masks, from = start % COUNT * STEP to start / COUNT * STEP, to = end % COUNT * STEP to end / COUNT * STEP)

            if (isReached) {
                reachedCount++
                assertTrue(path.reachesDestination, "No way in maze $round")
            }
            assertTrue(path.isComplete)
            if (path.count > 1) masks.forEach { assertTrue(path.nearestTo(it) >= 19.85f, "Maze $round comes as near as ${path.nearestTo(it)}") }
        }
        assertTrue(reachedCount > 25, "Only $reachedCount mazes had a way")
    }

    private fun flood(free: Array<BooleanArray>, start: Int): BooleanArray {
        val reached = BooleanArray(COUNT * COUNT)
        val left = ArrayDeque(listOf(start))
        reached[start] = true
        while (left.isNotEmpty()) {
            val place = left.removeFirst()
            for ((x, y) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                val column = place % COUNT + x
                val row = place / COUNT + y
                if (column !in 0 until COUNT || row !in 0 until COUNT || !free[row][column] || reached[row * COUNT + column]) continue
                reached[row * COUNT + column] = true
                left.add(row * COUNT + column)
            }
        }
        return reached
    }

    private companion object {
        const val STEP = 5f
        const val COUNT = 201
    }
}

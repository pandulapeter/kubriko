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
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavigatorTest {

    @Test
    fun itWalksAroundAWallAndArrives() = scene {
        val wall = box(200f, -300f, 220f, 100f)
        val walker = Walker(manager, at(0f, 0f), at(400f, 0f), walls = listOf(wall))
        add(Wall(wall), walker)

        assertTrue(tickUntil(4_000) { walker.navigator.hasArrived }, "It is at ${walker.position}")
        assertEquals(at(400f, 0f), walker.position)
        assertEquals(at(400f, 0f), walker.navigator.end)
    }

    @Test
    fun itFindsAWayAroundThatOnlyASearchFromNearerSees() = scene {
        // A long pocket around the destination, whose open end is farther behind it than a search from the start looks.
        val walls = listOf(box(900f, -80f, 920f, 80f), box(900f, -80f, 1700f, -60f), box(900f, 60f, 1700f, 80f))
        val walker = Walker(manager, at(0f, 0f), at(1000f, 0f), radius = 10f, walls = walls)
        add(walker, *walls.map { Wall(it) }.toTypedArray())

        assertTrue(tickUntil(30_000) { walker.navigator.hasArrived }, "It is at ${walker.position}")

        assertTrue(distance(walker.position, at(1000f, 0f)) < 0.2f, "It is at ${walker.position}")
    }

    @Test
    fun itArrivesOutsideOfWhatHasNoWayInThoughTheSearchIsNotOverEverywhere() = scene {
        val walls = listOf(box(900f, -80f, 920f, 80f), box(900f, -80f, 1200f, -60f), box(900f, 60f, 1200f, 80f), box(1180f, -80f, 1200f, 80f))
        val walker = Walker(manager, at(0f, 0f), at(1000f, 0f), radius = 10f, walls = walls)
        add(walker, *walls.map { Wall(it) }.toTypedArray())

        assertTrue(tickUntil(30_000) { walker.navigator.hasArrived }, "It is at ${walker.position}")

        assertEquals(walker.position, walker.navigator.end)
    }

    @Test
    fun oneThatRestsWithinItsArrivalDistanceOfADeadEndHasArrived() = scene {
        val walls = listOf(box(900f, -80f, 920f, 80f), box(900f, -80f, 1200f, -60f), box(900f, 60f, 1200f, 80f), box(1180f, -80f, 1200f, 80f))
        add(*walls.map { Wall(it) }.toTypedArray())
        val navigator = manager.newNavigator(10f.sceneUnit, arrivalDistance = 10f.sceneUnit)

        val hasArrived = tickUntil(5_000) {
            navigator.update(at(883f, 0f), at(940f, 0f), 3f.sceneUnit, 16)
            navigator.hasArrived
        }

        assertTrue(hasArrived, "It is still looking for a way to ${navigator.end}")
    }

    @Test
    fun oneHeldStillBeforeADeadEndStopsLookingForAWayOn() = scene {
        val walls = listOf(box(900f, -80f, 920f, 80f), box(900f, -80f, 1200f, -60f), box(900f, 60f, 1200f, 80f), box(1180f, -80f, 1200f, 80f))
        add(*walls.map { Wall(it) }.toTypedArray())
        val navigator = manager.newNavigator(10f.sceneUnit)
        fun stand(milliseconds: Int) = tickUntil(milliseconds) {
            navigator.update(at(875f, 0f), at(940f, 0f), 0f.sceneUnit, 16)
            false
        }
        stand(5_000)
        val revision = navigator.path.revision

        stand(5_000)

        assertEquals(revision, navigator.path.revision)
    }

    @Test
    fun aBoxGetsItsCornersAroundThoseOfAWall() = scene {
        // Two walls to go around on opposite sides, then a door barely wider than it.
        val walls = listOf(box(200f, -300f, 220f, 100f), box(320f, -100f, 340f, 300f), box(450f, -300f, 470f, -22f), box(450f, 22f, 470f, 300f))
        val walker = Walker(manager, at(0f, 0f), at(600f, 0f), walls = walls, collisionMask = box(-20f, -20f, 20f, 20f), reach = 28.3f)
        add(walker, *walls.map { Wall(it) }.toTypedArray())

        // Being held up at any of the corners takes longer.
        assertTrue(tickUntil(5_500) { walker.navigator.hasArrived }, "It is at ${walker.position}")
        assertEquals(at(600f, 0f), walker.position)
    }

    @Test
    fun itKeepsWithinItsArea() = scene {
        // The way under the wall is the shorter one, but leaves the area.
        val wall = box(200f, -300f, 220f, 100f)
        val walker = Walker(manager, at(0f, 0f), at(400f, 0f), walls = listOf(wall))
        walker.navigator.confineTo(at(-100f, -400f), at(500f, 130f))
        add(Wall(wall), walker)
        var lowest = 0f

        assertTrue(tickUntil(6_000) { walker.navigator.hasArrived.also { lowest = maxOf(lowest, walker.position.y.raw) } }, "It is at ${walker.position}")

        assertEquals(at(400f, 0f), walker.position)
        assertTrue(lowest <= 110.1f, "It went down to $lowest")
    }

    @Test
    fun itGoesAlongTheEdgeOfItsAreaWhereItJustFits() = scene {
        listOf(140.2f to true, 139.5f to false).forEach { (edge, fits) ->
            val wall = box(200f, -300f, 220f, 100f)
            val walker = Walker(manager, at(0f, 0f), at(400f, 0f), walls = listOf(wall))
            walker.navigator.confineTo(at(-100f, -300f), at(500f, edge))
            val obstacle = Wall(wall)
            add(obstacle, walker)

            assertTrue(tickUntil(8_000) { walker.navigator.hasArrived }, "It is at ${walker.position}")

            assertEquals(fits, walker.position == at(400f, 0f), "With the edge at $edge, it is at ${walker.position}")
            remove(obstacle, walker)
        }
    }

    @Test
    fun itEndsAtTheEdgeOfItsAreaNearestToADestinationOutside() = scene {
        val walker = Walker(manager, at(0f, 0f), at(400f, 50f))
        walker.navigator.confineTo(at(-100f, -100f), at(200f, 100f))
        add(walker)

        assertTrue(tickUntil(4_000) { walker.navigator.hasArrived }, "It is at ${walker.position}")

        assertTrue(distance(walker.position, at(180f, 50f)) < 0.2f, "It is at ${walker.position}")
        assertTrue(distance(walker.navigator.end, at(180f, 50f)) < 0.2f, "It ends at ${walker.navigator.end}")
    }

    @Test
    fun itFollowsAnAreaThatMovesOnEveryFrame() = scene {
        val wall = box(200f, -300f, 220f, 100f)
        val walker = Walker(manager, at(0f, 0f), at(400f, 0f), walls = listOf(wall))
        add(Wall(wall), walker)
        var left = -400f

        val hasArrived = tickUntil(6_000) {
            left += 1f
            walker.navigator.confineTo(at(left, -400f), at(left + 900f, 400f))
            walker.navigator.hasArrived
        }

        assertTrue(hasArrived, "It is at ${walker.position}")
        assertEquals(at(400f, 0f), walker.position)
    }

    @Test
    fun itGoesOnOnceItsAreaGrows() = scene {
        val walker = Walker(manager, at(0f, 0f), at(400f, 0f))
        walker.navigator.confineTo(at(-100f, -100f), at(200f, 100f))
        add(walker)
        tickUntil(4_000) { walker.navigator.hasArrived }

        walker.navigator.confineTo(at(-100f, -100f), at(500f, 100f))

        assertTrue(tickUntil(4_000) { distance(walker.position, at(400f, 0f)) < 0.1f }, "It is at ${walker.position}")
        assertFailsWith<IllegalArgumentException> { walker.navigator.confineTo(at(0f, 0f), at(-1f, 0f)) }
    }

    @Test
    fun oneOutsideItsAreaGoesIn() = scene {
        val wall = box(100f, -100f, 120f, 60f)
        val walker = Walker(manager, at(-300f, 0f), at(300f, 0f), walls = listOf(wall))
        walker.navigator.confineTo(at(0f, -100f), at(400f, 200f))
        add(Wall(wall), walker)

        assertTrue(tickUntil(6_000) { walker.navigator.hasArrived }, "It is at ${walker.position}")

        assertEquals(at(300f, 0f), walker.position)
    }

    @Test
    fun oneOutsideItsAreaGoesAroundWhatStandsBeforeIt() = scene {
        val wall = box(-200f, -100f, -180f, 100f)
        val walker = Walker(manager, at(-300f, 0f), at(300f, 0f), walls = listOf(wall))
        walker.navigator.confineTo(at(0f, -200f), at(400f, 200f))
        add(Wall(wall), walker)

        assertTrue(tickUntil(8_000) { walker.navigator.hasArrived }, "It is at ${walker.position}")

        assertEquals(at(300f, 0f), walker.position)
    }

    @Test
    fun oneALittleOutsideItsAreaDoesNotGoAroundThroughTheOutside() = scene {
        val wall = box(100f, 0f, 120f, 100f)
        val walker = Walker(manager, at(0f, 15f), at(200f, 30f), walls = listOf(wall))
        walker.navigator.confineTo(at(-200f, 0f), at(400f, 400f))
        add(Wall(wall), walker)

        assertTrue(tickUntil(8_000) { assertTrue(walker.position.y.raw >= 14f, "It is at ${walker.position}"); walker.navigator.hasArrived })

        assertEquals(at(200f, 30f), walker.position)
    }

    @Test
    fun oneALittleOutsideItsAreaGoesAroundWhatStandsRightBeforeIt() = scene {
        val wall = box(-90f, 36f, 90f, 60f)
        val walker = Walker(manager, at(0f, 15f), at(0f, 300f), walls = listOf(wall))
        walker.navigator.confineTo(at(-400f, 0f), at(400f, 400f))
        add(Wall(wall), walker)

        assertTrue(tickUntil(8_000) { walker.navigator.hasArrived }, "It is at ${walker.position}")

        assertEquals(at(0f, 300f), walker.position)
    }

    @Test
    fun oneThatGotIntoItsAreaDoesNotLeaveItForAPassage() = scene {
        val wall = box(199.5f, 38f, 200.5f, 2_500f)
        val wallOutside = box(50f, -2_500f, 60f, 0f)
        val walker = Walker(manager, at(-100f, 100f), at(300f, 100f), walls = listOf(wall, wallOutside))
        walker.navigator.confineTo(at(0f, 0f), at(600f, 400f))
        add(Wall(wall), Wall(wallOutside), walker)

        assertTrue(tickUntil(8_000) { walker.navigator.hasArrived }, "It is at ${walker.position}")

        assertTrue(walker.position.x.raw in 100f..200f, "It is at ${walker.position}")
    }

    @Test
    fun oneHeldUpOutsideAnAreaThatKeepsChangingArrives() = scene {
        val wall = box(-230f, -100f, -210f, 100f)
        val unseen = box(-400f, -150f, 400f, -130f)
        val unseenBelow = box(-400f, 130f, 400f, 150f)
        val walker = Walker(manager, at(-300f, 0f), at(300f, 0f), walls = listOf(wall, unseen, unseenBelow))
        walker.navigator.confineTo(at(0f, -200f), at(400f, 200f))
        add(Wall(wall), walker)
        var frame = 0

        val hasArrived = tickUntil(12_000) {
            walker.navigator.confineTo(at(frame++ % 7 * 0.1f, -200f), at(400f, 200f))
            walker.navigator.hasArrived
        }

        assertTrue(hasArrived, "It is at ${walker.position}")
    }

    @Test
    fun oneThatGaveUpGoesIntoAnAreaThatMovedAwayFromIt() = scene {
        // Only the game's own collisions know of the wall, until it is gone.
        val walls = mutableListOf<CollisionMask>(box(100f, -400f, 120f, 400f))
        val walker = Walker(manager, at(0f, 0f), at(400f, 0f), walls = walls)
        walker.navigator.confineTo(at(-200f, -200f), at(600f, 200f))
        add(walker)
        assertTrue(tickUntil(5_000) { walker.navigator.hasArrived })
        walls.clear()

        walker.navigator.confineTo(at(200f, -200f), at(600f, 200f))

        assertTrue(tickUntil(5_000) { walker.position == at(400f, 0f) }, "It is at ${walker.position}")
    }

    @Test
    fun oneALittleOutsideItsAreaGoesAroundAPocketAtItsEdge() = scene {
        val walls = listOf(box(-60f, 0f, -50f, 200f), box(50f, 0f, 60f, 200f), box(-60f, 200f, 60f, 210f))
        val walker = Walker(manager, at(0f, 15f), at(0f, 300f), walls = walls)
        walker.navigator.confineTo(at(-400f, 0f), at(400f, 400f))
        add(walker, *walls.map { Wall(it) }.toTypedArray())

        assertTrue(tickUntil(8_000) { walker.navigator.hasArrived }, "It is at ${walker.position}")

        assertEquals(at(0f, 300f), walker.position)
    }

    @Test
    fun oneOnTheEdgeOfItsAreaDoesNotLeaveItForAPocket() = scene {
        val walls = listOf(box(-60f, 0f, -50f, 200f), box(50f, 0f, 60f, 200f), box(-60f, 200f, 60f, 210f))
        val walker = Walker(manager, at(0f, 19.95f), at(0f, 300f), walls = walls)
        walker.navigator.confineTo(at(-400f, 0f), at(400f, 400f))
        add(walker, *walls.map { Wall(it) }.toTypedArray())

        assertTrue(tickUntil(8_000) { walker.navigator.hasArrived }, "It is at ${walker.position}")

        assertTrue(walker.position.y.raw in 100f..181f, "It is at ${walker.position}")
    }

    @Test
    fun itDoesNotFollowADestinationOutOfItsArea() = scene {
        val walker = Walker(manager, at(0f, 0f), at(175f, 0f))
        walker.navigator.confineTo(at(-100f, -100f), at(200f, 100f))
        add(walker)
        assertTrue(tickUntil(4_000) { walker.navigator.hasArrived })

        walker.destination = at(190f, 0f)
        tick(1_000)

        assertEquals(180f, walker.position.x.raw, 0.2f)
        assertTrue(walker.navigator.hasArrived)
        assertEquals(180f, walker.navigator.end.x.raw, 0.2f)
    }

    /**
     * With these bounds, rounding puts the lowest place for its center after the highest one.
     */
    @Test
    fun itsAreaMayBeJustAsWideAsItIs() = scene {
        val walker = Walker(manager, at(0f, 0f), at(300f, 0f), radius = 22.2f)
        walker.navigator.confineTo(at(-1_000f, 25.6f), at(1_000f, 70f))
        add(walker)

        assertTrue(tickUntil(4_000) { walker.navigator.hasArrived }, "It is at ${walker.position}")

        assertEquals(47.8f, walker.position.y.raw, 0.2f)
    }

    @Test
    fun oneThatShrinksFitsThroughAGapItDidNotBefore() = scene {
        val walls = arrayOf(Wall(box(200f, -2_500f, 220f, -15f)), Wall(box(200f, 15f, 220f, 2_500f)), Wall(box(-300f, -2_500f, 220f, -2_480f)), Wall(box(-300f, 2_480f, 220f, 2_500f)), Wall(box(-300f, -2_500f, -280f, 2_500f)))
        val walker = Walker(manager, at(0f, 0f), at(400f, 0f))
        add(walker, *walls)
        assertTrue(tickUntil(6_000) { walker.navigator.hasArrived })
        assertTrue(walker.position.x.raw < 200f)

        walker.navigator.resize(14f.sceneUnit)

        assertTrue(tickUntil(4_000) { distance(walker.position, at(400f, 0f)) < 0.1f }, "It is at ${walker.position}")
        assertFailsWith<IllegalArgumentException> { walker.navigator.resize(14f.sceneUnit, reach = 13f.sceneUnit) }
    }

    @Test
    fun itWaitsAtTheNearestPlaceUntilADoorOpens() = scene {
        val door = Wall(box(300f, -30f, 320f, 30f))
        val walls = roomAround(door)
        val walker = Walker(manager, at(0f, 0f), at(400f, 0f))
        add(door, walker, *walls)

        assertTrue(tickUntil(8_000) { walker.navigator.hasArrived }, "It is at ${walker.position}")
        assertTrue(walker.position.x.raw in 270f..281f, "It waits at ${walker.position}")
        assertEquals(walker.position.x.raw, walker.navigator.end.x.raw, 0.2f)

        door.isNavigationObstacle = false
        assertTrue(tickUntil(4_000) { distance(walker.position, at(400f, 0f)) < 0.1f }, "It is at ${walker.position}")
        tick()
        assertTrue(walker.navigator.hasArrived)
    }

    @Test
    fun itTurnsBackFromADoorThatCloses() = scene {
        val door = Wall(box(300f, -30f, 320f, 30f), isNavigationObstacle = false)
        // A way around the back is left open.
        val walls = roomAround(door).dropLast(1).toTypedArray()
        val walker = Walker(manager, at(0f, 0f), at(500f, 0f))
        add(door, walker, *walls)
        tickUntil(2_000) { walker.position.x.raw > 200f }

        door.isNavigationObstacle = true

        assertTrue(tickUntil(12_000) { walker.navigator.hasArrived })
        assertEquals(at(500f, 0f), walker.position)
        assertTrue(walker.navigator.path.reachesDestination)
    }

    @Test
    fun itTakesAShorterWayOnceThereIsOne() = scene {
        val door = Wall(box(300f, -30f, 320f, 30f))
        val walls = roomAround(door).dropLast(1).toTypedArray()
        val walker = Walker(manager, at(0f, 0f), at(500f, 0f))
        add(door, walker, *walls)
        tickUntil(1_000) { walker.navigator.path.count > 2 }
        val longWay = walker.navigator.path.length

        door.isNavigationObstacle = false
        tick(100)

        assertTrue(walker.navigator.path.length < longWay / 1.5f, "$longWay became ${walker.navigator.path.length}")
    }

    private fun roomAround(door: Wall): Array<Wall> {
        val x = door.collisionMask.position.x.raw
        return arrayOf(
            Wall(box(x - 10, -200f, x + 10, -30f)),
            Wall(box(x - 10, 30f, x + 10, 200f)),
            Wall(box(x - 10, -200f, x + 400, -180f)),
            Wall(box(x - 10, 180f, x + 400, 200f)),
            Wall(box(x + 380, -200f, x + 400, 200f)),
        )
    }

    @Test
    fun itWalksAroundWhatComesToStandOnItsWay() = scene {
        val cart = Wall(circle(200f, 300f, 40f))
        val walker = Walker(manager, at(0f, 0f), at(600f, 0f), speed = 100f, walls = listOf(cart.collisionMask))
        add(cart, walker)
        tick(200)
        assertEquals(2, walker.navigator.path.count)

        cart.collisionMask.position = at(300f, 0f)

        // One that only just moved isn't in the way yet, nor once it stands there for a while.
        tick(200)
        assertEquals(2, walker.navigator.path.count)
        tick(500)
        assertTrue(walker.navigator.path.count > 2)
        assertTrue(tickUntil(8_000) { walker.navigator.hasArrived })
        assertEquals(at(600f, 0f), walker.position)
    }

    @Test
    fun somethingThatCrossesTheWayOnlyHoldsItUp() = scene {
        val cart = Wall(circle(300f, -200f, 40f))
        val walker = Walker(manager, at(0f, 0f), at(600f, 0f), walls = listOf(cart.collisionMask))
        add(cart, walker)

        val hasArrived = tickUntil(8_000) {
            cart.collisionMask.position += at(0f, 2f)
            walker.navigator.hasArrived
        }

        assertTrue(hasArrived)
        assertEquals(at(600f, 0f), walker.position)
    }

    @Test
    fun twoThatMeetHeadOnPassEachOther() = scene {
        val masks = mutableListOf<CollisionMask>()
        val first = Walker(manager, at(0f, 0f), at(600f, 0f), walls = masks)
        val second = Walker(manager, at(600f, 0f), at(0f, 0f), walls = masks)
        masks += first.collisionMask
        masks += second.collisionMask
        add(first, second)

        assertTrue(tickUntil(20_000) { first.navigator.hasArrived && second.navigator.hasArrived }, "They are at ${first.position} and ${second.position}")
        assertEquals(at(600f, 0f), first.position)
        assertEquals(at(0f, 0f), second.position)
    }

    @Test
    fun itGivesUpWhereSomethingThatIsNoObstacleKeepsStoppingIt() = scene {
        // Only the game's own collisions know of the wall, so every way found leads through it.
        val wall = listOf(box(200f, -1_000f, 220f, 1_000f))
        val near = Walker(manager, at(0f, 0f), at(400f, 0f), walls = wall)
        val far = Walker(manager, at(0f, 200f), at(9_000f, 200f), walls = wall)
        add(Wall(box(3_000f, 100f, 3_020f, 300f)), near, far)

        assertTrue(tickUntil(5_000) { near.navigator.hasArrived }, "It still walks at ${near.position}")
        assertTrue(tickUntil(5_000) { far.navigator.hasArrived }, "It still walks at ${far.position}")
        assertEquals(far.position, far.navigator.end)
        tick(3_000)
        assertTrue(near.navigator.hasArrived && far.navigator.hasArrived)

        near.destination = at(0f, 0f)
        assertTrue(tickUntil(5_000) { near.position == at(0f, 0f) }, "It is at ${near.position}")
    }

    @Test
    fun oneThatGaveUpGoesOnOnceAWayAroundIsKnown() = scene {
        val cart = Wall(box(200f, -100f, 220f, 100f), isNavigationObstacle = false)
        val walker = Walker(manager, at(0f, 0f), at(400f, 0f), walls = listOf(cart.collisionMask))
        add(cart, walker)
        assertTrue(tickUntil(5_000) { walker.navigator.hasArrived })

        cart.isNavigationObstacle = true

        assertTrue(tickUntil(8_000) { walker.position == at(400f, 0f) }, "It is at ${walker.position}")
    }

    @Test
    fun aDestinationThatMovesOutOfWhatItWasInIsGoneTo() = scene {
        val walker = Walker(manager, at(0f, 0f), at(303f, 0f))
        add(Wall(box(300f, -100f, 500f, 100f)), walker)
        assertTrue(tickUntil(4_000) { walker.navigator.hasArrived })
        assertEquals(280f, walker.position.x.raw, 0.2f)

        walker.destination = at(284f, -5f)
        assertTrue(tickUntil(2_000) { !walker.navigator.hasArrived }, "It still counts as arrived")
        assertTrue(tickUntil(2_000) { walker.navigator.hasArrived })
        assertEquals(-5f, walker.position.y.raw, 0.2f)
        walker.destination = at(270f, -5f)

        assertTrue(tickUntil(2_000) { distance(walker.position, at(270f, -5f)) < 0.1f }, "It is at ${walker.position}")
    }

    @Test
    fun oneThatWalksVerySlowlyIsNotHeldUp() = scene {
        val walker = Walker(manager, at(0f, 0f), at(400f, 0f), speed = 0.1f)
        add(walker)

        tick(8_000)

        assertFalse(walker.navigator.hasArrived)
        assertEquals(0.8f, walker.position.x.raw, 0.1f)
    }

    @Test
    fun itKeepsItsSpeedAroundCorners() = scene {
        val walker = Walker(manager, at(0f, 0f), at(400f, 0f))
        add(Wall(circle(200f, 0f, 100f)), walker)
        tickUntil(1_000) { walker.navigator.path.count > 0 }

        while (distance(walker.position, walker.destination) > 5f) {
            val before = walker.position
            tick()
            assertEquals(3.2f, distance(before, walker.position), 0.1f)
        }
    }

    @Test
    fun itFollowsADestinationThatMoves() = scene {
        val walker = Walker(manager, at(0f, 0f), at(100f, 0f))
        val wall = box(250f, -300f, 270f, 100f)
        add(Wall(wall), walker)

        repeat(300) {
            walker.destination += at(2f, 0f)
            tick()
        }

        assertTrue(tickUntil(8_000) { walker.navigator.hasArrived && distance(walker.position, at(700f, 0f)) < 0.1f }, "It is at ${walker.position}")
    }

    @Test
    fun aFarDestinationIsReached() = scene {
        val wall = box(4_500f, -300f, 4_520f, 300f)
        val walker = Walker(manager, at(0f, 0f), at(9_000f, 0f), speed = 2_000f)
        add(Wall(wall), Wall(box(300f, -100f, 320f, 100f)), walker)

        assertTrue(tickUntil(15_000) { walker.navigator.hasArrived }, "It is at ${walker.position}")
        assertEquals(at(9_000f, 0f), walker.position)
    }

    @Test
    fun aCrowdSentToOnePlaceArrivesAroundIt() = scene {
        val walkers = List(12) { Walker(manager, at(it * 45f, if (it % 2 == 0) 0f else 300f), at(250f, 150f)) }
        add(*walkers.toTypedArray())

        assertTrue(tickUntil(30_000) { walkers.all { it.navigator.hasArrived } })
        assertTrue(walkers.all { distance(it.position, at(250f, 150f)) < 160f })
    }

    @Test
    fun aSearchGoesOnOverTicks() {
        val limited = NavigationManager.newInstance(maximumCellsPerTick = 20)
        scene(limited) {
            val walker = Walker(manager, at(0f, 0f), at(400f, 0f), speed = 10f)
            add(Wall(box(200f, -300f, 220f, 100f)), walker)
            tick(16)
            assertEquals(0, walker.navigator.path.count)

            assertTrue(tickUntil(2_000) { walker.navigator.path.count > 0 })
            assertTrue(walker.navigator.path.reachesDestination)
        }
    }

    @Test
    fun aDoorThatClosesWhileTheWayIsLookedForIsNoticed() {
        val doorway = box(190f, -40f, 200f, 40f)
        // Closing it after any number of ticks catches the search before, at, and past the door, which a detour comes after.
        for (tickCount in 1..25) {
            scene(NavigationManager.newInstance(maximumCellsPerTick = 20)) {
                val door = Wall(doorway, isNavigationObstacle = false)
                val walker = Walker(manager, at(0f, 60f), at(150f, 60f), speed = 1f)
                add(door, Wall(box(190f, -400f, 200f, -40f)), Wall(box(190f, 40f, 200f, 400f)), Wall(box(250f, -200f, 260f, 200f)), walker)
                tick(100)
                assertEquals(2, walker.navigator.path.count)
                walker.destination = at(290f, 60f)
                tick(16 * tickCount)

                door.isNavigationObstacle = true

                tick(4_000)
                assertTrue(walker.navigator.path.nearestTo(doorway) >= 19.89f, "Closed after $tickCount ticks: ${walker.navigator.path.points}")
            }
        }
    }

    @Test
    fun aWayIsLookedForOnceWhileNothingChanges() {
        scene(NavigationManager.newInstance(maximumCellsPerTick = 20)) {
            val walker = Walker(manager, at(0f, 0f), at(400f, 0f), speed = 400f)
            // Around the first wall the walker sees past the first places of its way before that is found.
            add(Wall(box(200f, -300f, 220f, 40f)), walker)
            assertTrue(tickUntil(4_000) { walker.navigator.path.count > 0 })
            val revision = walker.navigator.path.revision

            assertTrue(tickUntil(4_000) { walker.navigator.hasArrived }, "It is at ${walker.position}")

            assertEquals(revision, walker.navigator.path.revision)
        }
    }

    @Test
    fun lookingForTheNearestPlaceToAnEndNobodyFitsAtIsSpreadOverTicksToo() {
        var askedCount = 0
        val ground = NavigationGround {
            askedCount++
            Float.POSITIVE_INFINITY.sceneUnit
        }
        scene(NavigationManager.newInstance(ground, maximumCellsPerTick = 50)) {
            val houses = Array(6) { Wall(box(300f, it * 1_000f, 1_100f, it * 1_000f + 800f)) }
            val walkers = Array(6) { Walker(manager, at(0f, it * 1_000f + 400f), at(700f, it * 1_000f + 400f), speed = 1f) }
            add(*houses, *walkers)
            var mostAsked = 0
            assertTrue(
                tickUntil(16_000) {
                    mostAsked = maxOf(mostAsked, askedCount)
                    askedCount = 0
                    walkers.all { it.navigator.path.count > 0 }
                },
            )

            assertTrue(mostAsked < 1_000, "The ground was asked $mostAsked times in a tick")
            assertTrue(walkers.all { it.navigator.path.isComplete })
        }
    }

    @Test
    fun oneThatStopsAskingLetsTheOthersThrough() {
        val limited = NavigationManager.newInstance(maximumCellsPerTick = 20)
        scene(limited) {
            val first = Walker(manager, at(0f, 0f), at(400f, 0f))
            val second = Walker(manager, at(0f, 50f), at(400f, 50f), speed = 10f)
            add(Wall(box(200f, -300f, 220f, 100f)), first, second)
            tick(32)
            first.isWalking = false

            assertTrue(tickUntil(2_000) { second.navigator.path.count > 0 })
            first.isWalking = true
            assertTrue(tickUntil(2_000) { first.navigator.path.count > 0 })
        }
    }

    @Test
    fun aGroundThatChangesIsAskedAgain() {
        var isFlooded = false
        val ground = NavigationGround { place -> (if (isFlooded && place.x.raw in 200f..260f && place.y.raw < 100f) 0f else Float.POSITIVE_INFINITY).sceneUnit }
        scene(NavigationManager.newInstance(ground)) {
            val walker = Walker(manager, at(0f, 0f), at(400f, 0f), speed = 100f)
            add(walker)
            tick(100)
            assertEquals(2, walker.navigator.path.count)
            assertTrue(manager.isFree(at(230f, 0f), 20f.sceneUnit))

            isFlooded = true
            manager.invalidateGround(at(200f, -1_000f), at(260f, 100f))
            tick(100)

            assertTrue(walker.navigator.path.count > 2)
            assertFalse(manager.isFree(at(230f, 0f), 20f.sceneUnit))
        }
    }

    @Test
    fun itStaysWhereItIsWhenItsDestinationIsNowhere() = scene {
        val navigator = manager.newNavigator(20f.sceneUnit)

        listOf(Float.NaN, Float.POSITIVE_INFINITY).forEach { assertEquals(at(5f, 6f), navigator.update(at(5f, 6f), at(it, 0f), 1f.sceneUnit, 16)) }
        listOf(Float.NaN, -1f, 0f).forEach { assertEquals(at(5f, 6f), navigator.update(at(5f, 6f), at(50f, 6f), it.sceneUnit, 16), "A step of $it") }
        assertFalse(navigator.hasArrived)
        assertFailsWith<IllegalArgumentException> { manager.newNavigator(0f.sceneUnit) }
        assertFailsWith<IllegalArgumentException> { NavigationManager.newInstance(maximumCellsPerTick = 0) }
    }
}

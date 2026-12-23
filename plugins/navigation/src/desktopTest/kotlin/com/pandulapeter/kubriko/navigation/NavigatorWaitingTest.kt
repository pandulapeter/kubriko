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
import com.pandulapeter.kubriko.navigation.implementation.MaskDistance
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * What an actor does between asking for a way and getting it, and what it does when one arrives late.
 */
class NavigatorWaitingTest {

    private val wall = box(200f, -300f, 220f, 300f)

    private fun slowScene(test: Scene.() -> Unit) = scene(NavigationManager.newInstance(maximumCellsPerTick = 20), test)

    private fun Navigator.next(position: SceneOffset, destination: SceneOffset, step: Float = 5f, milliseconds: Int = 16) =
        update(position, destination, step.sceneUnit, milliseconds)

    @Test
    fun itWaitsBeforeAWallUntilItKnowsTheWayAroundIt() = slowScene {
        add(Wall(wall))
        val navigator = manager.newNavigator(20f.sceneUnit)
        var waitedFor = 0
        while (navigator.next(at(150f, 0f), at(300f, 0f)) == at(150f, 0f)) {
            assertFalse(navigator.hasArrived)
            assertTrue(waitedFor++ < 200)
            tick()
        }

        assertTrue(waitedFor > 1)
        assertTrue(navigator.path.nearestTo(wall) >= 19.7f)
    }

    @Test
    fun itSetsOffAtOnceWhereNothingIsInBetweenThoughOthersWait() = slowScene {
        add(Wall(wall))
        repeat(20) { manager.newNavigator(20f.sceneUnit).next(at(150f, it * 10f - 100f), at(300f, 0f)) }
        tick()

        assertEquals(at(5f, 0f), manager.newNavigator(20f.sceneUnit).next(at(0f, 0f), at(100f, 0f)))
    }

    @Test
    fun itHasNotArrivedWhileTheWayToWhereItsDestinationWentIsLookedFor() = slowScene {
        add(Wall(wall))
        val navigator = manager.newNavigator(20f.sceneUnit)
        repeat(3) {
            navigator.next(at(150f, 0f), at(150f, 0f))
            tick()
        }
        assertTrue(navigator.hasArrived)

        var waitedFor = 0
        while (navigator.next(at(150f, 0f), at(300f, 0f)) == at(150f, 0f)) {
            assertFalse(navigator.hasArrived)
            assertTrue(waitedFor++ < 200)
            tick()
        }
        assertTrue(waitedFor > 1)
    }

    @Test
    fun aWayFoundAfterALongFrameIsNotGoneBackAlong() {
        // The way arrives on any of the frames of a walk around the corners, each of which is long enough to pass one.
        for (cellCount in 5..200 step 5) scene(NavigationManager.newInstance(maximumCellsPerTick = cellCount)) {
            val tower = box(180f, -100f, 220f, 100f)
            add(Wall(tower))
            val navigator = manager.newNavigator(20f.sceneUnit)
            var position = at(100f, 0f)
            var destination = at(300f, 0f)
            repeat(60) { frame ->
                // Little enough for the way there is to be gone on along, and enough to look for another.
                if (frame % 2 == 0) destination += at(0f, 21f * if (frame % 4 == 0) 1 else -1)
                position = navigator.next(position, destination, step = 60f, milliseconds = 200)
                assertTrue(roomAt(position, tower) >= 19.6f, "With $cellCount cells on frame $frame it is at $position")
                tick()
            }
        }
    }

    @Test
    fun itStopsBeforeADoorThatClosesUntilItKnowsAnotherWay() = slowScene {
        val door = Wall(box(190f, -40f, 200f, 40f), isNavigationObstacle = false)
        val closed = box(190f, -400f, 200f, 400f)
        add(door, Wall(box(190f, -400f, 200f, -40f)), Wall(box(190f, 40f, 200f, 400f)))
        val navigator = manager.newNavigator(20f.sceneUnit)
        var position = at(100f, 0f)
        while (position.x.raw < 160f) {
            position = position.towards(navigator.next(position, at(300f, 0f)), 5f)
            tick()
        }
        door.isNavigationObstacle = true
        tick()

        repeat(1_500) {
            position = position.towards(navigator.next(position, at(300f, 0f)), 5f)
            assertTrue(roomAt(position, closed) >= 19.6f, "It is at $position on frame $it")
            tick()
        }
        assertEquals(at(300f, 0f), position)
    }

    @Test
    fun oneThatLeftWhereItsWayStartsAndEndsDoesNotGoBackThroughSomething() = slowScene {
        add(Wall(wall))
        // Nobody gets nearer to the inside of this than where the walker is as the search begins.
        val pit = box(-1_000f, -1_000f, 100f, 1_000f)
        add(Wall(pit))
        val navigator = manager.newNavigator(20f.sceneUnit)
        navigator.next(at(120f, 0f), at(60f, 0f))
        tick()

        var position = at(240f, 0f)
        repeat(1_000) {
            position = position.towards(navigator.next(position, at(60f, 0f)), 5f)
            assertTrue(roomAt(position, wall) >= 19.6f, "It is at $position on frame $it")
            tick()
        }
        assertTrue(navigator.hasArrived)
    }

    @Test
    fun oneThatIsHeldUpDoesNotGiveUpWhileItsNewWayIsStillLookedFor() = slowScene {
        add(Wall(wall))
        val navigator = manager.newNavigator(20f.sceneUnit)
        fun goNowhere() = navigator.next(at(0f, 0f), at(100f, 0f))
        assertTrue(tickUntil(milliseconds = 5_000) { goNowhere(); navigator.path.reachesDestination })
        val revision = navigator.path.revision
        var others = emptyList<Navigator>()

        repeat(400) { frame ->
            // More than there is time for, all of whom wait.
            if (frame % 10 == 0) others = List(40) { manager.newNavigator(20f.sceneUnit) }
            others.forEachIndexed { index, other -> other.next(at(150f, index * 5f), at(300f, 0f)) }
            goNowhere()
            if (navigator.path.revision == revision) assertFalse(navigator.hasArrived, "It gave up on frame $frame")
            tick()
        }

        assertTrue(navigator.path.revision > revision, "Its way was never looked for")
    }

    @Test
    fun aLongStepDoesNotLeadAroundACornerIntoADoorThatClosed() = scene {
        val door = box(190f, -200f, 210f, -120f)
        val closing = Wall(door, isNavigationObstacle = false)
        add(Wall(box(190f, -120f, 210f, 120f)), Wall(box(190f, -400f, 210f, -200f)), closing)
        val navigator = manager.newNavigator(20f.sceneUnit)
        repeat(3) {
            navigator.next(at(165f, -100f), at(300f, -100f))
            tick()
        }
        closing.isNavigationObstacle = true
        tick()

        val position = navigator.next(at(165f, -100f), at(300f, -100f), step = 60f, milliseconds = 200)

        assertTrue(roomAt(position, door) >= 19.6f, "It went to $position")
    }

    @Test
    fun oneThatIsOnlyAskedNowAndThenStillGetsItsWay() = slowScene {
        add(Wall(wall))
        val navigator = manager.newNavigator(20f.sceneUnit)
        repeat(400) {
            if (it % 3 == 0) navigator.next(at(150f, 0f), at(300f, 0f))
            tick()
        }

        assertTrue(navigator.path.reachesDestination)
    }

    @Test
    fun oneThatOvershootsArrivesWithinItsArrivalDistance() = scene {
        val exact = manager.newNavigator(20f.sceneUnit)
        val tolerant = manager.newNavigator(20f.sceneUnit, arrivalDistance = 15f.sceneUnit)
        listOf(exact, tolerant).forEach {
            it.next(at(0f, 0f), at(100f, 0f))
            tick()
            it.next(at(90f, 5f), at(100f, 0f))
        }

        assertFalse(exact.hasArrived)
        assertTrue(tolerant.hasArrived)
        listOf(-1f, Float.NaN, Float.POSITIVE_INFINITY).forEach { distance ->
            assertFailsWith<IllegalArgumentException> { manager.newNavigator(20f.sceneUnit, arrivalDistance = distance.sceneUnit) }
        }
    }

    private fun roomAt(position: SceneOffset, mask: CollisionMask) = MaskDistance().apply { measure(mask, position.x.raw, position.y.raw) }.distance

    private fun SceneOffset.towards(next: SceneOffset, step: Float): SceneOffset {
        val distance = distance(this, next)
        return if (distance <= step) next else this + (next - this) * (step / distance)
    }
}

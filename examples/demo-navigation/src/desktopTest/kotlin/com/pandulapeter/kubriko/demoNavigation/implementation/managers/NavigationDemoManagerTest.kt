/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.demoNavigation.implementation.managers

import com.pandulapeter.kubriko.collision.extensions.collisionResultWith
import com.pandulapeter.kubriko.demoNavigation.implementation.actors.Obstacle
import com.pandulapeter.kubriko.demoNavigation.implementation.actors.Walker
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.gameTesting.gameTest
import com.pandulapeter.kubriko.helpers.extensions.distanceTo
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.navigation.NavigationManager
import com.pandulapeter.kubriko.pointerInput.PointerInputManager
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NavigationDemoManagerTest {

    private fun demoTest(block: GameTest.() -> Unit) = gameTest(
        ViewportManager.newInstance(aspectRatioMode = ViewportManager.AspectRatioMode.FitVertical(height = 1_600.sceneUnit)),
        NavigationManager.newInstance(),
        PointerInputManager.newInstance(),
        NavigationDemoManager(Random(1)),
        block = block,
    )

    @Test
    fun everyoneKeepsWalkingWithoutWalkingIntoAnything() = demoTest {
        val walkers = actors<Walker>()
        val travelled = FloatArray(walkers.size)
        repeat(30) {
            val before = walkers.map { it.body.position }
            advanceBy(1_000)
            walkers.forEachIndexed { index, walker -> travelled[index] += walker.body.position.distanceTo(before[index]).raw }
            assertNobodyIsInAnObstacle()
        }

        assertTrue(travelled.all { it > 800f }, "They walked ${travelled.toList()}")
    }

    @Test
    fun aTapCallsEveryoneThere() = demoTest {
        val place = SceneOffset(130f.sceneUnit, (-300f).sceneUnit)
        advanceBy(500)
        pressPointer(place)
        releasePointer()

        val walkers = actors<Walker>()
        val nearest = walkers.associateWith { Float.POSITIVE_INFINITY }.toMutableMap()
        advanceUntil(timeoutInMilliseconds = 30_000) {
            walkers.forEach { nearest[it] = minOf(nearest.getValue(it), it.body.position.distanceTo(place).raw) }
            nearest.values.count { it < 200f } >= walkers.size * 3 / 4
        }
    }

    @Test
    fun aDraggedObstacleIsWalkedAroundWhereItIsPut() = demoTest {
        val obstacle = actors<Obstacle>().last()
        val start = obstacle.body.position
        pressPointer(start)
        advanceFrames(2)
        assertTrue(obstacle.isHeld)
        repeat(60) { step ->
            movePointer(start + SceneOffset(0f.sceneUnit, (-5f * step).sceneUnit))
            advanceFrames()
        }
        releasePointer()
        advanceFrames()

        assertTrue(!obstacle.isHeld)
        assertEquals(start.y.raw - 295f, obstacle.body.position.y.raw, 0.1f)
        advanceBy(5_000)
        assertNobodyIsInAnObstacle()
    }

    @Test
    fun whoSetsOffAgainDoesNotShowTheWayItCame() = demoTest {
        val walkers = actors<Walker>()
        val resting = HashSet<Walker>()
        var setOffCount = 0
        repeat(1_200) {
            advanceFrames()
            walkers.forEach { walker ->
                val path = walker.path
                if (path == null) {
                    resting += walker
                } else if (resting.remove(walker)) {
                    setOffCount++
                    val isTheWayItCame = path.count > 0 && walker.body.position.distanceTo(path.pointAt(path.count - 1)).raw < 1f
                    assertTrue(!isTheWayItCame, "One at ${walker.body.position} shows the way it came")
                }
            }
        }
        assertTrue(setOffCount > 0)
    }

    private fun GameTest.assertNobodyIsInAnObstacle() {
        val obstacles = actors<Obstacle>()
        actors<Walker>().forEach { walker ->
            obstacles.forEach { obstacle ->
                val depth = walker.collisionMask.collisionResultWith(obstacle.collisionMask, shouldSkipAxisAlignedBoundingBoxCheck = false)?.penetration?.raw ?: 0f
                // The others may squeeze one against it for a moment.
                assertTrue(depth < Walker.RADIUS.raw / 4, "One at ${walker.body.position} is $depth deep in the obstacle at ${obstacle.body.position}")
            }
        }
    }
}

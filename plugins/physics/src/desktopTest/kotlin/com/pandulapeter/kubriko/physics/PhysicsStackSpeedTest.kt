/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.physics

import com.pandulapeter.kubriko.collision.mask.BoxCollisionMask
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import kotlin.math.round
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Compares how far a stack of boxes sinks into itself at different simulation speeds, which only the length of the steps decides. */
class PhysicsStackSpeedTest {

    /** What a stack does at one speed: how far it [sinksBy] altogether once at rest, and how many steps a tick takes. */
    private data class Rest(val sinksBy: Float, val stepsPerTick: Int)

    private fun restAt(speed: Float): Rest {
        val floor = box(y = 50f, width = 2_000f, density = 0f)
        val boxes = List(5) { box(y = -50f - 100f * it, width = 100f, density = 1f) }
        val scene = newPhysicsScene((listOf(floor) + boxes).map { Crate(it) })
        return scene.real.use { kubriko ->
            scene.awaitLists()
            scene.physicsManager.simulationSpeed.value = speed
            kubriko.tick(count = round(800 / speed).toInt())
            var stepCount = 0
            scene.beforeEveryStep { stepCount = it }
            var sum = 0f
            repeat(100) {
                kubriko.tick()
                sum += boxes.last().position.y.raw + 450f
            }
            Rest(sinksBy = sum / 100, stepsPerTick = stepCount / 100)
        }
    }

    @Test
    fun aStackIsAsHighAtAnyWholeSpeed() {
        val usual = restAt(1f)
        assertEquals(1, usual.stepsPerTick)
        listOf(2, 3, 4).forEach { speed ->
            val rest = restAt(speed.toFloat())
            assertEquals(speed, rest.stepsPerTick)
            assertEquals(usual.sinksBy, rest.sinksBy, 1f, "At a speed of $speed")
        }
    }

    @Test
    fun aStackSinksLessInShorterStepsAsDocumented() =
        mapOf(1f to 100f, 0.5f to 48f, 1.1f to 53f, 1.5f to 73f).forEach { (speed, expected) ->
            assertEquals(expected, restAt(speed).sinksBy, 2f, "At a speed of $speed")
        }

    /** Longer steps have it sink deeper, but every box stays above the floor. */
    @Test
    fun aStackStandsAtSpeedsAboveFour() = listOf(5f, 6f, 8f, 12f).forEach { speed ->
        val sinksBy = restAt(speed).sinksBy
        assertTrue(sinksBy in 0f..300f, "At a speed of $speed it sinks by $sinksBy.")
    }

    @Test
    fun aSpeedThatIsEasedToAWholeNumberIsAsGoodAsIt() = (1..3).forEach { target ->
        val exact = restAt(target.toFloat())
        val easings = listOf(
            (1..10).fold(target - 1f) { speed, _ -> speed + 0.1f },
            (1..20).fold(target + 1f) { speed, _ -> speed - 0.05f },
            (1..300).fold(target + 1f) { speed, _ -> speed + (target - speed) * 0.1f },
        )
        assertTrue(easings.any { it > target }, "$easings")
        easings.forEach { speed ->
            val rest = restAt(speed)
            assertEquals(exact.stepsPerTick, rest.stepsPerTick, "At a speed of $speed")
            assertEquals(exact.sinksBy, rest.sinksBy, 1f, "At a speed of $speed")
        }
    }

    private fun box(y: Float, width: Float, density: Float) = PhysicsBody(
        collisionMask = BoxCollisionMask(
            initialPosition = SceneOffset(0f.sceneUnit, y.sceneUnit),
            initialSize = SceneSize(width.sceneUnit, 100f.sceneUnit),
        ),
        density = density,
        restitution = 0.4f,
    )
}

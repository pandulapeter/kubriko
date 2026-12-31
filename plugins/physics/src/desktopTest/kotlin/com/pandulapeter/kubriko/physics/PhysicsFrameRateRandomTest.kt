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
import com.pandulapeter.kubriko.collision.mask.CircleCollisionMask
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.physics.joints.JointToBody
import com.pandulapeter.kubriko.physics.joints.JointToPoint
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import org.junit.Assume
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Plays a stack of boxes and a stiff chain, which stand a change in the length of the steps the least, beside a body that is pushed now and
 * then, in frames of random lengths. Expects both to be where they are after as many frames of 16 ms with nothing pushed, to the last bit.
 * `KUBRIKO_STRESS=1` tries many more seeds; a failure message starts with the one that reproduces it.
 */
class PhysicsFrameRateRandomTest {

    /** A stack, a chain, and a body apart from them that are the same for the same [seed]. */
    private class Playground(seed: Int) {
        private val random = Random(seed)
        private val floor = box(y = 100f, width = 2_000f, height = 100f, density = 0f)
        private val boxes = List(2 + random.nextInt(4)) { box(y = 40f - 20f * it, width = 20f, height = 20f, density = 1f) }
        private val links = List(10) { ball(x = 5_000f + LINK_RADIUS * 3 * (it + 1), radius = LINK_RADIUS, density = 5f) }
        private val joints = links.mapIndexed { index, link ->
            if (index == 0) {
                JointToPoint(link, offset(5_000f, 0f), LINK_RADIUS.sceneUnit, STIFFNESS, DAMPENING, false, offset(-LINK_RADIUS, 0f))
            } else {
                JointToBody(links[index - 1], link, LINK_RADIUS.sceneUnit, STIFFNESS, DAMPENING, false, offset(LINK_RADIUS, 0f), offset(-LINK_RADIUS, 0f))
            }
        }
        val pushed = ball(x = 50_000f, radius = 10f, density = 1f)
        val scene = newPhysicsScene((listOf(floor) + boxes + links + pushed).map { Crate(it) } + joints.map { RopeActor(it) })
        val state get() = (boxes + links).map { it.state() }

        private fun box(y: Float, width: Float, height: Float, density: Float) = PhysicsBody(
            collisionMask = BoxCollisionMask(initialPosition = offset(0f, y), initialSize = SceneSize(width.sceneUnit, height.sceneUnit)),
            density = density,
            restitution = 0f,
        )

        private fun ball(x: Float, radius: Float, density: Float) = PhysicsBody(
            collisionMask = CircleCollisionMask(initialPosition = offset(x, 0f), initialRadius = radius.sceneUnit),
            density = density,
        )
    }

    private fun check(seed: Int) {
        val random = Random(seed)
        val steady = Playground(seed)
        val pushed = Playground(seed)
        steady.scene.real.use { steadyKubriko ->
            pushed.scene.real.use { pushedKubriko ->
                listOf(steady, pushed).forEach { it.scene.awaitLists() }
                val usualFrame = listOf(4, 8, 11, 16, 20, 33).random(random)
                var time = 0
                var stepCount = 0
                repeat(1_500) { frame ->
                    if (random.nextInt(4) != 0) {
                        pushed.pushed.applyForce(offset(random.nextFloat() * 3_000, 0f))
                        pushed.pushed.torque = 1_000f.sceneUnit
                    }
                    val delta = usualFrame + random.nextInt(-3, 4)
                    time += delta
                    pushedKubriko.tick(delta)
                    steadyKubriko.tick(count = time / 16 - stepCount)
                    stepCount = time / 16
                    assertEquals(steady.state, pushed.state, "Seed $seed, frame $frame of $usualFrame ms")
                }
            }
        }
    }

    @Test
    fun neitherTheFrameRateNorAPushOnAnotherBodyMovesAnything() = (0 until 8).forEach(::check)

    @Test
    fun neitherTheFrameRateNorAPushOnAnotherBodyMovesAnythingForManySeeds() {
        Assume.assumeTrue(System.getenv("KUBRIKO_STRESS") == "1")
        val firstSeed = Random.nextInt(1_000_000)
        println("Stacks and chains are played with the seeds from $firstSeed")
        repeat(100) { check(firstSeed + it) }
    }

    private companion object {
        const val LINK_RADIUS = 12f
        const val STIFFNESS = 2_000f
        const val DAMPENING = 0.0001f

        fun offset(x: Float, y: Float) = SceneOffset(x.sceneUnit, y.sceneUnit)
    }
}

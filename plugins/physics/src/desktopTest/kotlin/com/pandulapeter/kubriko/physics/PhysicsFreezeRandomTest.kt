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
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Freezes one of two equal scenes of falling bodies on joints now and then, at a simulation speed of 0, and expects it to go on as the
 * other one, which never was. Pauses it too, which only delays what pushes its bodies meanwhile.
 * `KUBRIKO_STRESS=1` tries many more seeds; a failure message starts with the one that reproduces it.
 */
class PhysicsFreezeRandomTest {

    /** Bodies and joints that are the same for the same [seed]. Some of the bodies are particles, which pass through each other. */
    private class Playground(seed: Int) {
        private val random = Random(seed)
        val bodies = List(14) { index ->
            val mask = if (random.nextBoolean()) {
                CircleCollisionMask(initialPosition = place(), initialRadius = (5 + random.nextFloat() * 20).sceneUnit)
            } else {
                BoxCollisionMask(initialPosition = place(), initialSize = SceneSize((10 + random.nextFloat() * 40).sceneUnit, (10 + random.nextFloat() * 40).sceneUnit))
            }
            PhysicsBody(mask, density = if (index < 3) 0f else 1f, restitution = random.nextFloat(), linearDampening = if (index % 5 == 0) 0.01f else 0f).apply { isParticle = index % 3 == 0 }
        }
        private val joints = List(8) {
            val first = random.nextInt(bodies.size)
            val length = (random.nextFloat() * 60).sceneUnit
            if (random.nextBoolean()) {
                JointToPoint(bodies[first], place(), length, 20f, 0.5f, random.nextBoolean(), SceneOffset.Down)
            } else {
                JointToBody(bodies[first], bodies[(first + 1 + random.nextInt(bodies.size - 1)) % bodies.size], length, 20f, 0.5f, random.nextBoolean(), SceneOffset.Up, SceneOffset.Left)
            }
        }
        val scene = newPhysicsScene(bodies.map { Crate(it) } + joints.map { RopeActor(it) })

        // A negative zero is as good as a positive one.
        val state get() = bodies.map { body -> body.state().map { it + 0f } }

        /** Pushes some of the bodies, the same for the same [seed]. */
        fun push(seed: Int) {
            val random = Random(seed)
            for (body in bodies) {
                val strength = if (random.nextInt(3) == 0) random.nextFloat() * 9_000 else 0f
                body.applyForce(SceneOffset(strength.sceneUnit, 0f.sceneUnit), SceneOffset.Down)
            }
        }

        private fun place() = SceneOffset((random.nextFloat() * 250).sceneUnit, (random.nextFloat() * 250).sceneUnit)
    }

    private fun check(seed: Int) {
        val random = Random(seed)
        val steady = Playground(seed)
        val frozen = Playground(seed)
        steady.scene.real.use {
            frozen.scene.real.use {
                val playgrounds = listOf(steady, frozen)
                playgrounds.forEach { it.scene.awaitLists() }
                var speed = 1f
                var isNothingPending = true
                repeat(150) { round ->
                    if (random.nextInt(10) == 0) {
                        speed = listOf(0.01f, 0.25f, 1f, 1.7f, 4f).random(random)
                        playgrounds.forEach { it.scene.physicsManager.simulationSpeed.value = speed }
                    }
                    if (isNothingPending && random.nextInt(6) == 0) {
                        val before = frozen.state
                        frozen.scene.physicsManager.simulationSpeed.value = 0f
                        repeat(1 + random.nextInt(60)) {
                            frozen.push(random.nextInt())
                            frozen.scene.real.tick(1 + random.nextInt(40))
                        }
                        frozen.scene.physicsManager.simulationSpeed.value = speed
                        assertEquals(before, frozen.state, "Seed $seed, round $round: what freezing changed")
                    }
                    val delta = 1 + random.nextInt(48)
                    isNothingPending = frozen.scene.uncoveredTimeInMilliseconds + delta >= 16
                    val seedOfPush = random.nextInt()
                    steady.push(seedOfPush)
                    if (random.nextInt(10) == 0) {
                        frozen.scene.pause()
                        frozen.scene.real.tick(1 + random.nextInt(40), count = random.nextInt(20))
                        frozen.push(seedOfPush)
                        frozen.scene.real.tick(1 + random.nextInt(40), count = random.nextInt(20))
                        frozen.scene.resume()
                    } else {
                        frozen.push(seedOfPush)
                    }
                    steady.scene.real.tick(delta)
                    frozen.scene.real.tick(delta)
                    assertEquals(steady.state, frozen.state, "Seed $seed, round $round, speed $speed")
                }
            }
        }
    }

    @Test
    fun overlappingBodiesStayWhereTheyAreWhileFrozenAndArePushedApartAfterwards() {
        val bodies = List(2) { index ->
            PhysicsBody(CircleCollisionMask(initialPosition = SceneOffset((index * 10f).sceneUnit, 0f.sceneUnit), initialRadius = 10f.sceneUnit)).apply {
                velocity = SceneOffset((5f - index * 10f).sceneUnit, 0f.sceneUnit)
            }
        }
        val scene = newPhysicsScene(bodies.map { Crate(it) }, hasGravity = false)
        scene.real.use {
            scene.awaitLists()
            scene.physicsManager.simulationSpeed.value = 0f
            val before = bodies.map { it.state() }
            scene.real.tick(count = 100)
            assertEquals(before, bodies.map { it.state() })

            scene.physicsManager.simulationSpeed.value = 1f
            scene.real.tick(count = 100)
            assertTrue(bodies[1].position.x - bodies[0].position.x > 19f.sceneUnit, "They are at ${bodies.map { it.position }}.")
        }
    }

    @Test
    fun aWorldWhoseSpeedIsEasedToZeroAndBackGoesOn() {
        val playground = Playground(1)
        playground.scene.real.use { kubriko ->
            playground.scene.awaitLists()
            repeat(1_200) {
                playground.scene.physicsManager.simulationSpeed.value *= 0.9f
                kubriko.tick()
            }
            playground.scene.physicsManager.simulationSpeed.value = 1f
            val before = playground.state
            kubriko.tick(count = 10)
            assertTrue(playground.state.flatten().all { it.isFinite() }, "${playground.state}")
            assertNotEquals(before, playground.state)
        }
    }

    @Test
    fun bodiesAndJointsGoOnAsIfNeverFrozen() = (0 until 12).forEach(::check)

    @Test
    fun bodiesAndJointsGoOnAsIfNeverFrozenForManySeeds() {
        Assume.assumeTrue(System.getenv("KUBRIKO_STRESS") == "1")
        val firstSeed = Random.nextInt(1_000_000)
        println("Worlds freeze with the seeds from $firstSeed")
        repeat(300) { check(firstSeed + it) }
    }
}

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

import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.collision.mask.CircleCollisionMask
import com.pandulapeter.kubriko.helpers.extensions.cross
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneUnit
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** What becomes of the forces applied before, during, and after a pause. */
class PhysicsPauseTest {

    // Those that fill whole steps, in which every force counts for exactly as long as its frame lasts.
    private val frameLengths = listOf(16, 32)
    private val launch = SceneOffset(20_000f.sceneUnit, 0f.sceneUnit)
    private val push = SceneOffset(9_000f.sceneUnit, 0f.sceneUnit)
    private val wind = SceneOffset(3_000f.sceneUnit, 0f.sceneUnit)
    private val contactPoint = SceneOffset(0f.sceneUnit, 10f.sceneUnit)

    private fun newBody(force: SceneOffset = SceneOffset.Zero, torque: SceneUnit = SceneUnit.Zero) = PhysicsBody(
        collisionMask = CircleCollisionMask(initialPosition = SceneOffset.Zero, initialRadius = 10f.sceneUnit),
        force = force,
        torque = torque,
    )

    private fun PhysicsBody.apply(force: SceneOffset) = applyForce(force, contactPoint)

    /** Goes on after a pause as a game that applies its input, of which there is none, and a wind on every frame. */
    private fun PhysicsScene.resumeInWind(body: PhysicsBody, frameLength: Int) {
        resume()
        repeat(WINDY_TICKS) {
            body.apply(SceneOffset.Zero)
            body.apply(wind)
            real.tick(frameLength)
        }
    }

    private fun assertMovedBy(forces: Float, body: PhysicsBody, frameLength: Int, name: String) {
        val expected = forces * frameLength / 100f
        assertEquals(expected * body.invMass, body.velocity.x.raw, 1e-2f, "$name, $frameLength ms per frame: velocity")
        assertEquals(contactPoint.cross(SceneOffset(expected.sceneUnit, 0f.sceneUnit)).raw * body.invInertia, body.angularVelocity.raw, 1e-2f, "$name, $frameLength ms per frame: angular velocity")
    }

    /** Pushes a body on some frames, launches it during the pause that comes after them, and expects both to arrive, each for one frame. */
    private fun assertLaunchArrives(name: String, launchCount: Int = 1, launchDuringPause: PhysicsScene.(PhysicsBody, Int) -> Unit) = frameLengths.forEach { frameLength ->
        repeat(3) { ticksBefore ->
            val body = newBody()
            val scene = newPhysicsScene(listOf(Crate(body)), hasGravity = false)
            scene.real.use {
                scene.awaitLists()
                repeat(ticksBefore) {
                    body.apply(push)
                    scene.real.tick(frameLength)
                }
                scene.launchDuringPause(body, frameLength)
                repeat(3) { scene.real.tick(frameLength) }
                scene.resumeInWind(body, frameLength)
                assertMovedBy(
                    forces = push.x.raw * ticksBefore + launch.x.raw * launchCount + wind.x.raw * WINDY_TICKS,
                    body = body,
                    frameLength = frameLength,
                    name = "$name after $ticksBefore pushes",
                )
            }
        }
    }

    @Test
    fun aPauseOnlyDelaysThePushesOfTheFramesBeforeIt() = assertLaunchArrives("Nothing", launchCount = 0) { _, _ -> pause() }

    @Test
    fun aLaunchDuringAPauseArrivesAfterIt() = assertLaunchArrives("A launch") { body, frameLength ->
        pause()
        real.tick(frameLength)
        body.apply(launch)
        real.tick(frameLength)
        body.apply(SceneOffset.Zero)
    }

    @Test
    fun theForcesAppliedDuringAPauseAddUp() = assertLaunchArrives("Four launches", launchCount = 4) { body, frameLength ->
        pause()
        repeat(4) {
            body.apply(launch)
            real.tick(frameLength)
        }
    }

    @Test
    fun aLaunchInTheTickThatPausesArrives() = assertLaunchArrives("A launch and a pause at once") { body, frameLength ->
        val hit = object : Dynamic {
            override fun update(deltaTimeInMilliseconds: Int) {
                body.apply(launch)
                pause()
            }
        }
        real.actorManager.add(hit)
        awaitLists()
        real.tick(frameLength)
        real.actorManager.remove(hit)
        awaitLists()
    }

    @Test
    fun aBodyMadeDuringAPauseIsLaunchedByTheForceItWasMadeWith() = frameLengths.forEach { frameLength ->
        val body = newBody(force = launch, torque = contactPoint.cross(launch))
        val scene = newPhysicsScene(hasGravity = false)
        scene.real.use {
            scene.pause()
            scene.real.actorManager.add(Crate(body))
            scene.awaitLists()
            repeat(3) { scene.real.tick(frameLength) }
            scene.resumeInWind(body, frameLength)
            assertMovedBy(launch.x.raw + wind.x.raw * WINDY_TICKS, body, frameLength, "A body made with a force")
        }
    }

    @Test
    fun aForceSetToZeroDuringAPauseDoesNothingAfterIt() = repeat(20) { seed ->
        val random = Random(seed)
        val body = newBody()
        val scene = newPhysicsScene(listOf(Crate(body)), hasGravity = false)
        scene.real.use {
            scene.awaitLists()
            fun pushOnSomeFrames() = repeat(random.nextInt(1, 6)) {
                body.apply(push)
                scene.real.tick(random.nextInt(1, 40))
            }
            repeat(5) { round ->
                pushOnSomeFrames()
                scene.pause()
                pushOnSomeFrames()
                body.force = SceneOffset.Zero
                body.torque = SceneUnit.Zero
                val velocity = body.velocity
                val angularVelocity = body.angularVelocity
                scene.resume()
                repeat(10) {
                    scene.real.tick(random.nextInt(1, 40))
                    assertEquals(velocity, body.velocity, "Seed $seed, round $round")
                    assertEquals(angularVelocity, body.angularVelocity, "Seed $seed, round $round")
                }
            }
        }
    }

    private companion object {
        const val WINDY_TICKS = 4
    }
}

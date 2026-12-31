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

import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.collision.Collidable
import com.pandulapeter.kubriko.collision.CollisionDetector
import com.pandulapeter.kubriko.collision.CollisionManager
import com.pandulapeter.kubriko.collision.mask.CircleCollisionMask
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.physics.joints.JointToBody
import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.countRetained
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import com.pandulapeter.kubriko.types.SceneOffset
import java.lang.ref.WeakReference
import kotlin.math.abs
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertTrue

/** Physics and collisions over a long session. */
class LongPhysicsSessionTest {

    /** Touches everything it is near of, as a game's enemies do. */
    private class Detector(position: SceneOffset) : CollisionDetector, Dynamic {
        override val body = BoxBody(initialPosition = position)
        override val collisionMask = CircleCollisionMask(initialPosition = position, initialRadius = 12f.sceneUnit)
        override val collidableTypes: List<KClass<out Collidable>> = listOf(Detector::class, RigidBody::class)
        var hits = 0

        override fun update(deltaTimeInMilliseconds: Int) = Unit

        override fun onCollisionDetected(collidables: List<Collidable>) {
            hits += collidables.size
        }
    }

    private class Joined(override val physicsJoint: JointToBody) : JointWrapper

    private fun playLevel(kubriko: ManualKubriko, level: Int): List<WeakReference<Actor>> {
        val balls = List(40) { TestBall(position = SceneOffset((it % 8 * 15f).sceneUnit, (it / 8 * 15f).sceneUnit), isAffectedByGravity = true) }
        val detectors = List(40) { Detector(SceneOffset((it % 8 * 15f).sceneUnit, (it / 8 * 15f).sceneUnit)) }
        val joint = Joined(
            JointToBody(balls[0].physicsBody, balls[1].physicsBody, 50f.sceneUnit, 200f, 10f, true, SceneOffset.Zero, SceneOffset.Zero),
        )
        val actors: List<Actor> = balls + detectors + joint
        kubriko.actorManager.add(actors)
        kubriko.actorManager.awaitProcessed()
        kubriko.tickUntil { detectors.all { it.hits > 0 } }
        kubriko.tick(count = 20)
        if (level % 2 == 0) kubriko.actorManager.removeAll() else kubriko.actorManager.remove(actors)
        kubriko.actorManager.awaitProcessed()
        kubriko.tick(count = 5)
        return actors.map { WeakReference(it) }
    }

    @Test
    fun aHundredLevelsLeaveNoActorsBehind() {
        newManualKubriko(PhysicsManager.newInstance(), CollisionManager.newInstance()).use { kubriko ->
            val levels = List(100) { playLevel(kubriko, it) }
            Thread.sleep(200)
            kubriko.tick(count = 50)
            val retained = levels.map { it.countRetained() }
            assertTrue(retained.dropLast(1).sum() == 0, "Retained of earlier levels: $retained")
        }
    }

    @Test
    fun aBodyThatSpinsForHoursTurnsAsFastAsAtFirst() {
        val ball = TestBall()
        newManualKubriko(PhysicsManager.newInstance(initialGravity = SceneOffset.Zero)).use { kubriko ->
            kubriko.actorManager.add(ball)
            kubriko.actorManager.awaitProcessed()
            ball.physicsBody.angularVelocity = 10f.sceneUnit
            kubriko.tickUntil { ball.physicsBody.rotation.raw != 0f }
            val turned = List(10) {
                val start = ball.physicsBody.rotation.raw.toDouble()
                val hour = 3_600_000 / 20
                kubriko.tick(deltaTimeInMilliseconds = 20, count = hour)
                ball.physicsBody.rotation.raw - start
            }
            val first = turned.first()
            assertTrue(turned.all { abs(it - first) < first * 0.02 }, "Radians turned in every hour: $turned")
        }
    }

    @Test
    fun aSlowTurnAfterHoursOfSpinningStillTurns() {
        val ball = TestBall()
        newManualKubriko(PhysicsManager.newInstance(initialGravity = SceneOffset.Zero)).use { kubriko ->
            fun radiansTurnedIn(angularVelocity: Float, seconds: Int): Float {
                ball.physicsBody.angularVelocity = angularVelocity.sceneUnit
                val start = ball.physicsBody.rotation.raw
                kubriko.tick(deltaTimeInMilliseconds = 20, count = seconds * 50)
                return ball.physicsBody.rotation.raw - start
            }
            kubriko.actorManager.add(ball)
            kubriko.actorManager.awaitProcessed()
            ball.physicsBody.angularVelocity = 1f.sceneUnit
            kubriko.tickUntil { ball.physicsBody.rotation.raw != 0f }
            val turnedAtFirst = radiansTurnedIn(angularVelocity = 0.1f, seconds = 10)
            radiansTurnedIn(angularVelocity = 1f, seconds = 3_600)
            val turned = List(12) {
                radiansTurnedIn(angularVelocity = 0.1f, seconds = 10).also { radiansTurnedIn(angularVelocity = 1f, seconds = 3_600) }
            }
            assertTrue(turned.all { abs(it - turnedAtFirst) < turnedAtFirst * 0.05f }, "$turnedAtFirst radians at first, after every hour: $turned")
        }
    }
}

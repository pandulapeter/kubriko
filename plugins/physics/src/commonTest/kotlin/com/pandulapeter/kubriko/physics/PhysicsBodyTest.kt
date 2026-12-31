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
import com.pandulapeter.kubriko.collision.mask.EllipseCollisionMask
import com.pandulapeter.kubriko.helpers.extensions.rad
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import com.pandulapeter.kubriko.types.SceneUnit
import kotlin.math.PI
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class PhysicsBodyTest {

    @Test
    fun linearImpulseChangesVelocityInverselyToMass() {
        val small = circle(radius = 10f)
        val large = circle(radius = 20f)

        small.applyLinearImpulse(offset(10_000f, 0f))
        large.applyLinearImpulse(offset(10_000f, 0f))

        assertEquals(4f, small.velocity.x.raw / large.velocity.x.raw, 1e-3f)
        assertEquals(0f, small.velocity.y.raw)
    }

    @Test
    fun linearImpulsesAddUp() {
        val body = box()

        body.applyLinearImpulse(offset(4_000f, 0f))
        val velocityAfterOneImpulse = body.velocity.x.raw
        body.applyLinearImpulse(offset(4_000f, 0f))

        assertEquals(2 * velocityAfterOneImpulse, body.velocity.x.raw, 1e-3f)
    }

    @Test
    fun zeroDensityBodyIgnoresImpulses() {
        val body = circle(radius = 10f, density = 0f)

        body.applyLinearImpulse(offset(10_000f, 0f))
        body.applyLinearImpulse(offset(10_000f, 0f), contactPoint = offset(0f, 5f))

        assertEquals(SceneOffset.Zero, body.velocity)
        assertEquals(SceneUnit.Zero, body.angularVelocity)
    }

    @Test
    fun settingDensityToZeroMakesTheBodyStatic() {
        val body = circle(radius = 10f)

        body.density = 0f
        body.applyLinearImpulse(offset(10_000f, 0f), contactPoint = offset(0f, 5f))

        assertEquals(SceneOffset.Zero, body.velocity)
    }

    @Test
    fun offCenterImpulseSpinsTheBody() {
        val body = box()

        body.applyLinearImpulse(offset(4_000f, 0f), contactPoint = offset(0f, 10f))

        assertNotEquals(0f, body.angularVelocity.raw)
    }

    @Test
    fun negligibleVelocityAndForceAreClampedToZero() {
        val body = circle(radius = 10f)

        body.velocity = offset(0.05f, 0.05f)
        body.force = offset(0.05f, 0.05f)
        body.angularVelocity = 0.005f.sceneUnit
        body.torque = 0.05f.sceneUnit

        assertEquals(SceneOffset.Zero, body.velocity)
        assertEquals(SceneOffset.Zero, body.force)
        assertEquals(SceneUnit.Zero, body.angularVelocity)
        assertEquals(SceneUnit.Zero, body.torque)
    }

    @Test
    fun appliedForcesAccumulate() {
        val body = circle(radius = 10f)

        body.applyForce(offset(5f, 0f))
        body.applyForce(offset(0f, 3f))

        assertEquals(offset(5f, 3f), body.force)
    }

    @Test
    fun aBodyOfAFewTurnsTurnsAsPlainAdditionDoes() {
        val random = Random(1)
        val body = circle(radius = 10f)
        var expected = 0f

        repeat(20_000) { step ->
            val angle = random.nextFloat() * 0.4f - 0.2f
            expected += angle
            body.turn(angle.rad)
            assertEquals(expected.toRawBits(), body.rotation.raw.toRawBits(), "Step $step")
        }
    }

    @Test
    fun aBodyOfManyTurnsTurnsAsFarAsItsStepsAddUpTo() {
        val random = Random(2)
        val body = circle(radius = 10f)
        body.rotation = 365_625f.rad
        var expected = 365_625.0

        repeat(100_000) { step ->
            val angle = random.nextFloat() * 0.02f
            expected += angle
            body.turn(angle.rad)
            assertEquals(expected, body.rotation.raw.toDouble(), 0.02, "Step $step")
        }
    }

    @Test
    fun aRotationSetByTheGameIsTakenAsItIs() {
        val body = circle(radius = 10f)
        body.rotation = 365_625f.rad
        repeat(10) { body.turn(0.01f.rad) }

        listOf(1f, 100_000f, Float.NaN, Float.POSITIVE_INFINITY, -2f).forEach { rotation ->
            body.rotation = rotation.rad
            assertEquals(rotation, body.rotation.raw)
            body.turn(0.5f.rad)
            assertEquals(rotation + 0.5f, body.rotation.raw)
        }
    }

    @Test
    fun aBodyWhoseBoxIsResizedWeighsWhatABodyBuiltAtThatSizeDoes() {
        val mask = BoxCollisionMask(initialSize = SceneSize(20f.sceneUnit, 20f.sceneUnit))
        val body = PhysicsBody(collisionMask = mask, density = 2f)

        mask.size = SceneSize(40f.sceneUnit, 10f.sceneUnit)
        body.followShapeChanges()

        val built = PhysicsBody(collisionMask = BoxCollisionMask(initialSize = SceneSize(40f.sceneUnit, 10f.sceneUnit)), density = 2f)
        assertEquals(built.mass, body.mass)
        assertEquals(built.inertia, body.inertia)
        assertEquals(built.invMass, body.invMass)
    }

    @Test
    fun aBodyWhoseCircleGrowsGetsHeavier() {
        val body = circle(radius = 10f)
        val mass = body.mass

        (body.collisionMask as CircleCollisionMask).radius = 20f.sceneUnit
        body.followShapeChanges()

        assertEquals(circle(radius = 20f).mass, body.mass)
        assertTrue(body.mass > mass)
    }

    @Test
    fun anImpulseRightAfterAResizeMovesTheBodyAsItsNewMassDoes() {
        val body = circle(radius = 10f)
        val grown = circle(radius = 20f)

        (body.collisionMask as CircleCollisionMask).radius = 20f.sceneUnit
        body.applyLinearImpulse(offset(1_000f, 0f))
        grown.applyLinearImpulse(offset(1_000f, 0f))

        assertEquals(grown.velocity, body.velocity)
    }

    @Test
    fun aBodyThatGrowsKeepsItsSpeed() {
        val body = circle(radius = 10f).apply { velocity = offset(50f, 0f) }

        (body.collisionMask as CircleCollisionMask).radius = 20f.sceneUnit
        body.followShapeChanges()

        assertEquals(offset(50f, 0f), body.velocity)
    }

    @Test
    fun anEllipsesBodyWeighsWhatItsAreaDoesAndFollowsItsSize() {
        val mask = EllipseCollisionMask(initialSize = SceneSize(200f.sceneUnit, 80f.sceneUnit))
        val body = PhysicsBody(collisionMask = mask, density = 2f)
        assertEquals((PI * 100 * 40 * 2).toFloat(), body.mass, absoluteTolerance = 2f)

        mask.size = SceneSize(100f.sceneUnit, 80f.sceneUnit)
        body.followShapeChanges()

        assertEquals((PI * 50 * 40 * 2).toFloat(), body.mass, absoluteTolerance = 2f)
    }

    @Test
    fun aStaticBodyStaysStaticWhenItsShapeChanges() {
        val madeStatic = circle(radius = 10f).apply { setStatic() }
        val weightless = circle(radius = 10f, density = 0f)

        listOf(madeStatic, weightless).forEach { body ->
            (body.collisionMask as CircleCollisionMask).radius = 30f.sceneUnit
            body.followShapeChanges()
            assertEquals(0f, body.mass)
            assertEquals(0f, body.invMass)
        }
    }

    private fun circle(radius: Float, density: Float = 1f) = PhysicsBody(
        collisionMask = CircleCollisionMask(initialRadius = radius.sceneUnit),
        density = density,
    )

    private fun box() = PhysicsBody(
        collisionMask = BoxCollisionMask(initialSize = SceneSize(20f.sceneUnit, 20f.sceneUnit)),
    )

    private fun offset(x: Float, y: Float) = SceneOffset(x.sceneUnit, y.sceneUnit)
}

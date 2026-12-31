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
import com.pandulapeter.kubriko.actor.traits.Group
import com.pandulapeter.kubriko.collision.implementation.RotationMatrix
import com.pandulapeter.kubriko.collision.mask.BoxCollisionMask
import com.pandulapeter.kubriko.collision.mask.CircleCollisionMask
import com.pandulapeter.kubriko.collision.mask.ComplexCollisionMask
import com.pandulapeter.kubriko.helpers.extensions.length
import com.pandulapeter.kubriko.helpers.extensions.rad
import com.pandulapeter.kubriko.helpers.extensions.scalar
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.physics.joints.Joint
import com.pandulapeter.kubriko.physics.joints.JointToBody
import com.pandulapeter.kubriko.physics.joints.JointToPoint
import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.applyAsOneBatch
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import com.pandulapeter.kubriko.types.SceneUnit
import org.junit.Assume
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Adds, removes, and brings back random bodies and joints in two instances that share them. Each tick has to do exactly, to the last
 * bit, what a new instance does with copies of what is in the scene, so nothing of what left, or of how it was before, may be kept.
 * `KUBRIKO_STRESS=1` tries many more seeds; a failure message starts with the one that reproduces it.
 */
class PhysicsMembershipRandomTest {

    /** Which bodies a joint is attached to, so that it can be copied along with them. */
    private class Rope(val first: Int, val second: Int?, val point: SceneOffset, val length: Float, val canGoSlack: Boolean) {
        fun attach(crates: List<Crate>): Joint = if (second == null) {
            JointToPoint(crates[first].physicsBody, point, length.sceneUnit, 20f, 0.5f, canGoSlack, SceneOffset.Zero)
        } else {
            JointToBody(crates[first].physicsBody, crates[second].physicsBody, length.sceneUnit, 20f, 0.5f, canGoSlack, SceneOffset.Zero, SceneOffset.Zero)
        }
    }

    private class Bundle(override var actors: List<Actor>) : Group

    private fun check(seed: Int) {
        val random = Random(seed)
        fun place() = SceneOffset((random.nextFloat() * 250).sceneUnit, (random.nextFloat() * 250).sceneUnit)
        fun size() = SceneSize((10 + random.nextFloat() * 40).sceneUnit, (10 + random.nextFloat() * 40).sceneUnit)
        fun radius() = (5 + random.nextFloat() * 20).sceneUnit
        val crates = List(16) { index ->
            val mask = if (random.nextBoolean()) CircleCollisionMask(initialPosition = place(), initialRadius = radius()) else BoxCollisionMask(initialPosition = place(), initialSize = size())
            Crate(PhysicsBody(mask, density = if (index < 3) 0f else 1f, restitution = random.nextFloat(), linearDampening = if (index % 5 == 0) 0.01f else 0f))
        }
        val ropes = List(6) {
            val first = random.nextInt(crates.size)
            Rope(first, listOf(null, (first + 1 + random.nextInt(crates.size - 1)) % crates.size).random(random), place(), random.nextFloat() * 60, random.nextBoolean())
        }
        val ropeActors = ropes.map { RopeActor(it.attach(crates)) }
        val bundles = List(3) { Bundle(emptyList()) }
        val parts: List<Actor> = crates + ropeActors
        // One more that holds the body of another.
        val everyone = parts + bundles + Crate(crates[5].physicsBody)
        val instances = List(2) { newPhysicsScene() }
        try {
            fun ManualKubriko.change() {
                val actors = List(1 + random.nextInt(6)) { everyone.random(random) }
                when (random.nextInt(10)) {
                    0 -> actorManager.removeAll()
                    in 1..5 -> actorManager.add(actors)
                    6 -> {
                        actorManager.remove(actors)
                        actorManager.add(actors)
                    }
                    else -> actorManager.remove(actors)
                }
            }
            repeat(ROUND_COUNT) { round ->
                val name = "Seed $seed, round $round"
                bundles.random(random).actors = List(random.nextInt(8)) { parts.random(random) }
                instances.forEach { instance -> instance.real.actorManager.applyAsOneBatch(name) { repeat(1 + random.nextInt(3)) { instance.real.change() } } }
                instances.forEach { it.awaitLists() }
                crates.random(random).physicsBody.let { body ->
                    when (random.nextInt(8)) {
                        0 -> body.applyForce(SceneOffset((random.nextFloat() * 9_000).sceneUnit, 0f.sceneUnit), SceneOffset.Down)
                        1 -> if (body.invMass != 0f) body.applyLinearImpulse(SceneOffset(0f.sceneUnit, (random.nextFloat() * -9_000).sceneUnit))
                        2 -> if (body.invMass != 0f) {
                            body.position = place()
                            body.velocity = SceneOffset.Zero
                        }
                        3 -> when (val mask = body.collisionMask) {
                            is CircleCollisionMask -> mask.radius = radius()
                            is BoxCollisionMask -> mask.size = size()
                            else -> Unit
                        }
                        4 -> body.velocity = SceneOffset.Zero
                        5 -> body.force = SceneOffset.Zero
                        6 -> {
                            body.angularVelocity = SceneUnit.Zero
                            body.torque = SceneUnit.Zero
                        }
                        else -> body.density = if (body.invMass == 0f) 1f else 0f
                    }
                }
                instances.shuffled(random).forEach { instance ->
                    val copies = crates.map { Crate(it.physicsBody.copy()) }
                    val copiedRopes = ropes.map { RopeActor(it.attach(copies)) }
                    val copiedScene = instance.scene.mapNotNull { actor ->
                        when (actor) {
                            is Crate -> copies[crates.indexOfFirst { it.physicsBody === actor.physicsBody }]
                            is RopeActor -> copiedRopes[ropeActors.indexOfFirst { it === actor }]
                            else -> null
                        }
                    }
                    val before = crates.map { it.physicsBody.state() }
                    val delta = 1 + random.nextInt(if (random.nextBoolean()) 20 else 128)
                    val isPaused = random.nextInt(5) == 0
                    if (isPaused) instance.pause()
                    val speed = listOf(0f, 0.1f, 1f, 1f, 1f, 3f).random(random)
                    instance.physicsManager.simulationSpeed.value = speed
                    val reference = newPhysicsScene(copiedScene)
                    try {
                        reference.awaitLists()
                        reference.physicsManager.simulationSpeed.value = speed
                        reference.uncoveredTimeInMilliseconds = instance.uncoveredTimeInMilliseconds
                        if (isPaused) reference.pause()
                        reference.real.tick(delta)
                    } finally {
                        reference.real.dispose()
                    }
                    instance.real.tick(delta)
                    if (isPaused) instance.resume()
                    crates.forEachIndexed { index, crate ->
                        assertEquals(copies[index].physicsBody.state(), crate.physicsBody.state(), "$name: body $index")
                        if (instance.scene.none { it is Crate && it.physicsBody === crate.physicsBody }) {
                            assertEquals(before[index], crate.physicsBody.state(), "$name: body $index, which isn't in the scene")
                        }
                    }
                }
            }
        } finally {
            instances.forEach { it.real.dispose() }
        }
    }

    private fun PhysicsBody.copy(): PhysicsBody {
        val mask: ComplexCollisionMask = when (val mask = collisionMask) {
            is CircleCollisionMask -> CircleCollisionMask(initialPosition = mask.position, initialRadius = mask.radius)
            is BoxCollisionMask -> BoxCollisionMask(initialPosition = mask.position, initialSize = mask.size, initialRotation = mask.rotation)
            else -> error("Unknown mask")
        }
        return PhysicsBody(
            collisionMask = mask,
            position = position,
            rotation = rotation,
            velocity = velocity,
            force = force,
            density = density,
            torque = torque,
            restitution = restitution,
            angularVelocity = angularVelocity,
            linearDampening = linearDampening,
        ).also { copy ->
            // Slow motion keeps speeds that are too low to count at a usual one, and what rounding took from the position and the rotation.
            copy.onStepStarted(share = 0f)
            copy.velocity = velocity
            copy.angularVelocity = angularVelocity
            copy.onStepStarted(share = stepScale)
            roundedOffFields.forEach { it.setDouble(copy, it.getDouble(this)) }
        }
    }

    private val roundedOffFields = PhysicsBody::class.java.declaredFields.filter { it.name.startsWith("roundedOff") }.onEach { it.isAccessible = true }

    @Test
    fun aSceneThatChangedIsSimulatedLikeANewOneAndWhatIsNotInItIsLeftAlone() = (0 until 12).forEach(::check)

    @Test
    fun aSceneThatChangedIsSimulatedLikeANewOneAndWhatIsNotInItIsLeftAloneForManySeeds() {
        Assume.assumeTrue(System.getenv("KUBRIKO_STRESS") == "1")
        val firstSeed = Random.nextInt(1_000_000)
        println("Bodies come and go with the seeds from $firstSeed")
        repeat(300) { check(firstSeed + it) }
    }

    @Test
    fun aBodyThatComesBackIsNotFlungAwayByTheRopeLeftInTheScene() {
        val instance = newPhysicsScene(hasGravity = false)
        instance.real.use { kubriko ->
            val anchor = Crate(PhysicsBody(CircleCollisionMask(initialPosition = SceneOffset.Zero, initialRadius = 10f.sceneUnit), density = 0f))
            val ball = Crate(PhysicsBody(CircleCollisionMask(initialPosition = SceneOffset(60f.sceneUnit, 0f.sceneUnit), initialRadius = 10f.sceneUnit)))
            val rope = RopeActor(JointToBody(anchor.physicsBody, ball.physicsBody, 50f.sceneUnit, 2_000f, 0.0001f, false, SceneOffset.Zero, SceneOffset.Zero))
            kubriko.actorManager.add(anchor, rope)
            instance.awaitLists()
            kubriko.tick(count = 60)
            kubriko.actorManager.add(ball)
            instance.awaitLists()
            kubriko.tick()
            assertTrue(ball.physicsBody.position.length().raw < 120f, "One tick after it was added, the ball is at ${ball.physicsBody.position}.")
        }
    }

    @Test
    fun aBodyStillHangsFromAnAnchorThatIsNotInTheScene() = listOf(true, false).forEach { isAnchorFirst ->
        val scene = newPhysicsScene()
        scene.real.use { kubriko ->
            val anchor = circle(x = 0f)
            val ball = circle(x = 60f)
            val (first, second) = if (isAnchorFirst) anchor to ball else ball to anchor
            kubriko.actorManager.add(RopeActor(JointToBody(first, second, 50f.sceneUnit, 20f, 0.5f, false, SceneOffset.Zero, SceneOffset.Zero)))
            kubriko.actorManager.add(Crate(ball))
            scene.awaitLists()

            repeat(600) {
                kubriko.tick()
                assertTrue(ball.position.length().raw < 300f, "The ball fell to ${ball.position}, the anchor first: $isAnchorFirst")
            }

            assertEquals(SceneOffset.Zero, anchor.position)
            assertEquals(SceneOffset.Zero, anchor.velocity)
        }
    }

    /**
     * How far from the place it is attached to a lamp hangs on each of the last ticks. The game moves that place up or down at [speed], by moving
     * the anchor, or by turning it if [isTurned], with the place at the end of a long arm.
     */
    private fun distancesOfLamp(speed: Float, isTurned: Boolean, isAnchorInScene: Boolean, isAnchorFirst: Boolean): List<Float> {
        val scene = newPhysicsScene()
        return scene.real.use { kubriko ->
            val anchor = circle(x = 0f).apply {
                if (isAnchorInScene) density = 0f
                if (isTurned) angularVelocity = (speed / ARM_LENGTH).sceneUnit else velocity = SceneOffset(0f.sceneUnit, speed.sceneUnit)
            }
            val arm = if (isTurned) SceneOffset(ARM_LENGTH.sceneUnit, 0f.sceneUnit) else SceneOffset.Zero
            val lamp = PhysicsBody(CircleCollisionMask(initialPosition = arm + SceneOffset(0f.sceneUnit, 62f.sceneUnit), initialRadius = 10f.sceneUnit))
            lamp.velocity = SceneOffset(0f.sceneUnit, speed.sceneUnit)
            val joint = if (isAnchorFirst) {
                JointToBody(anchor, lamp, 50f.sceneUnit, 30f, 80f, false, arm, SceneOffset.Zero)
            } else {
                JointToBody(lamp, anchor, 50f.sceneUnit, 30f, 80f, false, SceneOffset.Zero, arm)
            }
            kubriko.actorManager.add(Crate(lamp), RopeActor(joint))
            if (isAnchorInScene) kubriko.actorManager.add(Crate(anchor))
            scene.awaitLists()
            List(120) {
                anchor.position += anchor.velocity.scalar(0.16f)
                anchor.rotation += (anchor.angularVelocity * 0.16f).raw.rad
                anchor.collisionMask.position = anchor.position
                kubriko.tick()
                (lamp.position - anchor.position - RotationMatrix(anchor.rotation).times(arm)).length().raw
            }.takeLast(60)
        }
    }

    @Test
    fun aLampHangsStillFromAPlatformThatTheGameMoves() = checkLampHangsStill(isTurned = false)

    @Test
    fun aLampHangsStillFromAnArmThatTheGameTurns() = checkLampHangsStill(isTurned = true)

    private fun checkLampHangsStill(isTurned: Boolean) = listOf(true, false).forEach { isAnchorInScene ->
        listOf(true, false).forEach { isAnchorFirst ->
            val distanceAtRest = distancesOfLamp(speed = 0f, isTurned, isAnchorInScene, isAnchorFirst).last()
            listOf(-10f, 10f).forEach { speed ->
                val distances = distancesOfLamp(speed, isTurned, isAnchorInScene, isAnchorFirst)
                val name = "At a speed of $speed, the anchor in the scene: $isAnchorInScene, and first: $isAnchorFirst"
                assertEquals(distances.last(), distances.first(), 0.1f, "$name: the lamp still moves")
                // The anchor moves a step ahead of the lamp.
                assertEquals(distanceAtRest, distances.last(), 2f, "$name: the distance of the lamp")
            }
        }
    }

    @Test
    fun aRopeDoesNotGatherSpeedWhileTheWorldIsFrozen() {
        val instance = newPhysicsScene(hasGravity = false)
        instance.real.use { kubriko ->
            instance.physicsManager.simulationSpeed.value = 0f
            val ball = Crate(PhysicsBody(CircleCollisionMask(initialPosition = SceneOffset(60f.sceneUnit, 0f.sceneUnit), initialRadius = 10f.sceneUnit)))
            kubriko.actorManager.add(ball, RopeActor(JointToPoint(ball.physicsBody, SceneOffset.Zero, 50f.sceneUnit, 2_000f, 0.0001f, false, SceneOffset.Zero)))
            instance.awaitLists()
            val speeds = List(3) {
                kubriko.tick(count = 60)
                ball.physicsBody.velocity.x.raw
            }
            instance.physicsManager.simulationSpeed.value = 1f
            kubriko.tick()
            assertEquals(listOf(0f, 0f, 0f), speeds, "Speeds after each second at simulation speed 0; one tick after going on it is at ${ball.physicsBody.position}")
        }
    }

    @Test
    fun aRopesEndFollowsABodyThatIsMovedWhileTheWorldIsFrozen() {
        val scene = newPhysicsScene()
        scene.real.use { kubriko ->
            scene.physicsManager.simulationSpeed.value = 0f
            val ball = circle(x = 60f)
            val rope = JointToPoint(ball, SceneOffset.Zero, 50f.sceneUnit, 20f, 0.5f, false, SceneOffset.Zero)
            kubriko.actorManager.add(Crate(ball), RopeActor(rope))
            scene.awaitLists()

            ball.position = SceneOffset(80f.sceneUnit, 0f.sceneUnit)
            kubriko.tick()

            assertEquals(ball.position, rope.object1AttachmentPoint)
        }
    }

    @Test
    fun bothEndsOfAJointFollowBodiesThatAreMovedWhileTheWorldIsFrozen() = listOf(true, false).forEach { isMovedFirst ->
        val scene = newPhysicsScene()
        scene.real.use { kubriko ->
            scene.physicsManager.simulationSpeed.value = 0f
            val moved = circle(x = 60f)
            val other = circle(x = 0f)
            val (first, second) = if (isMovedFirst) moved to other else other to moved
            val joint = JointToBody(first, second, 50f.sceneUnit, 20f, 0.5f, false, SceneOffset.Zero, SceneOffset.Zero)
            kubriko.actorManager.add(Crate(moved), Crate(other), RopeActor(joint))
            scene.awaitLists()

            moved.position = SceneOffset(80f.sceneUnit, 0f.sceneUnit)
            kubriko.tick()

            assertEquals((80f - 50f) * 20f, joint.calculateTension().raw, "The moved body first: $isMovedFirst")
        }
    }

    @Test
    fun aForceOnAStaticBodyIsClearedAfterTheTickToo() {
        val instance = newPhysicsScene(hasGravity = false)
        instance.real.use { kubriko ->
            val wind = SceneOffset(1_000f.sceneUnit, 0f.sceneUnit)
            val crate = Crate(PhysicsBody(CircleCollisionMask(initialPosition = SceneOffset.Zero, initialRadius = 10f.sceneUnit), density = 0f))
            kubriko.actorManager.add(crate)
            instance.awaitLists()
            repeat(300) {
                crate.physicsBody.applyForce(wind, SceneOffset.Down)
                kubriko.tick()
            }
            crate.physicsBody.density = 1f
            kubriko.tick()
            assertEquals(0f, crate.physicsBody.velocity.x.raw, "Speed of a body that nothing pushes any more since it was made movable")
            assertEquals(0f, crate.physicsBody.angularVelocity.raw, "Spin of a body that nothing turns any more since it was made movable")
        }
    }

    @Test
    fun aForceSetBeforeABodyIsAddedIsApplied() {
        val instance = newPhysicsScene(hasGravity = false)
        instance.real.use { kubriko ->
            val ball = circle(x = 0f).apply { applyForce(SceneOffset(1_000f.sceneUnit, 0f.sceneUnit)) }
            kubriko.actorManager.add(Crate(ball))
            instance.awaitLists()
            kubriko.tick()
            assertTrue(ball.velocity.x.raw > 0f, "The ball moves at ${ball.velocity}")
        }
    }

    @Test
    fun aBodyAddedInTheMiddleOfATickHasItsForceAppliedForTheWholeNextOne() {
        val instance = newPhysicsScene(hasGravity = false)
        instance.real.use { kubriko ->
            val push = SceneOffset(1_000f.sceneUnit, 0f.sceneUnit)
            val present = circle(x = 1_000f)
            val newcomer = circle(x = 5_000f)
            kubriko.actorManager.add(Crate(present))
            instance.awaitLists()
            kubriko.tick()
            var isAdded = false
            instance.beforeStep(2) {
                newcomer.applyForce(push)
                kubriko.actorManager.add(Crate(newcomer))
                instance.awaitLists()
                isAdded = true
            }

            present.applyForce(push)
            kubriko.tick(32)
            assertTrue(isAdded, "Nothing was added during the tick.")
            kubriko.tick(32)

            assertTrue(present.velocity.x.raw > 0f)
            assertEquals(present.velocity, newcomer.velocity)
        }
    }

    @Test
    fun aBodyThatTwoActorsHoldFallsLikeAnyOther() {
        val instance = newPhysicsScene()
        instance.real.use { kubriko ->
            val alone = Crate(PhysicsBody(CircleCollisionMask(initialPosition = SceneOffset.Zero, initialRadius = 10f.sceneUnit)))
            val shared = Crate(PhysicsBody(CircleCollisionMask(initialPosition = SceneOffset(500f.sceneUnit, 0f.sceneUnit), initialRadius = 10f.sceneUnit)))
            kubriko.actorManager.add(alone, shared, Crate(shared.physicsBody))
            instance.awaitLists()
            kubriko.tick(count = 10)
            assertEquals(alone.physicsBody.position.y, shared.physicsBody.position.y)
        }
    }

    private fun circle(x: Float) = PhysicsBody(CircleCollisionMask(initialPosition = SceneOffset(x.sceneUnit, 0f.sceneUnit), initialRadius = 10f.sceneUnit))

    private companion object {
        const val ROUND_COUNT = 30
        const val ARM_LENGTH = 500f
    }
}

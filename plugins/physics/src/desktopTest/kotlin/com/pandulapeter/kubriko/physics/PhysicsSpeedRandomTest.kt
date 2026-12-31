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

import com.pandulapeter.kubriko.collision.mask.CircleCollisionMask
import com.pandulapeter.kubriko.helpers.extensions.length
import com.pandulapeter.kubriko.helpers.extensions.scalar
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.physics.joints.Joint
import com.pandulapeter.kubriko.physics.joints.JointToBody
import com.pandulapeter.kubriko.physics.joints.JointToPoint
import com.pandulapeter.kubriko.types.SceneOffset
import org.junit.Assume
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Plays random ropes, chains, pendulums, and motors at different simulation speeds, for as much simulated time, and expects them to take
 * the same path. The integration is of the first order, so a path is as far from the exact one as its steps are long. The one at a speed of
 * 0.02 stands in for the exact one, and every other speed has to stay as near to it as the speed of 1 does, whose steps are the longest.
 * `KUBRIKO_STRESS=1` tries many more seeds; a failure message starts with the one that reproduces it.
 */
class PhysicsSpeedRandomTest {

    /** Bodies on joints that are the same for the same [seed], but start [nudge] away. They are particles, which pass through each other. */
    private class Machine(seed: Int, nudge: SceneOffset = SceneOffset.Zero, isDampened: Boolean = true) {
        private val random = Random(seed)
        private val kind = Kind.entries.random(random)
        private val spring = 5 + random.nextFloat() * 55
        private val dampening = random.nextFloat() * if (isDampened) 20 else 0
        private val canGoSlack = random.nextBoolean()
        val bodies = List(if (kind == Kind.CHAIN || kind == Kind.ROPE) 2 + random.nextInt(5) else 1) { index ->
            newBody(x = 60f * (index + 1) + nudge.x.raw, y = random.nextFloat() * 10 + nudge.y.raw).apply {
                velocity = offset(random.nextFloat() * 20 - 10, random.nextFloat() * 20 - 10)
            }
        }
        private val joints = bodies.mapIndexed { index, body ->
            val attachment = if (kind == Kind.ROPE) SceneOffset.Zero else offset(-10f, 0f)
            if (index == 0) {
                JointToPoint(body, SceneOffset.Zero, 40f.sceneUnit, spring, dampening, canGoSlack, attachment)
            } else {
                JointToBody(bodies[index - 1], body, 40f.sceneUnit, spring, dampening, canGoSlack, if (kind == Kind.ROPE) SceneOffset.Zero else offset(10f, 0f), attachment)
            }
        }
        private val scene = newPhysicsScene(bodies.map { Crate(it) } + joints.map { RopeActor(it) })

        /** The places of the bodies whenever another [CHECKPOINT_IN_STEPS] steps' time of the speed of 1 has passed, at a speed that [speedOf] tells. */
        fun path(checkpointCount: Int = CHECKPOINT_COUNT, speedOf: (checkpoint: Int) -> Float): List<List<SceneOffset>> = scene.real.use { kubriko ->
            scene.awaitLists()
            List(checkpointCount) { checkpoint ->
                val speed = speedOf(checkpoint)
                scene.physicsManager.simulationSpeed.value = speed
                repeat(round(CHECKPOINT_IN_STEPS / abs(speed)).toInt()) {
                    // Weak enough not to turn by more than a radian in a step in the end, which no length of steps could follow.
                    if (kind == Kind.MOTOR) bodies.first().torque = 5_000f.sceneUnit
                    kubriko.tick()
                }
                bodies.map { it.position }
            }
        }

        override fun toString() = "$kind of ${bodies.size}, spring $spring, dampening $dampening, slack $canGoSlack"
    }

    private enum class Kind { PENDULUM, ROPE, CHAIN, MOTOR }

    /**
     * Tells what is wrong with the paths of a machine, if anything. Plays forwards or, with a [direction] of -1, backwards: without dampening
     * there, which would give a machine more and more energy.
     */
    private fun problemOf(seed: Int, direction: Int = 1): String? {
        val isDampened = direction > 0
        val exact = Machine(seed, isDampened = isDampened).path { 0.02f * direction }
        val machine = Machine(seed, isDampened = isDampened)
        val usualError = farthest(exact, machine.path { 1f * direction })
        val random = Random(seed)
        // Steps that get longer or shorter in the middle of a swing give it some energy or take some, in proportion to their length, so these are short.
        val changingSpeeds = List(4) { SPEEDS.random(random) / 20 }
        val errors = SPEEDS.associate { speed -> "$speed" to farthest(exact, Machine(seed, isDampened = isDampened).path { speed * direction }) } +
            ("changing" to farthest(exact, Machine(seed, isDampened = isDampened).path { changingSpeeds[it * changingSpeeds.size / CHECKPOINT_COUNT] * direction }))
        println("Seed $seed, direction $direction, $machine: $usualError at 1, $errors")
        // The error at 1 may be small by chance, so it is worked out from those at the lower speeds as well.
        val expectedError = maxOf(usualError, errors.getValue("0.5") * 2, errors.getValue("0.25") * 4)
        val limit = expectedError * 3f + 2f
        val farthestSpeed = errors.maxBy { it.value }
        if (farthestSpeed.value <= limit) return null
        // Now and then a machine is on the edge of two paths, and the least error makes it take the other one: a rope just goes slack or not, or
        // one that can't passes its end on this side or the other, where it pushes the most.
        val nudgedError = NUDGES.maxOf { nudge -> farthest(exact, Machine(seed, nudge, isDampened).path { 0.02f * direction }) }
        println("Seed $seed is over the limit of $limit, and a nudge moves it by $nudgedError")
        if (farthestSpeed.value <= nudgedError * 2f) return null
        return "Seed $seed, direction $direction, $machine, at a speed of ${farthestSpeed.key}: ${farthestSpeed.value} from the exact path, $expectedError expected at 1, and $nudgedError if nudged"
    }

    private fun farthest(first: List<List<SceneOffset>>, second: List<List<SceneOffset>>) =
        first.zip(second).maxOf { (one, other) -> one.zip(other).maxOf { (a, b) -> (a - b).length().raw } }

    @Test
    fun jointsTakeTheSamePathAtAnySpeed() = assertEquals(emptyList(), (0 until 16).mapNotNull { problemOf(it) })

    @Test
    fun jointsTakeTheSamePathBackwardsAtAnySpeed() = assertEquals(emptyList(), (0 until 16).mapNotNull { problemOf(it, direction = -1) })

    @Test
    fun jointsTakeTheSamePathAtAnySpeedForManySeeds() {
        Assume.assumeTrue(System.getenv("KUBRIKO_STRESS") == "1")
        val firstSeed = Random.nextInt(1_000_000)
        println("Joints are played with the seeds from $firstSeed")
        val problems = (0 until 200).mapNotNull { problemOf(firstSeed + it, direction = if (it % 4 == 0) -1 else 1) }
        // One machine in some twenty thousand is on an edge that none of the nudges takes it over.
        assertTrue(problems.size <= 1, problems.joinToString("\n"))
    }

    @Test
    fun jointsTakeTheSamePathAThousandTimesSlower() = (0 until 4).forEach { seed ->
        val usual = Machine(seed).path(checkpointCount = 4) { 1f }
        val exact = Machine(seed).path(checkpointCount = 4) { 0.02f }
        val slow = farthest(exact, Machine(seed).path(checkpointCount = 4) { 0.001f })
        assertTrue(slow <= farthest(exact, usual) + 0.5f, "Seed $seed: $slow from the exact path, and ${farthest(exact, usual)} at 1")
    }

    /** What a rope does to a weight that falls into it, compared to what the laws of physics say rather than to another speed. */
    @Test
    fun aWeightThatFallsIntoARopeIsHeldAsWellAtAnySpeed() = listOf(1f, 3f, 4f, 0.1f, 0.01f, 0.001f).forEach { speed ->
        val body = newBody(x = 0f, y = 50f)
        val spring = 20f
        val scene = newPhysicsScene(listOf(Crate(body), RopeActor(JointToPoint(body, SceneOffset.Zero, 50f.sceneUnit, spring, 0f, true, SceneOffset.Zero))))
        scene.real.use { kubriko ->
            scene.awaitLists()
            scene.physicsManager.simulationSpeed.value = speed
            // The force of the spring is the impulse of a usual step divided by its time.
            val lowest = 9.81f * body.mass * 0.16f / spring
            val highestSpeed = lowest * sqrt(spring / 0.16f / body.mass)
            var farthest = 0f
            var fastest = 0f
            repeat(round(200 / speed).toInt()) {
                kubriko.tick()
                farthest = maxOf(farthest, body.position.y.raw - 50f)
                fastest = maxOf(fastest, body.velocity.length().raw)
            }
            assertEquals(lowest * 2, farthest, lowest * 0.1f, "How far it falls at a speed of $speed")
            assertEquals(highestSpeed, fastest, highestSpeed * 0.1f, "How fast it gets at a speed of $speed")
        }
    }

    @Test
    fun aChainAtRestStaysWhereItIsWhenTheSpeedChanges() {
        val bodies = List(4) { newBody(x = 40f * (it + 1), y = 0f) }
        val joints = bodies.mapIndexed { index, body ->
            if (index == 0) {
                JointToPoint(body, SceneOffset.Zero, 40f.sceneUnit, 60f, 80f, true, offset(3f, -8f))
            } else {
                JointToBody(bodies[index - 1], body, 40f.sceneUnit, 60f, 80f, true, offset(3f, 8f), offset(3f, -8f))
            }
        }
        val scene = newPhysicsScene(bodies.map { Crate(it) } + joints.map { RopeActor(it) })
        scene.real.use { kubriko ->
            scene.awaitLists()
            kubriko.tick(count = 60_000)
            val positions = bodies.map { it.position }
            listOf(0.5f, 0.01f, 3.3f, 0.1f, 1f).forEach { speed ->
                scene.physicsManager.simulationSpeed.value = speed
                kubriko.tick(count = 5_000)
                val distance = farthest(listOf(positions), listOf(bodies.map { it.position }))
                assertTrue(distance < 0.1f, "At a speed of $speed, it moved by $distance.")
            }
        }
    }

    @Test
    fun twoAndFourTimesTheSpeedAreTheSameToTheLastBit() = (0 until 8).forEach { seed ->
        val usual = Machine(seed).path { 1f }
        listOf(2f, 4f).forEach { speed -> assertEquals(usual, Machine(seed).path { speed }, "Seed $seed, at a speed of $speed") }
    }

    /** The steps get longer there, so the paths differ, but what holds together at 1 has to go on doing so. */
    @Test
    fun jointsHoldAtSpeedsAboveFour() = (0 until 24).forEach { seed ->
        fun reach(speed: Float) = Machine(seed).path(checkpointCount = 150) { speed }.maxOf { places -> places.maxOf { it.length().raw } }
        val usualReach = reach(1f)
        val reaches = listOf(5f, 6f, 8f, 12f).associateWith(::reach)
        println("Seed $seed, ${Machine(seed)} reaches $usualReach at 1, $reaches")
        // Gravity pulls for longer in a step while a joint gives as much as in a usual one, so it stretches by as many times more.
        reaches.forEach { (speed, reach) -> assertTrue(reach <= usualReach * speed / 2, "Seed $seed, ${Machine(seed)}: $reach at a speed of $speed, and $usualReach at 1") }
    }

    @Test
    fun aDragTakesAtMostTheWholeVelocityInAStep() = listOf(0.1f, 0.5f, 0.6f, 0.9f, 0.999f, 1f, 1.001f, 1.5f, 3f).forEach { lostPart ->
        val body = newBody(x = 0f, y = 0f).apply {
            velocity = offset(300f, -400f)
            linearDampening = lostPart * mass / (500f * 0.16f)
        }
        val scene = newPhysicsScene(listOf(Crate(body)), hasGravity = false)
        scene.real.use { kubriko ->
            scene.awaitLists()
            kubriko.tick()
            val expected = offset(300f, -400f).scalar((1f - lostPart).coerceAtLeast(0f))
            assertTrue((body.velocity - expected).length().raw < 0.11f, "A drag of $lostPart of the velocity leaves ${body.velocity} of it.")
        }
    }

    /** A drag that takes more than the velocity in a step would turn the body around, faster than before. */
    @Test
    fun aDragOnlySlowsABodyDownAtAnySpeed() = listOf(0.1f, 1f, 3f, 5f, 8f, 100f).forEach { speed ->
        listOf(1f, 30f, 3_000f).forEach { velocity ->
            val body = newBody(x = 0f, y = 0f).apply {
                linearDampening = 100f
                this.velocity = offset(velocity, 0f)
            }
            val scene = newPhysicsScene(listOf(Crate(body)), hasGravity = false)
            scene.real.use { kubriko ->
                scene.awaitLists()
                scene.physicsManager.simulationSpeed.value = speed
                repeat(300) {
                    val before = body.velocity.x.raw
                    kubriko.tick()
                    assertTrue(body.velocity.x.raw in 0f..before, "At a speed of $speed, a velocity of $before becomes ${body.velocity.x}.")
                }
            }
        }
    }

    @Test
    fun aPendulumGoesBackTheWayItCameAtANegativeSpeed() {
        val body = newBody(x = 60f, y = 0f)
        val rope: Joint = JointToPoint(body, SceneOffset.Zero, 40f.sceneUnit, 20f, 0f, false, SceneOffset.Zero)
        val scene = newPhysicsScene(listOf(Crate(body), RopeActor(rope)))
        scene.real.use { kubriko ->
            scene.awaitLists()
            scene.physicsManager.simulationSpeed.value = 0.1f
            val path = List(100) {
                kubriko.tick(count = 10)
                body.position
            }
            scene.physicsManager.simulationSpeed.value = -0.1f
            path.reversed().drop(1).forEach { position ->
                kubriko.tick(count = 10)
                assertTrue((position - body.position).length().raw < 2f, "The body was at $position, and comes back to ${body.position}.")
            }
        }
    }

    @Test
    fun aBodyFallsInTheSlowestMotion() = listOf(0.05f, 0.01f, 0.001f).forEach { speed ->
        val body = newBody(x = 0f, y = 10_000f)
        val scene = newPhysicsScene(listOf(Crate(body)))
        scene.real.use { kubriko ->
            scene.awaitLists()
            scene.physicsManager.simulationSpeed.value = speed
            // Ten units of time, of 100 ms each.
            kubriko.tick(count = round(1_000 / speed / 16).toInt())
            assertEquals(98.1f, body.velocity.y.raw, 1f, "Velocity at a speed of $speed")
            assertEquals(10_000f + 490.5f, body.position.y.raw, 8f, "Position at a speed of $speed")
        }
    }

    /** One push makes a usual step 9.81 * 0.16 faster, the other one barely as much as it takes to move at all. */
    @Test
    fun aDampenedBodyIsPushedAsFastInSlowMotion() = listOf(9.81f, 0.7f).forEach { acceleration ->
        listOf(1f, 0.1f, 0.01f).forEach { speed ->
            val body = newBody(x = 0f, y = 0f).apply { linearDampening = 1f }
            val scene = newPhysicsScene(listOf(Crate(body)), hasGravity = false)
            scene.real.use { kubriko ->
                scene.awaitLists()
                scene.physicsManager.simulationSpeed.value = speed
                repeat(round(60 / speed).toInt()) {
                    body.force = offset(acceleration * body.mass, 0f)
                    kubriko.tick()
                }
                val fastest = sqrt(acceleration * body.mass)
                assertEquals(fastest * tanh(acceleration * 9.6f / fastest), body.velocity.x.raw, fastest * 0.02f, "Pushed by $acceleration at a speed of $speed")
            }
        }
    }

    @Test
    fun aDampenedBodyStopsAfterAsMuchSimulatedTimeAtAnySpeed() {
        val times = listOf(1f, 2f, 0.5f, 0.1f, 0.01f).associateWith { speed ->
            val body = newBody(x = 0f, y = 0f).apply {
                linearDampening = 100f
                velocity = offset(5f, 0f)
            }
            val scene = newPhysicsScene(listOf(Crate(body)), hasGravity = false)
            scene.real.use { kubriko ->
                scene.awaitLists()
                scene.physicsManager.simulationSpeed.value = speed
                var tickCount = 0
                while (body.velocity != SceneOffset.Zero && tickCount * speed < 1_000) {
                    kubriko.tick()
                    tickCount++
                }
                tickCount * speed
            }
        }
        times.values.forEach { assertEquals(times.getValue(1f), it, 5f, "Usual steps' time until the body stops at each speed: $times") }
    }

    @Test
    fun slowMotionDoesNotLoseSmallMovementsFarFromTheCenter() {
        val body = newBody(x = 5_000f, y = -5_000f).apply { velocity = offset(1f, -2f) }
        val scene = newPhysicsScene(listOf(Crate(body)), hasGravity = false)
        scene.real.use { kubriko ->
            scene.awaitLists()
            scene.physicsManager.simulationSpeed.value = 0.001f
            kubriko.tick(count = 62_500)
            assertEquals(5_010f, body.position.x.raw, 0.01f)
            assertEquals(-5_020f, body.position.y.raw, 0.01f)
        }
    }

    @Test
    fun overlappingBodiesArePushedApartAsFarInSlowMotion() {
        val distances = listOf(1f, 0.1f, 0.01f).associateWith { speed ->
            val first = newBody(x = 0f, y = 0f, isParticle = false)
            val second = newBody(x = 10f, y = 0f, isParticle = false)
            val scene = newPhysicsScene(listOf(Crate(first), Crate(second)), hasGravity = false)
            scene.real.use { kubriko ->
                scene.awaitLists()
                scene.physicsManager.simulationSpeed.value = speed
                kubriko.tick(count = round(5 / speed).toInt())
                (second.position - first.position).length().raw
            }
        }
        distances.values.forEach { assertEquals(distances.getValue(1f), it, 0.05f, "Distances after five steps' time at each speed: $distances") }
    }

    private companion object {
        /** Those that a checkpoint is a whole number of ticks at. */
        val SPEEDS = listOf(0.05f, 0.1f, 0.25f, 0.5f, 0.8f, 1.5f, 2f, 3f, 4f)
        val NUDGES = listOf(-2f, -1f, -0.5f, 0.5f, 1f, 2f).flatMap { listOf(offset(it, 0f), offset(0f, it)) }
        const val CHECKPOINT_IN_STEPS = 12
        const val CHECKPOINT_COUNT = 14

        fun offset(x: Float, y: Float) = SceneOffset(x.sceneUnit, y.sceneUnit)

        fun newBody(x: Float, y: Float, isParticle: Boolean = true) = PhysicsBody(
            collisionMask = CircleCollisionMask(initialPosition = offset(x, y), initialRadius = 10f.sceneUnit),
        ).apply { this.isParticle = isParticle }
    }
}

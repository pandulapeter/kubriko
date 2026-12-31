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

import com.pandulapeter.kubriko.collision.mask.PolygonCollisionMask
import com.pandulapeter.kubriko.helpers.extensions.length
import com.pandulapeter.kubriko.helpers.extensions.rad
import com.pandulapeter.kubriko.helpers.extensions.scalar
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.physics.implementation.Arbiter
import com.pandulapeter.kubriko.physics.implementation.SweepAndPrune
import com.pandulapeter.kubriko.physics.joints.Joint
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.pow

internal class PhysicsManagerImpl(
    initialGravity: SceneOffset,
    initialSimulationSpeed: Float,
    private val penetrationCorrection: Float,
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
) : PhysicsManager(isLoggingEnabled, instanceNameForLogging) {
    private val actorManager by manager<ActorManager>()
    private val stateManager by manager<StateManager>()
    private val rigidBodies by autoInitializingLazy {
        actorManager.allActors
            .map { it.filterIsInstance<RigidBody>().map { it.physicsBody }.distinct() }
            .asStateFlow(emptyList())
    }
    private val joints by autoInitializingLazy {
        actorManager.allActors
            .map { it.filterIsInstance<JointWrapper>().map { it.physicsJoint } }
            .asStateFlow(emptyList())
    }
    private val arbiters = mutableListOf<Arbiter>()
    private val arbiterPool = ArrayList<Arbiter>()
    override val gravity = MutableStateFlow(initialGravity)
    private val actualGravity by autoInitializingLazy {
        gravity.asStateFlowOnMainThread(initialGravity)
    }
    override val simulationSpeed = MutableStateFlow(initialSimulationSpeed)

    private fun acquireArbiter(bodyA: PhysicsBody, bodyB: PhysicsBody): Arbiter = if (arbiterPool.isEmpty()) {
        Arbiter(bodyA, bodyB)
    } else {
        arbiterPool.removeAt(arbiterPool.lastIndex).also { it.reset(bodyA, bodyB) }
    }

    private val sweepAndPrune = SweepAndPrune()

    /** Real time carried between ticks by the fixed-timestep accumulator in [onUpdate]. */
    private var accumulatedTimeInMilliseconds = 0

    override fun onUpdate(deltaTimeInMilliseconds: Int) {
        if (!stateManager.isRunning.value || deltaTimeInMilliseconds <= 0) {
            return
        }
        // One snapshot for the whole tick: a body added meanwhile is neither stepped nor has its forces cleared before the next one.
        val bodies = rigidBodies.value
        val currentJoints = joints.value
        if (abs(simulationSpeed.value) < MINIMUM_SPEED) {
            freeze(bodies, currentJoints)
            return
        }
        // Fixed-timestep accumulator: the tick's real time is split into constant FIXED_TIME_STEP_IN_MILLISECONDS
        // sub-steps, each advancing simulationSpeed times that quantum, so integration stays stable at any frame rate.
        accumulatedTimeInMilliseconds += minOf(deltaTimeInMilliseconds, MAXIMUM_ACCUMULATED_DELTA_IN_MILLISECONDS)
        val speed = simulationSpeed.value
        var stepsRemaining = MAXIMUM_SUB_STEPS_PER_TICK
        var didStep = false
        while (accumulatedTimeInMilliseconds >= FIXED_TIME_STEP_IN_MILLISECONDS && stepsRemaining > 0) {
            advance(bodies, currentJoints, speed)
            accumulatedTimeInMilliseconds -= FIXED_TIME_STEP_IN_MILLISECONDS
            stepsRemaining--
            didStep = true
        }
        // Forces apply across every sub-step and are cleared once per tick, only when a step ran, so a force set
        // on a tick that ran no step survives to the one that does.
        if (didStep) {
            clearForcesAndTorques(bodies)
        }
        // Spiral-of-death guard: if the simulation is still more than a whole step behind after exhausting
        // the per-tick budget (a long stall, or a frame rate below ~7.5 FPS), drop the backlog rather than
        // letting it grow unbounded — catching it all up later would stall frames and destabilize the sim.
        if (accumulatedTimeInMilliseconds >= FIXED_TIME_STEP_IN_MILLISECONDS) {
            accumulatedTimeInMilliseconds = 0
        }
    }

    /**
     * What a tick does while no simulated time passes: nothing changes place or speed, but the masks and the joints follow the bodies that
     * the game moves, and the forces are cleared, so that a push on every frame doesn't add up to a blow for when the time goes on.
     */
    private fun freeze(bodies: List<PhysicsBody>, joints: List<Joint>) {
        syncCollisionMasksWithBodies(bodies)
        for (i in joints.indices) {
            joints[i].updateAttachmentPoints()
        }
        clearForcesAndTorques(bodies)
    }

    private fun clearForcesAndTorques(bodies: List<PhysicsBody>) {
        for (i in bodies.indices) {
            val b = bodies[i]
            b.force = SceneOffset.Zero
            b.torque = SceneUnit.Zero
        }
    }

    /**
     * Advances the simulation by one [FIXED_TIME_STEP_IN_MILLISECONDS] of real time: in several steps at a simulation speed above 1, since joints
     * and contacts are only stable in steps that aren't noticeably longer than at the usual speed.
     */
    private fun advance(bodies: List<PhysicsBody>, joints: List<Joint>, speed: Float) {
        val stepCount = ceil(abs(speed) - SPEED_TOLERANCE).toInt().coerceIn(1, MAXIMUM_STEPS_PER_TIME_STEP)
        repeat(stepCount) { step(bodies, joints, FIXED_TIME_STEP_IN_MILLISECONDS * speed / 100f / stepCount) }
    }

    /**
     * One full simulation step: recycle last step's arbiters, rebuild the contact set for the bodies'
     * current positions, integrate, then resolve penetration. Collisions are re-detected every sub-step,
     * which is what prevents tunneling when a tick is split into several steps.
     */
    private fun step(bodies: List<PhysicsBody>, joints: List<Joint>, dt: Float) {
        for (i in arbiters.indices) {
            arbiterPool.add(arbiters[i])
        }
        arbiters.clear()
        val share = (dt / USUAL_STEP_DT).coerceIn(-1f, 1f)
        for (i in bodies.indices) {
            bodies[i].onStepStarted(share)
        }
        // Integration moves the body, not its mask, so the mask is refreshed before every broad phase;
        // do not hoist this out of step(), or sub-steps would detect collisions at stale positions.
        syncCollisionMasksWithBodies(bodies)
        broadPhaseCheck(bodies)
        semiImplicit(bodies, joints, dt, share)
        val correction = penetrationCorrectionOf(scale = abs(share))
        for (i in arbiters.indices) {
            arbiters[i].penetrationResolution(correction)
        }
    }

    /** The part of an overlap to correct in a step that takes [scale] of a usual one's time, so that slow motion corrects it slower. */
    private fun penetrationCorrectionOf(scale: Float) = when {
        scale == 1f -> penetrationCorrection
        penetrationCorrection in 0f..1f -> 1f - (1f - penetrationCorrection).pow(scale)
        else -> penetrationCorrection * scale
    }

    private fun syncCollisionMasksWithBodies(bodies: List<PhysicsBody>) {
        for (i in bodies.indices) {
            val b = bodies[i]
            b.followShapeChanges()
            // Static bodies (invMass == 0) never move during the simulation, so their mask is already correct.
            if (b.invMass == 0f) {
                continue
            }
            b.collisionMask.position = b.position
            (b.collisionMask as? PolygonCollisionMask)?.rotation = b.rotation
        }
    }

    private fun semiImplicit(bodies: List<PhysicsBody>, joints: List<Joint>, dt: Float, share: Float) {
        applyForces(bodies, dt)
        applyTensions(bodies, joints, share)
        for (i in arbiters.indices) {
            arbiters[i].solve()
        }
        for (i in bodies.indices) {
            val b = bodies[i]
            if (b.invMass == 0f) {
                continue
            }
            b.stopIfTooSlow()
            b.move(b.velocity.scalar(dt))
            b.turn((b.angularVelocity * dt).raw.rad)
            // force/torque are intentionally NOT cleared per sub-step: they must apply across every sub-step
            // of the tick to stay frame-rate independent. They are cleared once per tick in onUpdate.
        }
    }

    private fun applyForces(bodies: List<PhysicsBody>, dt: Float) {
        for (i in bodies.indices) {
            val b = bodies[i]
            if (b.invMass == 0f) {
                continue
            }
            applyLinearDrag(b, dt)
            if (b.isAffectedByGravity) {
                b.velocity += actualGravity.value.scalar(dt)
            }
            b.velocity += b.force.scalar(b.invMass).scalar(dt)
            b.angularVelocity += b.torque * b.invInertia * dt
        }
    }

    /**
     * A joint's constants are those of the impulse that it gives in a usual step, so a shorter one gives only a [share] of it.
     */
    private fun applyTensions(bodies: List<PhysicsBody>, joints: List<Joint>, share: Float) {
        if (joints.isEmpty()) return
        for (i in bodies.indices) {
            bodies[i].isBeingStepped = true
        }
        for (i in joints.indices) {
            joints[i].applyTensionToSteppedBodies(share)
        }
        for (i in bodies.indices) {
            bodies[i].isBeingStepped = false
        }
    }

    private fun applyLinearDrag(body: PhysicsBody, dt: Float) {
        // Zero dampening or zero velocity produce a zero drag force (a no-op) — skipping early avoids two
        // square roots per body per sub-step in the common case.
        if (body.linearDampening == 0f) {
            return
        }
        val velocityMagnitude = body.velocity.length()
        if (velocityMagnitude == SceneUnit.Zero) {
            return
        }
        // The part of the velocity that the drag takes in this step. Above a half, as much is left as at a half: a step too long for how strong
        // the drag is would otherwise turn the body around, faster and faster until its velocity isn't a number any more.
        val lostPart = velocityMagnitude.raw * body.linearDampening * body.invMass * dt
        if (lostPart > 0.5f) {
            body.velocity = body.velocity.scalar(0.25f / lostPart)
            return
        }
        val dragForceMagnitude = velocityMagnitude * velocityMagnitude * body.linearDampening
        // Inlined normalization reusing the already computed magnitude instead of normalized(),
        // which would calculate the same square root a second time.
        val dragForceVector = SceneOffset(
            x = body.velocity.x / velocityMagnitude,
            y = body.velocity.y / velocityMagnitude,
        ).scalar(-dragForceMagnitude)
        // Integrated straight into velocity: body.force persists across the tick's sub-steps, so drag routed
        // through it would accumulate.
        body.velocity += dragForceVector.scalar(body.invMass).scalar(dt)
    }

    private fun broadPhaseCheck(bodies: List<PhysicsBody>) {
        val pairCount = sweepAndPrune.findPairs(bodies)
        for (k in 0 until pairCount) {
            narrowPhaseCheck(
                bodyA = bodies[sweepAndPrune.firstBodyIndexAt(k)],
                bodyB = bodies[sweepAndPrune.secondBodyIndexAt(k)],
            )
        }
    }

    private fun narrowPhaseCheck(bodyA: PhysicsBody, bodyB: PhysicsBody) {
        val contactQuery = acquireArbiter(bodyA, bodyB)
        contactQuery.narrowPhaseCheck()
        if (contactQuery.isColliding) {
            arbiters.add(contactQuery)
        } else {
            arbiterPool.add(contactQuery)
        }
    }

    private companion object {
        /**
         * The constant simulation step: 16 ms × the default simulationSpeed 1 / 100 is the per-step dt the
         * simulation was tuned against at 60 FPS.
         */
        const val FIXED_TIME_STEP_IN_MILLISECONDS = 16

        /** The dt of a step at the default simulationSpeed, which a joint's constants are meant for. */
        const val USUAL_STEP_DT = FIXED_TIME_STEP_IN_MILLISECONDS / 100f

        /** A simulationSpeed that a game eases to 0 goes on shrinking for long after it moves nothing, until 32 bits can't divide by it any more. */
        const val MINIMUM_SPEED = 1e-6f

        /**
         * How far a simulationSpeed may be above a whole number without taking one more step. One that a game eases to 1 often ends a little
         * above it, by what 32 bits round off, and would cost twice as much from then on.
         */
        const val SPEED_TOLERANCE = 0.001f

        /** Bounds the cost of a high simulationSpeed: above 4, the steps get longer instead of more. */
        const val MAXIMUM_STEPS_PER_TIME_STEP = 4

        /**
         * Upper bound on sub-steps per tick, bounding worst-case cost and preventing the spiral of death.
         * 8 steps cover a single ~128 ms tick, so frame rates down to ~7.5 FPS stay fully time-accurate;
         * below that the simulation degrades gracefully (runs slower) instead of becoming unstable.
         */
        const val MAXIMUM_SUB_STEPS_PER_TICK = 8

        /**
         * Any delta at or above this already runs every sub-step and then has its backlog dropped, so clamping to it
         * changes nothing except keeping the Int accumulator from overflowing on a garbage delta.
         */
        const val MAXIMUM_ACCUMULATED_DELTA_IN_MILLISECONDS = FIXED_TIME_STEP_IN_MILLISECONDS * (MAXIMUM_SUB_STEPS_PER_TICK + 1)
    }
}

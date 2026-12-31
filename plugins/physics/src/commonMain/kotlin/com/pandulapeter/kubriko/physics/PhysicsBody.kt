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

import com.pandulapeter.kubriko.collision.implementation.RotationMatrix
import com.pandulapeter.kubriko.collision.mask.CircleCollisionMask
import com.pandulapeter.kubriko.collision.mask.ComplexCollisionMask
import com.pandulapeter.kubriko.collision.mask.PolygonCollisionMask
import com.pandulapeter.kubriko.helpers.extensions.abs
import com.pandulapeter.kubriko.helpers.extensions.cross
import com.pandulapeter.kubriko.helpers.extensions.distanceTo
import com.pandulapeter.kubriko.helpers.extensions.dot
import com.pandulapeter.kubriko.helpers.extensions.length
import com.pandulapeter.kubriko.helpers.extensions.rad
import com.pandulapeter.kubriko.helpers.extensions.scalar
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.physics.implementation.lineIntersect
import com.pandulapeter.kubriko.types.AngleRadians
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sqrt

/** In radians: below it, not even the slowest turn loses more than a fraction of a percent of its speed. */
private const val EXACT_ROTATION_LIMIT = 256f

/** A body that is slower after a usual step stands still. */
private val MINIMUM_VELOCITY = 0.1f.sceneUnit

/** A body that turns slower after a usual step doesn't turn. */
private val MINIMUM_ANGULAR_VELOCITY = 0.01f.sceneUnit

/**
 * Represents a physical body in the physics simulation.
 *
 * It wraps a [ComplexCollisionMask] and adds physical properties like velocity, mass, friction, and restitution.
 *
 * @param collisionMask The collision mask that defines the shape of the body.
 * @param position The initial position of the body in the scene.
 * @param dynamicFriction The dynamic friction coefficient (for moving objects).
 * @param staticFriction The static friction coefficient (for objects at rest).
 * @param rotation The initial rotation of the body in radians.
 * @param velocity The initial velocity of the body.
 * @param force The initial force applied to the body.
 * @param density The density of the body. A density of 0 makes the body static.
 * @param torque The initial torque applied to the body.
 * @param restitution The coefficient of restitution (bounciness).
 * @param angularVelocity The initial angular velocity of the body.
 * @param linearDampening The linear dampening factor.
 * @param isAffectedByGravity Whether the body is affected by the world's gravity.
 */
class PhysicsBody(
    val collisionMask: ComplexCollisionMask,
    position: SceneOffset = collisionMask.position,
    var dynamicFriction: Float = 0.2f,
    var staticFriction: Float = 0.5f,
    rotation: AngleRadians = AngleRadians.Zero,
    velocity: SceneOffset = SceneOffset.Zero,
    force: SceneOffset = SceneOffset.Zero,
    density: Float = 1f,
    torque: SceneUnit = SceneUnit.Zero,
    var restitution: Float = 0.8f,
    angularVelocity: SceneUnit = SceneUnit.Zero,
    var linearDampening: Float = 0f,
    var isAffectedByGravity: Boolean = true,
) {
    internal val rotationMatrix = RotationMatrix()

    /**
     * How much of a usual step's time the steps of the simulation take, at most 1. What a body gains in a step shrinks with it, so what is
     * too slow to count has to as well, or nothing would ever start to move in slow motion. It is kept until the next step, so that a velocity
     * that the game sets between two steps is measured as those that the steps give.
     */
    internal var stepScale = 1f
        private set

    /**
     * The position of the body in the scene.
     */
    var position = position
        set(value) {
            if (value != field) {
                roundedOffX = 0.0
                roundedOffY = 0.0
            }
            field = value
        }

    /** What [position] lost to rounding in [move], horizontally. */
    private var roundedOffX = 0.0

    /** What [position] lost to rounding in [move], vertically. */
    private var roundedOffY = 0.0

    /**
     * The rotation of the body in radians.
     */
    var rotation = rotation
        set(value) {
            if (value != field) roundedOffRotation = 0.0
            field = value
            rotationMatrix.set(rotation)
        }

    /** What [rotation] lost to rounding in [turn]. */
    private var roundedOffRotation = 0.0

    /**
     * The current velocity of the body. One that stops being simulated, because it is made static or taken out of the scene, keeps it. Its
     * joints go on counting it, and so do the contacts of a static one, as they should for a platform that the game moves itself: set it to
     * zero if the body stands still.
     */
    var velocity = velocity
        set(value) {
            // TODO: Make the minimum velocity configurable
            field = if (value.length() < MINIMUM_VELOCITY * stepScale) SceneOffset.Zero else value
        }

    /**
     * The force applied to the body. Forces are accumulated during a frame, integrated over that frame's
     * full simulated duration, and then cleared. To apply a force that stays the same or
     * changes slowly, set it on every frame to the sum of that frame's pushes, and the [torque] too if they are off-center: that is as strong at
     * any frame rate.
     *
     * Above about 62 frames per second, several frames share a step of the simulation, which uses the force it finds. One added on every frame,
     * as [applyForce] does, pushes harder there, since each counts for the whole step, and one set for a single frame has no effect if the next
     * frame sets another before the step. The same goes for the frames of a pause, whose added forces take effect together after it. So a push
     * of a single frame, such as a jump, is one for [applyLinearImpulse]. For a constant acceleration use [PhysicsManager.gravity] or the
     * [velocity].
     */
    var force = force
        set(value) {
            // TODO: Make the minimum force configurable
            field = if (abs(value.length()) < 0.1f.sceneUnit) SceneOffset.Zero else value
        }

    /**
     * The current angular velocity of the body.
     */
    var angularVelocity = angularVelocity
        set(value) {
            // TODO: Make the minimum angular velocity configurable
            field = if (abs(value) < MINIMUM_ANGULAR_VELOCITY * stepScale) SceneUnit.Zero else value
        }

    /**
     * The current torque applied to the body. It is accumulated and cleared as the [force] is: to turn the body with one that stays the same or
     * changes slowly, set it on every frame to the sum of that frame's, which is as strong at any frame rate.
     */
    var torque = torque
        set(value) {
            // TODO: Make the minimum torque configurable
            field = if (abs(value) < 0.1f.sceneUnit) SceneUnit.Zero else value
        }

    /**
     * The density of the body. Setting this to 0 makes the body static. The mass is worked out from it and the shape of
     * the [collisionMask], again whenever that shape changes (its [ComplexCollisionMask.shapeRevision]), so a body that
     * grows gets heavier. Its velocity is kept as it is, so a body that grows while moving keeps its speed rather than its
     * momentum, as a game expects of an object that changes size.
     */
    var density = density
        set(value) {
            field = value
            if (density == 0f) {
                setStatic()
            } else {
                calculateMass(value)
            }
        }
    internal var mass = 0f
        private set
    internal var invMass = 0f
        private set
    internal var inertia = 0f
        private set(value) {
            field = if (value < 0.05f) 0f else value
        }
    internal var invInertia = 0f
        private set
    internal var isParticle = false

    /**
     * Whether the [PhysicsManager] applying the tension of its joints right now moves this body too, rather than it being out of the scene.
     */
    internal var isBeingStepped = false
    private var stepShare = 1f
    private var velocityBeforeStep = SceneOffset.Zero
    private var angularVelocityBeforeStep = SceneUnit.Zero

    /**
     * The [velocity] as the dampening of the joints is meant to see it, with what a usual step would have added to it by now. Counting only
     * what a shorter step did would have every dampened rope hang lower in slow motion.
     */
    internal val velocityInUsualStep
        get() = if (!isBeingStepped || stepShare == 1f) velocity else velocityBeforeStep + (velocity - velocityBeforeStep).scalar(1f / stepShare)

    /**
     * The [angularVelocity] as [velocityInUsualStep] is the [velocity].
     */
    internal val angularVelocityInUsualStep
        get() = if (!isBeingStepped || stepShare == 1f) angularVelocity else angularVelocityBeforeStep + (angularVelocity - angularVelocityBeforeStep) / stepShare

    /**
     * The [ComplexCollisionMask.shapeRevision] the mass was last worked out for.
     */
    private var shapeRevisionOfMass = collisionMask.shapeRevision

    /**
     * Whether [setStatic] made the body static, which a change of its shape doesn't undo.
     */
    private var isMadeStatic = false

    init {
        rotationMatrix.set(rotation)
        this.density = density
        this.velocity = velocity
        this.force = force
        this.angularVelocity = angularVelocity
        this.torque = torque
    }

    /**
     * Applies force to the body. The force is accumulated for the current frame, integrated over the
     * frame's full simulated duration, and then cleared — re-apply it every frame for a continuous force.
     *
     * Above about 62 frames per second a force applied on every frame pushes harder, and forces applied while the game is paused add up. Setting
     * [force] and [torque] on every frame avoids both, for a push that stays the same or changes slowly. For one of a single frame, such as a
     * jump, use [applyLinearImpulse].
     *
     * @param force        Force vector to apply.
     * @param contactPoint The point to apply the force to relative to the body in object space.
     */
    fun applyForce(force: SceneOffset, contactPoint: SceneOffset) {
        this.force += force
        torque += contactPoint.cross(force)
    }

    /**
     * Apply force to the center of mass.
     *
     * Above about 62 frames per second a force applied on every frame pushes harder, and forces applied while the game is paused add up. Setting
     * [force] on every frame avoids both, for a push that stays the same or changes slowly. For one of a single frame, such as a jump, use
     * [applyLinearImpulse].
     *
     * @param force Force vector to apply.
     */
    fun applyForce(force: SceneOffset) {
        this.force += force
    }

    /**
     * Applies impulse to a point relative to the body's center of mass.
     *
     * @param impulse      Magnitude of impulse vector.
     * @param contactPoint The point to apply the force to relative to the body in object space.
     */
    fun applyLinearImpulse(impulse: SceneOffset, contactPoint: SceneOffset) {
        followShapeChanges()
        velocity += impulse.scalar(invMass)
        angularVelocity += contactPoint.cross(impulse) * invInertia
    }

    /**
     * Applies impulse to body's center of mass.
     *
     * @param impulse Magnitude of impulse vector.
     */
    fun applyLinearImpulse(impulse: SceneOffset) {
        followShapeChanges()
        if (density > 0f) {
            velocity += impulse.scalar(invMass)
        }
    }

    /**
     * Sets all mass and inertia variables to zero. Object cannot be moved.
     */
    fun setStatic() {
        isMadeStatic = true
        mass = 0f
        invMass = 0f
        inertia = 0f
        invInertia = 0f
    }

    /**
     * Prepares the body for a step of the simulation that takes [share] of a usual one's time.
     */
    internal fun onStepStarted(share: Float) {
        stepScale = abs(share)
        stepShare = share
        velocityBeforeStep = velocity
        angularVelocityBeforeStep = angularVelocity
    }

    /**
     * Stops the body at the end of a step shorter than a usual one if it is too slow to count and a usual step would leave it so too. The
     * limits of the setters shrink with the step, so without this a body that a drag slows down would go on for much longer in slow motion.
     * One that starts to fall is as slow, but a usual step would make it faster.
     */
    internal fun stopIfTooSlow() {
        if (stepScale == 1f || stepScale == 0f) return
        if (velocity.length() < MINIMUM_VELOCITY && (velocityBeforeStep + (velocity - velocityBeforeStep).scalar(1f / stepScale)).length() < MINIMUM_VELOCITY) {
            velocity = SceneOffset.Zero
        }
        if (abs(angularVelocity) < MINIMUM_ANGULAR_VELOCITY &&
            abs(angularVelocityBeforeStep + (angularVelocity - angularVelocityBeforeStep) / stepScale) < MINIMUM_ANGULAR_VELOCITY
        ) {
            angularVelocity = SceneUnit.Zero
        }
    }

    /**
     * Works the mass out again if the shape of the [collisionMask] changed since it last was: at every step, and before an
     * impulse, which a game may apply right after resizing the body.
     */
    internal fun followShapeChanges() {
        val revision = collisionMask.shapeRevision
        if (revision == shapeRevisionOfMass) return
        shapeRevisionOfMass = revision
        if (!isMadeStatic) calculateMass(density)
    }

    /**
     * Adds [distance] to the [position]. In slow motion, where a step may be too small for 32 bits to change the sum at all, what is
     * rounded off is carried over to the next one.
     */
    internal fun move(distance: SceneOffset) {
        if (stepScale == 1f) {
            position += distance
        } else {
            val exactX = position.x.raw + roundedOffX + distance.x.raw
            val exactY = position.y.raw + roundedOffY + distance.y.raw
            position = SceneOffset(exactX.toFloat().sceneUnit, exactY.toFloat().sceneUnit)
            roundedOffX = exactX - position.x.raw
            roundedOffY = exactY - position.y.raw
        }
    }

    /**
     * Adds [angle] to the [rotation]. Far from zero and in slow motion, where a step may be too small for 32 bits to change the sum at
     * all, what is rounded off is carried over to the next one.
     */
    internal fun turn(angle: AngleRadians) {
        if (stepScale == 1f && abs(rotation.raw) < EXACT_ROTATION_LIMIT) {
            rotation += angle
        } else {
            val exactRotation = rotation.raw + roundedOffRotation + angle.raw
            rotation = exactRotation.toFloat().rad
            roundedOffRotation = exactRotation - rotation.raw
        }
    }

    private fun calculateMass(density: Float) {
        isMadeStatic = false
        shapeRevisionOfMass = collisionMask.shapeRevision
        calculateMassOfShape(density)
    }

    private fun calculateMassOfShape(density: Float) = when (collisionMask) {
        is CircleCollisionMask -> {
            mass = PI.toFloat() * collisionMask.radius.raw * collisionMask.radius.raw * density
            invMass = if (mass != 0f) 1.0f / mass else 0f
            inertia = mass * collisionMask.radius.raw * collisionMask.radius.raw
            invInertia = if (inertia != 0f) 1.0f / inertia else 0f
        }

        is PolygonCollisionMask -> {
            var area = SceneUnit.Zero
            var inertia = SceneUnit.Zero
            val k = 1f / 3f
            for (i in 0 until collisionMask.vertexCount) {
                val point1 = collisionMask.vertexAt(i)
                val point2 = collisionMask.vertexAt((i + 1) % collisionMask.vertexCount)
                val areaOfParallelogram = point1.cross(point2)
                val triangleArea = areaOfParallelogram * 0.5f
                area += triangleArea
                val intx2 = point1.x * point1.x + point2.x * point1.x + point2.x * point2.x
                val inty2 = point1.y * point1.y + point2.y * point1.y + point2.y * point2.y
                inertia += areaOfParallelogram * (intx2.raw + inty2.raw) * 0.25f * k
            }
            mass = density * area.raw
            invMass = if (mass != 0f) 1f / mass else 0f
            this.inertia = inertia.raw * density
            invInertia = if (this.inertia != 0f) 1f / this.inertia else 0f
        }
    }

    internal fun rayIntersect(
        startPoint: SceneOffset,
        endPoint: SceneOffset,
        maxDistance: SceneUnit,
    ): IntersectionReturnElement = when (collisionMask) {
        is CircleCollisionMask -> {
            var minPx = SceneUnit.Zero
            var minPy = SceneUnit.Zero
            var intersectionFound = false
            var closestBody: PhysicsBody? = null
            var maxD = maxDistance

            val ray = endPoint - startPoint
            val circleCenter = position
            val r = collisionMask.radius
            val difInCenters = startPoint - circleCenter
            val a = ray.dot(ray)
            val b = difInCenters.dot(ray) * 2
            val c = difInCenters.dot(difInCenters) - r * r
            var discriminant = b * b - a * c * 4
            if (discriminant >= SceneUnit.Zero) {
                discriminant = sqrt(discriminant.raw).sceneUnit
                val t1 = (-b - discriminant) / (a * 2)
                if (t1.raw in 0.0..1.0) {
                    val hitDistance = ray.length() * t1.raw
                    if (hitDistance < maxDistance) {
                        maxD = hitDistance
                        minPx = startPoint.x + ray.x * t1
                        minPy = startPoint.y + ray.y * t1
                        intersectionFound = true
                        closestBody = this
                    }
                }
            }
            IntersectionReturnElement(minPx, minPy, intersectionFound, closestBody, maxD)
        }

        is PolygonCollisionMask -> {
            var minPx = SceneUnit.Zero
            var minPy = SceneUnit.Zero
            var intersectionFound = false
            var closestBody: PhysicsBody? = null
            var maxD = maxDistance

            for (i in 0 until collisionMask.vertexCount) {
                var startOfPolyEdge = collisionMask.vertexAt(i)
                var endOfPolyEdge = collisionMask.vertexAt(if (i + 1 == collisionMask.vertexCount) 0 else i + 1)
                startOfPolyEdge = rotationMatrix.times(startOfPolyEdge) + position
                endOfPolyEdge = rotationMatrix.times(endOfPolyEdge) + position

                // detect if line (startPoint -> endpoint) intersects with the current edge (startOfPolyEdge -> endOfPolyEdge)
                val intersection = lineIntersect(startPoint, endPoint, startOfPolyEdge, endOfPolyEdge)
                if (intersection != null) {
                    val distance = startPoint.distanceTo(intersection)
                    if (distance < maxD) {
                        maxD = distance
                        minPx = intersection.x
                        minPy = intersection.y
                        intersectionFound = true
                        closestBody = this
                    }
                }
            }
            IntersectionReturnElement(minPx, minPy, intersectionFound, closestBody, maxD)
        }
    }

    internal class IntersectionReturnElement(
        val minPx: SceneUnit,
        val minPy: SceneUnit,
        val intersectionFound: Boolean,
        val closestBody: PhysicsBody?,
        val maxDistance: SceneUnit
    )
}

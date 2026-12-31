/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.physics.joints

import com.pandulapeter.kubriko.helpers.extensions.cross
import com.pandulapeter.kubriko.helpers.extensions.dot
import com.pandulapeter.kubriko.helpers.extensions.length
import com.pandulapeter.kubriko.helpers.extensions.normalized
import com.pandulapeter.kubriko.helpers.extensions.scalar
import com.pandulapeter.kubriko.physics.PhysicsBody
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneUnit

/**
 * A joint that connects a [PhysicsBody] to a fixed point in the scene.
 *
 * @param b1 The body to attach.
 * @param pointAttachedTo The fixed point in the scene.
 * @param jointLength The rest length of the joint.
 * @param jointConstant The stiffness of the joint (Hooke's Law).
 * @param dampening The dampening coefficient.
 * @param canGoSlack Whether the joint can be compressed without resisting.
 * @param offset The attachment point on the body, relative to its center.
 */
class JointToPoint(
    b1: PhysicsBody,
    val pointAttachedTo: SceneOffset,
    jointLength: SceneUnit,
    jointConstant: Float,
    dampening: Float,
    canGoSlack: Boolean,
    offset: SceneOffset
) : Joint(b1, jointLength, jointConstant, dampening, canGoSlack, offset) {

    override fun applyTension() = applyTension(share = 1f)

    override fun applyTensionToSteppedBodies(share: Float) = if (physicsBody.isBeingStepped) applyTension(share) else updateAttachmentPoints()

    private fun applyTension(share: Float) {
        updateAttachmentPoints()
        val tension = calculateTension()
        val distance = pointAttachedTo.minus(object1AttachmentPoint).normalized()
        val impulse = distance.scalar(tension * share)
        physicsBody.applyLinearImpulse(impulse, object1AttachmentPoint.minus(physicsBody.position))
    }

    override fun updateAttachmentPoints() {
        object1AttachmentPoint = physicsBody.position + physicsBody.rotationMatrix.times(offset)
    }

    override fun calculateTension(): SceneUnit {
        val distance = object1AttachmentPoint.minus(pointAttachedTo).length()
        if (distance < naturalLength && canGoSlack) {
            return SceneUnit.Zero
        }
        val extensionRatio = distance - naturalLength
        val tensionDueToHooksLaw = extensionRatio * springConstant
        val tensionDueToMotionDamping = rateOfChangeOfExtension() * dampeningConstant
        return tensionDueToHooksLaw + tensionDueToMotionDamping
    }

    override fun rateOfChangeOfExtension() = -physicsBody.velocityInUsualStep
        .plus(object1AttachmentPoint.minus(physicsBody.position).cross(physicsBody.angularVelocityInUsualStep.raw))
        .dot((pointAttachedTo - object1AttachmentPoint).normalized())
}

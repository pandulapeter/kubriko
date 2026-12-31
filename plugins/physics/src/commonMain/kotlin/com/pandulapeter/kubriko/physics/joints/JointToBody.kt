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
 * A joint that connects two [PhysicsBody]s.
 *
 * @param physicsBody1 The first body.
 * @param physicsBody2 The second body.
 * @param jointLength The rest length of the joint.
 * @param jointConstant The stiffness of the joint (Hooke's Law).
 * @param dampening The dampening coefficient.
 * @param canGoSlack Whether the joint can be compressed without resisting.
 * @param offset1 The attachment point on the first body, relative to its center.
 * @param offset2 The attachment point on the second body, relative to its center.
 */
class JointToBody(
    physicsBody1: PhysicsBody,
    private val physicsBody2: PhysicsBody,
    jointLength: SceneUnit,
    jointConstant: Float,
    dampening: Float,
    canGoSlack: Boolean,
    offset1: SceneOffset,
    private val offset2: SceneOffset
) : Joint(physicsBody1, jointLength, jointConstant, dampening, canGoSlack, offset1) {
    private var object2AttachmentPoint = physicsBody2.position + physicsBody2.rotationMatrix.times(offset2)

    override fun applyTension() = applyTension(share = 1f, isFirstPulled = true, isSecondPulled = true)

    override fun applyTensionToSteppedBodies(share: Float) = applyTension(
        share = share,
        isFirstPulled = physicsBody.isBeingStepped,
        isSecondPulled = physicsBody2.isBeingStepped,
    )

    override fun updateAttachmentPoints() {
        object1AttachmentPoint = physicsBody.position + physicsBody.rotationMatrix.times(offset)
        object2AttachmentPoint = physicsBody2.position + physicsBody2.rotationMatrix.times(offset2)
    }

    private fun applyTension(share: Float, isFirstPulled: Boolean, isSecondPulled: Boolean) {
        updateAttachmentPoints()
        val tension = calculateTension()
        val distance = object2AttachmentPoint.minus(object1AttachmentPoint).normalized()
        val impulse = distance.scalar(tension * share)
        if (isFirstPulled) physicsBody.applyLinearImpulse(impulse, object1AttachmentPoint - physicsBody.position)
        if (isSecondPulled) physicsBody2.applyLinearImpulse(-impulse, object2AttachmentPoint - physicsBody2.position)
    }

    override fun calculateTension(): SceneUnit {
        val distance = object1AttachmentPoint.minus(object2AttachmentPoint).length()
        if (distance < naturalLength && canGoSlack) {
            return SceneUnit.Zero
        }
        val extensionRatio = distance - naturalLength
        val tensionDueToHooksLaw = extensionRatio * springConstant
        val tensionDueToMotionDamping = rateOfChangeOfExtension() * dampeningConstant
        return tensionDueToHooksLaw + tensionDueToMotionDamping
    }

    override fun rateOfChangeOfExtension() = physicsBody2.velocityInUsualStep
        .plus(object2AttachmentPoint.minus(physicsBody2.position).cross(physicsBody2.angularVelocityInUsualStep.raw))
        .minus(physicsBody.velocityInUsualStep)
        .minus(object1AttachmentPoint.minus(physicsBody.position).cross(physicsBody.angularVelocityInUsualStep.raw))
        .dot((object2AttachmentPoint - object1AttachmentPoint).normalized())
}

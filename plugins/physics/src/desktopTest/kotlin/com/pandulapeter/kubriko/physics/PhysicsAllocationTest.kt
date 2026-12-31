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
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.physics.joints.JointToBody
import com.pandulapeter.kubriko.physics.joints.JointToPoint
import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.test.Test
import kotlin.test.assertTrue

class PhysicsAllocationTest {

    /** Calls [block] with a chain of bodies on joints, one of whose ends isn't in the scene, and with what pushes all of them. */
    private fun withPushedChain(block: (PhysicsScene, push: () -> Unit) -> Unit) {
        val bodies = List(50) { PhysicsBody(CircleCollisionMask(initialPosition = SceneOffset((it * 50f).sceneUnit, 0f.sceneUnit), initialRadius = 10f.sceneUnit)) }
        val joints = bodies.zipWithNext { first, second -> JointToBody(first, second, 50f.sceneUnit, 20f, 0.5f, true, SceneOffset.Up, SceneOffset.Down) }
        val anchor = JointToPoint(bodies[1], SceneOffset.Zero, 50f.sceneUnit, 20f, 0.5f, false, SceneOffset.Zero)
        val scene = newPhysicsScene(bodies.drop(1).map { Crate(it) } + (joints + anchor).map { RopeActor(it) }, hasGravity = false)
        scene.real.use {
            scene.awaitLists()
            var direction = 1f
            block(scene) {
                direction = -direction
                for (index in bodies.indices) {
                    bodies[index].applyForce(SceneOffset((direction * 2_000f).sceneUnit, 0f.sceneUnit), SceneOffset.Down)
                }
            }
        }
    }

    @Test
    fun pushedBodiesOnJointsCostNoAllocationInFramesOfAnyLengthAtAnySpeed() = withPushedChain { scene, push ->
        listOf(1f, 0.1f, 2f).forEach { speed ->
            scene.physicsManager.simulationSpeed.value = speed
            var frame = 0

            val allocated = measureAllocatedBytesPerRun {
                push()
                scene.real.tick(1 + frame++ % 40)
            }

            assertTrue(allocated < 32, "Measured $allocated B/tick at a speed of $speed.")
        }
    }
}

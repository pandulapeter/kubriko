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
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.physics.implementation.Arbiter
import com.pandulapeter.kubriko.physics.joints.Joint
import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import com.pandulapeter.kubriko.types.SceneOffset
import kotlinx.coroutines.flow.StateFlow

internal class Crate(override val physicsBody: PhysicsBody) : RigidBody {
    override val collisionMask = physicsBody.collisionMask
    override val body = BoxBody()
}

internal class RopeActor(override val physicsJoint: Joint) : JointWrapper

/** An instance of its own to simulate bodies and joints in. */
internal class PhysicsScene(val real: ManualKubriko, val physicsManager: PhysicsManager) {
    val scene get() = real.actorManager.allActors.value

    /** Waits for the lists the manager derives from the scene, which it shows nobody. */
    fun awaitLists() {
        real.actorManager.awaitProcessed()
        awaitCondition {
            listOfManager("getRigidBodies").distinct() == scene.filterIsInstance<RigidBody>().map { it.physicsBody }.distinct() &&
                listOfManager("getJoints") == scene.filterIsInstance<JointWrapper>().map { it.physicsJoint }
        }
    }

    fun pause() = setRunning(false)

    fun resume() = setRunning(true)

    private fun setRunning(isRunning: Boolean) {
        val stateManager = real.kubriko.get<StateManager>()
        stateManager.updateIsRunning(isRunning)
        awaitCondition { stateManager.isRunning.value == isRunning }
    }

    /** The time of the ticks that no step of the manager has covered yet. */
    var uncoveredTimeInMilliseconds: Int
        get() = uncoveredTimeField.getInt(physicsManager)
        set(value) = uncoveredTimeField.setInt(physicsManager, value)
    private val uncoveredTimeField = physicsManager.javaClass.getDeclaredField("accumulatedTimeInMilliseconds").apply { isAccessible = true }

    /** Runs [action] once, as the manager begins the step with that [number] from now on, whatever tick it falls into. */
    fun beforeStep(number: Int, action: () -> Unit) = beforeEveryStep { if (it == number) action() }

    /** Runs [action] whenever the manager begins a step from now on, with the number of that step. */
    fun beforeEveryStep(action: (number: Int) -> Unit) {
        val arbiters = object : ArrayList<Arbiter>() {
            private var stepCount = 0

            // Every step begins with an empty list of contacts.
            override fun clear() {
                super.clear()
                action(++stepCount)
            }
        }
        physicsManager.javaClass.getDeclaredField("arbiters").apply { isAccessible = true }.set(physicsManager, arbiters)
    }

    private fun listOfManager(getter: String) =
        (physicsManager.javaClass.getDeclaredMethod(getter).apply { isAccessible = true }.invoke(physicsManager) as StateFlow<*>).value as List<*>
}

/** Has to be told here if there is no gravity, since the manager learns of a later change a little later. */
internal fun newPhysicsScene(initialActors: List<Actor> = emptyList(), hasGravity: Boolean = true): PhysicsScene {
    val physicsManager = if (hasGravity) PhysicsManager.newInstance() else PhysicsManager.newInstance(initialGravity = SceneOffset.Zero)
    return PhysicsScene(newManualKubriko(ActorManager.newInstance(initialActors = initialActors, shouldComposeLayers = false), physicsManager), physicsManager)
}

internal fun PhysicsBody.state() =
    listOf(position.x, position.y, velocity.x, velocity.y, angularVelocity, force.x, force.y, torque).map { it.raw } + rotation.raw

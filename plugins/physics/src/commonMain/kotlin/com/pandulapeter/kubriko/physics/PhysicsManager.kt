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

import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.types.SceneOffset
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Manager responsible for simulating physics for [RigidBody] actors.
 */
sealed class PhysicsManager(
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
) : Manager(
    isLoggingEnabled = isLoggingEnabled,
    instanceNameForLogging = instanceNameForLogging,
    classNameForLogging = "PhysicsManager",
) {
    /**
     * The gravity vector applied to all physical objects.
     *
     * Change this to update the world's gravity.
     */
    abstract val gravity: MutableStateFlow<SceneOffset>

    /**
     * The speed multiplier for the physics simulation.
     *
     * 1.0 is normal speed, 0.5 is slow motion, 2.0 is fast-forward. A speed between 1 and 4 costs as many times the
     * work as the next whole number, and a higher one no more than 4, at the price of accuracy.
     *
     * Bodies and joints take the same path at any speed up to 4, but the height of a stack depends on it. Stacked bodies sink into each other
     * under their weight, and less so in shorter steps, which the simulation takes below 1 and between whole numbers. Five boxes of 100 units
     * with a restitution of 0.4, for example, sink by 100 units altogether at 1, 2, 3, and 4, but by 48 at 0.5, 53 at 1.1, and 73 at 1.5. So a
     * stack rises or sinks when the speed changes, and as soon as it is above a whole number.
     *
     * A negative speed plays the motion backwards, as well as the steps allow. It also gives back what dampening took, faster and faster, so it
     * is only meant for a short while if anything is dampened.
     *
     * At 0 no simulated time passes: nothing changes place or velocity, and bodies that overlap are pushed out of each other once time goes
     * on. The forces applied meanwhile are cleared without having an effect, unlike those applied while the game is paused, which take effect
     * after it.
     */
    abstract val simulationSpeed: MutableStateFlow<Float>

    companion object {
        /**
         * Creates a new [PhysicsManager] instance.
         *
         * @param initialGravity The starting gravity vector.
         * @param initialSimulationSpeed The starting simulation speed multiplier.
         * @param penetrationCorrection A factor to help resolve overlapping physical objects.
         * @param isLoggingEnabled Whether to enable logging for this manager.
         * @param instanceNameForLogging Optional name for logging purposes.
         */
        fun newInstance(
            initialGravity: SceneOffset = SceneOffset(0f.sceneUnit, 9.81f.sceneUnit),
            initialSimulationSpeed: Float = 1f,
            penetrationCorrection: Float = 0.2f,
            isLoggingEnabled: Boolean = false,
            instanceNameForLogging: String? = null,
        ): PhysicsManager = PhysicsManagerImpl(
            initialGravity = initialGravity,
            initialSimulationSpeed = initialSimulationSpeed,
            penetrationCorrection = penetrationCorrection,
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = instanceNameForLogging,
        )
    }
}

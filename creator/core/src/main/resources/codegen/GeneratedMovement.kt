/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.generated

import com.pandulapeter.kubriko.helpers.extensions.sceneUnit

/**
 * The movement step the Blocks moving an Actor towards a place share: the velocity that takes it there on a frame, landing
 * on the place rather than passing it, as the Actor's update moves it by its velocity. Nothing here allocates.
 */
object GeneratedMovement {
    /**
     * How near a place counts as there, in scene units.
     */
    const val ARRIVAL_DISTANCE = 0.01f

    /**
     * The longest step a frame moves an Actor by, in milliseconds, as its update takes it.
     */
    const val MAXIMUM_STEP_IN_MILLISECONDS = 33

    /**
     * Whether [position] is at [x] and [y]; a place that is no number, or endlessly far, counts as there, since there is no
     * way to it.
     */
    fun isThere(position: com.pandulapeter.kubriko.types.SceneOffset, x: Float, y: Float): Boolean {
        val offsetX = x - position.x.raw
        val offsetY = y - position.y.raw
        return !offsetX.isFinite() || !offsetY.isFinite() || !(offsetX * offsetX + offsetY * offsetY > ARRIVAL_DISTANCE * ARRIVAL_DISTANCE)
    }

    /**
     * The velocity, in scene units per second, that moves an Actor at [position] towards [x] and [y] at [speed] over a
     * frame of [deltaTimeInMilliseconds], slowing to land on the place where it would pass it. A speed of 0 or less, or
     * none, and a frame taking no time, stand still.
     */
    fun velocityTowards(
        position: com.pandulapeter.kubriko.types.SceneOffset,
        x: Float,
        y: Float,
        speed: Float,
        deltaTimeInMilliseconds: Int,
    ): com.pandulapeter.kubriko.types.SceneOffset {
        val offsetX = x - position.x.raw
        val offsetY = y - position.y.raw
        val distance = kotlin.math.sqrt(offsetX * offsetX + offsetY * offsetY)
        val seconds = deltaTimeInMilliseconds.coerceAtMost(MAXIMUM_STEP_IN_MILLISECONDS) / 1000f
        val step = if (speed > 0f && seconds > 0f) speed * seconds else 0f
        if (!(distance > 0f) || step == 0f) return com.pandulapeter.kubriko.types.SceneOffset.Zero
        val scale = if (distance <= step) 1f / seconds else speed / distance
        return com.pandulapeter.kubriko.types.SceneOffset((offsetX * scale).sceneUnit, (offsetY * scale).sceneUnit)
    }
}

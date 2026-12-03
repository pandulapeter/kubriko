/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.AnimationNaming
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames

/**
 * The interface through which the Blocks acting on the other Actor ([ActingBlockCode]) reach it, which the generated classes of the
 * types they act on ([ActedOnTypes]) implement. What such a class doesn't declare, since nothing needs it there, does nothing.
 */
internal object ActedOnCode {
    const val INTERFACE = GeneratedNames.OTHER_ACTOR
    const val OF_FUNCTION = "of"
    const val DIRECTION_FUNCTION = "_moveInDirection"
    private const val TYPES = AnimationNaming.TYPES_PACKAGE

    fun generate(packageName: String) = GeneratedFile.withHeader(
        "",
        """
        |package $packageName.${ActorTypeCodeGenerator.GENERATED_PACKAGE}
        |
        |import androidx.compose.ui.graphics.Color
        |import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
        |import kotlin.math.cos
        |import kotlin.math.sin
        |
        |/**
        | * An Actor that the Blocks of others move and draw as their other Actor.
        | */
        |interface $INTERFACE {
        |    var color: Color
        |
        |    var ${BlockCodeGenerator.OPACITY_FIELD}: Float
        |
        |    /**
        |     * In scene units per second, for an Actor that moves.
        |     */
        |    var velocity: $TYPES.SceneOffset
        |        get() = $TYPES.SceneOffset.Zero
        |        set(value) = Unit
        |
        |    fun ${SizeCode.SIZE_FUNCTION}(width: Float, height: Float) = Unit
        |
        |    fun ${SizeCode.SCALE_FUNCTION}(scale: Float) = Unit
        |
        |    fun ${SizeCode.CHANGE_SCALE_FUNCTION}(by: Float) = Unit
        |
        |    /**
        |     * Moves it at [speed] towards [directionInDegrees], clockwise from the right (a degree is 0.017453292 radians).
        |     */
        |    fun $DIRECTION_FUNCTION(directionInDegrees: Float, speed: Float) {
        |        val radians = directionInDegrees * 0.017453292f
        |        velocity = $TYPES.SceneOffset((cos(radians) * speed).sceneUnit, (sin(radians) * speed).sceneUnit)
        |    }
        |
        |    companion object {
        |
        |        /**
        |         * [actor] as one that can be moved and drawn, or null if it can't be.
        |         */
        |        fun $OF_FUNCTION(actor: Any): $INTERFACE? = actor as? $INTERFACE
        |    }
        |}
        |
        """.trimMargin(),
    )
}

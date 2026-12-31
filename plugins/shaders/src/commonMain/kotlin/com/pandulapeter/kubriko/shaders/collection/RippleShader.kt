/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.shaders.collection

import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.MetadataManager
import com.pandulapeter.kubriko.shaders.ContentShader
import com.pandulapeter.kubriko.shaders.Shader
import com.pandulapeter.kubriko.shaders.extensions.ShaderUniformProvider
import kotlin.math.PI

/**
 * A shader that applies an animated water ripple effect to the scene.
 *
 * Credit: Juraj Kusnier (https://github.com/jurajkusnier/agsl-fun)
 *
 * @param initialState The initial state of the shader.
 * @param layerIndex The index of the layer to apply the effect to. If null, it's applied to the entire scene.
 */
class RippleShader(
    initialState: State = State(),
    override val layerIndex: Int? = null,
) : ContentShader<RippleShader.State>, Dynamic {
    override var shaderState = initialState
        private set
    override val shaderCache = Shader.Cache()
    override val shaderCode = CODE
    private lateinit var metadataManager: MetadataManager

    /** The time of [shaderState] in full: in 32 bits, a frame's few milliseconds are rounded once they are added to hours. */
    private var timeInMilliseconds = initialState.time.toDouble()

    override fun onAdded(kubriko: Kubriko) {
        metadataManager = kubriko.get()
    }

    override fun update(deltaTimeInMilliseconds: Int) {
        timeInMilliseconds += deltaTimeInMilliseconds
        shaderState = State(exactTime = timeInMilliseconds, speed = shaderState.speed)
    }

    /**
     * The state of the [RippleShader].
     *
     * @param time The current time in milliseconds, used to animate the ripples.
     * @param speed The speed at which the ripples expand.
     */
    data class State(
        val time: Float = 0f,
        val speed: Float = 6.28f,
    ) : Shader.State {

        /** What [time] stands for, whose 32 bits only move on in steps of whole milliseconds after some hours. */
        private var exactTime = time.toDouble()

        internal constructor(exactTime: Double, speed: Float) : this(exactTime.toFloat(), speed) {
            this.exactTime = exactTime
        }

        // Equal states are drawn alike, so the waves would stand still if only the rounded time was compared.
        override fun equals(other: Any?) = other is State && exactTime.compareTo(other.exactTime) == 0 && speed.compareTo(other.speed) == 0

        override fun hashCode() = 31 * exactTime.hashCode() + speed.hashCode()

        override fun ShaderUniformProvider.applyUniforms() {
            uniform(PHASE, wavePhase(exactTime, speed))
        }
    }

    companion object {
        private const val PHASE = "phase"

        /**
         * How far the waves have traveled, wrapped to one period. In the shader's 32 bits the product would lose the
         * precision the waves need to move evenly within minutes.
         */
        internal fun wavePhase(time: Double, speed: Float) = (time * speed).mod(2 * PI).toFloat()

        private const val CODE = """
uniform float2 ${Shader.RESOLUTION};
uniform shader ${ContentShader.CONTENT};
uniform float $PHASE;

half4 main(float2 fragCoord) {
    float scale = 1 / ${Shader.RESOLUTION}.x;
    float2 scaledCoord = fragCoord * scale;
    float2 center = ${Shader.RESOLUTION} * 0.5 * scale;
    float dist = distance(scaledCoord, center);
    float2 dir = scaledCoord - center;
    float sin = sin(dist * 70 - $PHASE);
    float2 offset = dir * sin;
    float2 textCoord = scaledCoord + offset / 30;
    return ${ContentShader.CONTENT}.eval(textCoord / scale);
}
"""
    }
}

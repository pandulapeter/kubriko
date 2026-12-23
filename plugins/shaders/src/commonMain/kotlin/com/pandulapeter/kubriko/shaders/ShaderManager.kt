/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.shaders

import com.pandulapeter.kubriko.manager.Manager
import kotlinx.coroutines.flow.StateFlow

/**
 * Manager responsible for handling custom shaders.
 */
sealed class ShaderManager(
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
) : Manager(
    isLoggingEnabled = isLoggingEnabled,
    instanceNameForLogging = instanceNameForLogging,
    classNameForLogging = "ShaderManager",
) {
    /**
     * Whether custom shaders are supported on the current platform.
     */
    abstract val areShadersSupported: Boolean

    /**
     * Whether some of the shaders handed to [prepare] are yet to be drawn. True as soon as [prepare] returns, so a loading
     * screen can wait for it to turn false.
     */
    abstract val isPreparing: StateFlow<Boolean>

    /**
     * Draws each of [shaders] once, one after another, into a single pixel in the top left corner of the viewport, so that
     * its first real use doesn't have to compile it. Meant for effects that only appear on an event (the first rain, the
     * first explosion), which would otherwise stall the frame they appear on.
     *
     * The pixel is really drawn, so call this behind a loading screen. A shader already waiting is not queued again, and one
     * that is in the scene has no need for this, as it is compiled by being drawn. The uniforms are read as they are at the
     * time, so set the images a shader samples first: another kind of image can take another program.
     *
     * Needs a `KubrikoViewport` that shows the Kubriko instance, so keep that in the composition, under the loading screen rather
     * than instead of it. Once the instance is initialized, shaders that no viewport was there to draw for a few seconds are dropped,
     * so that nothing waits for [isPreparing] forever.
     *
     * Does nothing where [areShadersSupported] is false, nor for a
     * [BlurShader][com.pandulapeter.kubriko.shaders.collection.BlurShader], which has nothing to compile.
     */
    abstract fun prepare(shaders: Collection<Shader<*>>)

    companion object {
        /**
         * Creates a new [ShaderManager] instance.
         *
         * @param isLoggingEnabled Whether to enable logging for this manager.
         * @param instanceNameForLogging Optional name for logging purposes.
         */
        fun newInstance(
            isLoggingEnabled: Boolean = false,
            instanceNameForLogging: String? = null,
        ): ShaderManager = ShaderManagerImpl(
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = instanceNameForLogging,
        )
    }
}

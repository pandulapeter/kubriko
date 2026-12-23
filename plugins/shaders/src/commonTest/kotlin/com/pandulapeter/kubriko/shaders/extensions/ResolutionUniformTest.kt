/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.shaders.extensions

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import com.pandulapeter.kubriko.shaders.Shader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ResolutionUniformTest {

    @Test
    fun aDeclaredResolutionFollowsTheSize() {
        val provider = FakeProvider()
        val resolution = ResolutionUniform(provider)

        resolution.update(Size(100f, 50f))
        resolution.update(Size(200f, 80f))

        assertEquals(listOf(Size(100f, 50f), Size(200f, 80f)), provider.resolutions)
    }

    @Test
    fun aShaderWithoutAResolutionIsAskedOnlyOnce() {
        val provider = FakeProvider(failure = IllegalArgumentException())
        val resolution = ResolutionUniform(provider)

        resolution.update(Size(100f, 50f))
        resolution.update(Size(200f, 80f))

        assertEquals(listOf(Size(100f, 50f)), provider.resolutions)
    }

    @Test
    fun anyOtherFailureIsNotHidden() {
        val resolution = ResolutionUniform(FakeProvider(failure = IllegalStateException()))

        assertFailsWith<IllegalStateException> { resolution.update(Size(100f, 50f)) }
    }

    /** Records the resolutions it is given, then throws [failure], if there is one. */
    private class FakeProvider(private val failure: Exception? = null) : ShaderUniformProvider {

        val resolutions = mutableListOf<Size>()

        override fun uniform(name: String, value1: Float, value2: Float) {
            assertEquals(Shader.RESOLUTION, name)
            resolutions.add(Size(value1, value2))
            failure?.let { throw it }
        }

        override fun uniform(name: String, value: Int) = Unit

        override fun uniform(name: String, value: Float) = Unit

        override fun uniform(name: String, value: ImageBitmap) = Unit
    }
}

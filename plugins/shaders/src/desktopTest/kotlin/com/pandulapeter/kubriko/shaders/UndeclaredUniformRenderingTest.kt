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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import com.pandulapeter.kubriko.shaders.extensions.ShaderUniformProvider
import com.pandulapeter.kubriko.shaders.extensions.shader
import kotlin.test.Test
import kotlin.test.assertEquals

/** Holds the Skia targets to ignoring the uniforms a shader doesn't declare. */
class UndeclaredUniformRenderingTest {

    @Test
    fun aShaderDrawsWithoutDeclaringTheUniformsItIsGiven() {
        val shader = GreenShader()
        val scene = ImageComposeScene(width = SIZE, height = SIZE) {
            Canvas(Modifier.fillMaxSize().shader(shader, mutableLongStateOf(0L))) { drawRect(Color.Red) }
        }
        val pixels = try {
            scene.render().use { it.toComposeImageBitmap().toPixelMap() }
        } finally {
            scene.close()
        }

        assertEquals(Color.Green, pixels[SIZE / 2, SIZE / 2])
    }

    private class GreenShader : Shader<GreenShader.State> {
        override val shaderState = State()
        override val shaderCache = Shader.Cache()
        override val shaderCode = "half4 main(float2 fragCoord) { return half4(0, 1, 0, 1); }"

        class State : Shader.State {
            override fun ShaderUniformProvider.applyUniforms() = uniform("undeclared", 1f)
        }
    }

    private companion object {
        const val SIZE = 20
    }
}

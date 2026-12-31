/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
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
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import androidx.compose.ui.use
import com.pandulapeter.kubriko.shaders.collection.VignetteShader
import com.pandulapeter.kubriko.shaders.extensions.shader
import kotlinx.coroutines.await
import kotlinx.coroutines.test.runTest
import org.jetbrains.skiko.InternalSkikoApi
import org.jetbrains.skiko.wasm.awaitSkiko
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals

/** Holds what a built-in shader draws on the web, its uniforms and the content it reads included, against its formula. */
@OptIn(ExperimentalWasmJsInterop::class, InternalComposeUiApi::class, InternalSkikoApi::class)
class WebVignetteShaderTest {

    @Test
    fun theVignetteDarkensTheContentByItsFormula() = runTest {
        awaitSkiko.await<JsAny?>()
        registerSkikoComposeImplementation()
        val shader = VignetteShader(VignetteShader.State(intensity = 12f, decayFactor = 0.8f))

        val pixels = ImageComposeScene(width = WIDTH, height = HEIGHT) {
            Canvas(Modifier.fillMaxSize().shader(shader, mutableLongStateOf(0L))) { drawRect(Color.Yellow) }
        }.use { it.render().toComposeImageBitmap().toPixelMap() }

        for (y in 0 until HEIGHT) {
            for (x in 0 until WIDTH) {
                val u = (x + 0.5f) / WIDTH
                val v = (y + 0.5f) / HEIGHT
                val brightness = (u * (1 - v) * v * (1 - u) * 12f).coerceIn(0f, 1f).pow(0.8f)
                assertEquals(brightness, pixels[x, y].red, absoluteTolerance = 0.01f, "Red at $x, $y")
                assertEquals(brightness, pixels[x, y].green, absoluteTolerance = 0.01f, "Green at $x, $y")
                assertEquals(0f, pixels[x, y].blue, "Blue at $x, $y")
            }
        }
    }

    private companion object {
        const val WIDTH = 60
        const val HEIGHT = 40
    }
}

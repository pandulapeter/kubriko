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

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.KubrikoViewport
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.shaders.extensions.ShaderUniformProvider
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import kotlin.test.Test
import kotlin.test.assertEquals

class ReplacedShaderRenderingTest {

    @Test
    fun aShaderReplacedByAnEqualOneIsTheOneDrawn() {
        val old = DataShader(id = 1).apply { shaderState = Blue(blue = 0f) }
        val new = DataShader(id = 1).apply { shaderState = Blue(blue = 1f) }
        show(old) { actorManager, _, color ->
            awaitCondition { color() == Color.Black }

            actorManager.remove(old)
            actorManager.add(new)

            awaitCondition { color() == Color.Blue }
        }
    }

    @Test
    fun aShaderThatIsNotDrawnBesideItsDuplicateRecomposesNothing() {
        val state = Blue(blue = 0f)
        show(DataShader(id = 1).apply { shaderState = state }) { actorManager, compositionCount, color ->
            awaitCondition { color() == Color.Black }
            val before = compositionCount()

            repeat(5) { index ->
                actorManager.add(DataShader(id = 2 + index).apply { shaderState = state })
                actorManager.awaitProcessed()
                repeat(5) {
                    color()
                    Thread.sleep(10)
                }
            }

            assertEquals(before, compositionCount())
        }
    }

    private fun show(shader: DataShader, test: (ActorManager, compositionCount: () -> Int, color: () -> Color) -> Unit) {
        val actorManager = ActorManager.newInstance(initialActors = listOf(shader))
        val counter = CompositionCounter()
        val kubriko = Kubriko.newInstance(actorManager, ShaderManager.newInstance(), counter)
        val scene = ImageComposeScene(width = SIZE, height = SIZE) { KubrikoViewport(modifier = Modifier.fillMaxSize(), kubriko = kubriko) }
        var frameCount = 0L
        try {
            test(actorManager, counter::count) {
                scene.render(frameCount++ * 16_000_000L).use { it.toComposeImageBitmap().toPixelMap()[SIZE / 2, SIZE / 2] }
            }
        } finally {
            scene.close()
            kubriko.dispose()
        }
    }

    /** Counts how often the layers ask for their modifiers. */
    private class CompositionCounter : Manager() {
        var count = 0
            private set

        @Composable
        override fun processModifier(modifier: Modifier, layerIndex: Int?, gameTime: State<Long>): Modifier {
            count++
            return modifier
        }
    }

    private class Blue(private val blue: Float) : Shader.State {
        override fun ShaderUniformProvider.applyUniforms() = uniform("blue", blue)
    }

    private data class DataShader(val id: Int) : Shader<Blue> {
        override var shaderState = Blue(blue = 0f)
        override val shaderCache = Shader.Cache()
        override val shaderCode = "uniform float blue; half4 main(float2 fragCoord) { return half4(0, 0, blue, 1); }"
    }

    private companion object {
        const val SIZE = 20
    }
}

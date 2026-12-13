/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.helpers

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.asComposeShader
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.skiaShader
import androidx.compose.ui.graphics.toArgb
import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import com.pandulapeter.kubriko.testFixtures.registerSkiaGraphics
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Draws batches painted by a shader through the real Skia path and reads the pixels back. */
class TriangleBatchShaderTest {
    init {
        registerSkiaGraphics()
    }

    private val red = Color.Red.toArgb()
    private val green = Color.Green.toArgb()
    private val blue = Color.Blue.toArgb()
    private val white = Color.White.toArgb()
    private val black = Color.Black.toArgb()

    /** Draws the given texels side by side, one pixel each. */
    private fun imageOf(texels: List<Color>) = ImageBitmap(texels.size, 1).also { bitmap ->
        val canvas = Canvas(bitmap)
        texels.forEachIndexed { x, texel -> canvas.drawRect(x.toFloat(), 0f, x + 1f, 1f, Paint().apply { color = texel }) }
    }

    private fun ImageBitmap.nearestShader(tileMode: FilterTileMode) =
        Image.makeFromBitmap(asSkiaBitmap()).makeShader(tileMode, tileMode, FilterMipmap(FilterMode.NEAREST, MipmapMode.NONE)).asComposeShader()

    /** Draws texture coordinates 0 to [uEnd] across an 8 pixel wide strip in [argb] and returns the strip's pixels. */
    private fun drawStrip(shader: Shader, uEnd: Float, argb: Int, configure: TriangleBatch.() -> Unit = {}): List<Int> {
        val target = ImageBitmap(8, 1)
        TriangleBatch().apply {
            this.shader = shader
            configure()
            addTexturedQuad(
                0f, 0f, 0f, 0.5f,
                8f, 0f, uEnd, 0.5f,
                8f, 1f, uEnd, 0.5f,
                0f, 1f, 0f, 0.5f,
                argb = argb,
            )
            draw(Canvas(target))
        }
        return IntArray(8).also { target.readPixels(it) }.toList()
    }

    /** Repeats texels 1 and 2 of a four texel image every two units, the way a game addresses one tile of an atlas. */
    private val subRectangleShader by lazy {
        val atlas = imageOf(listOf(Color.Green, Color.Red, Color.Blue, Color.Green))
        val effect = RuntimeEffect.makeForShader(
            """
            uniform shader atlas;
            half4 main(float2 coordinate) {
                return atlas.eval(float2(1.0 + 2.0 * fract(coordinate.x * 0.5), coordinate.y));
            }
            """,
        )
        RuntimeShaderBuilder(effect).apply { child("atlas", atlas.nearestShader(FilterTileMode.CLAMP).skiaShader) }.makeShader().asComposeShader()
    }

    @Test
    fun `an image shader samples texture coordinates as texels and repeats`() {
        val shader = imageOf(listOf(Color.Red, Color.Blue)).nearestShader(FilterTileMode.REPEAT)

        assertEquals(listOf(red, red, blue, blue, red, red, blue, blue), drawStrip(shader, uEnd = 4f, argb = white))
    }

    @Test
    fun `the vertex color modulates an image shader`() {
        val shader = imageOf(listOf(Color.Red, Color.Blue)).nearestShader(FilterTileMode.REPEAT)

        assertEquals(listOf(black, black, blue, blue, black, black, blue, blue), drawStrip(shader, uEnd = 4f, argb = Color.Cyan.toArgb()))
    }

    @Test
    fun `a shader takes precedence over the texture`() {
        val shader = imageOf(listOf(Color.Red, Color.Blue)).nearestShader(FilterTileMode.REPEAT)

        val pixels = drawStrip(shader, uEnd = 4f, argb = white) { texture = imageOf(listOf(Color.Green, Color.Green)) }

        assertEquals(listOf(red, red, blue, blue, red, red, blue, blue), pixels)
    }

    @Test
    fun `a runtime shader sees the interpolated texture coordinates and can wrap them into a sub-rectangle`() {
        val pixels = drawStrip(subRectangleShader, uEnd = 8f, argb = white)

        assertEquals(listOf(red, blue, red, blue, red, blue, red, blue), pixels)
        assertTrue(green !in pixels, "Nothing outside the sub-rectangle is sampled.")
    }

    @Test
    fun `the vertex color modulates a runtime shader`() {
        val pixels = drawStrip(subRectangleShader, uEnd = 8f, argb = blue)

        assertEquals(listOf(black, blue, black, blue, black, blue, black, blue), pixels)
    }

    /** Draws one translucent white quad through a red image shader over opaque green and returns the pixels. */
    private fun drawTranslucentOverGreen(replace: Boolean): List<Int> {
        val target = ImageBitmap(2, 1)
        val canvas = Canvas(target)
        canvas.drawRect(0f, 0f, 2f, 1f, Paint().apply { color = Color.Green })
        TriangleBatch().apply {
            shader = imageOf(listOf(Color.Red)).nearestShader(FilterTileMode.REPEAT)
            addTexturedQuad(0f, 0f, 0f, 0.5f, 2f, 0f, 1f, 0.5f, 2f, 1f, 1f, 0.5f, 0f, 1f, 0f, 0.5f, argb = 0x80FFFFFF.toInt())
            draw(canvas, replace = replace)
        }
        return IntArray(2).also { target.readPixels(it) }.toList()
    }

    private val Int.alpha get() = (this ushr 24) and 0xFF
    private val Int.green get() = (this shr 8) and 0xFF

    @Test
    fun `a shader batch drawn with replace overwrites what is underneath instead of blending`() {
        val replaced = drawTranslucentOverGreen(replace = true)
        val blended = drawTranslucentOverGreen(replace = false)

        replaced.forEach { pixel ->
            assertTrue(pixel.alpha in 0x7C..0x84, "Replace keeps the batch's own alpha, got ${pixel.alpha}.")
            assertEquals(0, pixel.green, "Replace leaves nothing of the green underneath.")
        }
        blended.forEach { pixel ->
            assertEquals(0xFF, pixel.alpha, "Source-over onto opaque green stays opaque.")
            assertTrue(pixel.green > 0, "Source-over lets the green underneath show through.")
        }
    }

    @Test
    fun `geometry without texture coordinates ignores the shader`() {
        val target = ImageBitmap(2, 1)
        TriangleBatch().apply {
            shader = imageOf(listOf(Color.Red, Color.Blue)).nearestShader(FilterTileMode.REPEAT)
            addQuad(0f, 0f, 2f, 0f, 2f, 1f, 0f, 1f, argb = green)
            draw(Canvas(target))
        }

        assertEquals(listOf(green, green), IntArray(2).also { target.readPixels(it) }.toList())
    }

    @Test
    fun `drawing with prebuilt shaders in turn does not allocate`() {
        val shaders = listOf(imageOf(listOf(Color.Red, Color.Blue)).nearestShader(FilterTileMode.REPEAT), subRectangleShader)
        val canvas = Canvas(ImageBitmap(8, 1))
        val batch = TriangleBatch().apply {
            addTexturedQuad(0f, 0f, 0f, 0.5f, 8f, 0f, 8f, 0.5f, 8f, 1f, 8f, 0.5f, 0f, 1f, 0f, 0.5f, argb = white)
        }
        var frame = 0

        val bytes = measureAllocatedBytesPerRun {
            batch.shader = shaders[frame++ % shaders.size]
            batch.draw(canvas)
        }

        assertTrue(bytes < 1, "$bytes B per shader batch draw")
    }

    @Test
    fun `the runtime shader probe passes where Skia draws the batch`() {
        assertTrue(runBlocking { TriangleBatchSupport.isRuntimeShaderSampledPerVertex() })
    }
}

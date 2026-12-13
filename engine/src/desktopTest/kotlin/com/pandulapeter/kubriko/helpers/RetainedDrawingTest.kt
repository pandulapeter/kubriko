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
import androidx.compose.ui.graphics.toArgb
import com.pandulapeter.kubriko.testFixtures.registerSkiaGraphics
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Records batches through the real Skia path and compares the replayed pixels with a direct draw's. */
class RetainedDrawingTest {
    init {
        registerSkiaGraphics()
    }

    private val red = Color.Red.toArgb()
    private val blue = Color.Blue.toArgb()

    private fun TriangleBatch.addSquare(left: Float, top: Float, argb: Int) = addQuad(
        left, top,
        left + 2f, top,
        left + 2f, top + 2f,
        left, top + 2f,
        argb,
    )

    private fun pixelsOf(draw: (Canvas) -> Unit): IntArray {
        val target = ImageBitmap(8, 4)
        draw(Canvas(target))
        return IntArray(8 * 4).also { target.readPixels(it) }
    }

    @Test
    fun `a recorded batch replays as the pixels a direct draw gives`() {
        val batch = TriangleBatch().apply {
            addSquare(1f, 1f, red)
            addSquare(4f, 0f, blue)
        }
        val retained = RetainedDrawing()
        batch.draw(retained.beginRecording(0f, 0f, 8f, 4f))
        retained.endRecording()

        assertContentEquals(pixelsOf { batch.draw(it) }, pixelsOf { retained.draw(it) })
    }

    @Test
    fun `a recording outlives the batch it was drawn from and can be replayed again`() {
        val batch = TriangleBatch().apply { addSquare(1f, 1f, red) }
        val expected = pixelsOf { batch.draw(it) }
        val retained = RetainedDrawing()
        batch.flush(retained.beginRecording(0f, 0f, 8f, 4f))
        retained.endRecording()
        batch.addSquare(5f, 1f, blue)

        assertContentEquals(expected, pixelsOf { retained.draw(it) })
        assertContentEquals(expected, pixelsOf { retained.draw(it) })
    }

    @Test
    fun `a recording follows the canvas transform it is replayed under`() {
        val retained = RetainedDrawing()
        TriangleBatch().apply { addSquare(0f, 0f, red) }.draw(retained.beginRecording(0f, 0f, 2f, 2f))
        retained.endRecording()

        val pixels = pixelsOf { canvas ->
            canvas.translate(5f, 2f)
            retained.draw(canvas)
        }

        assertEquals(red, pixels[2 * 8 + 5])
        assertEquals(0, pixels[0])
    }

    @Test
    fun `a recording away from the origin replays where it was drawn`() {
        val retained = RetainedDrawing()
        TriangleBatch().apply { addSquare(-3f, 101f, blue) }.draw(retained.beginRecording(-3f, 101f, -1f, 103f))
        retained.endRecording()

        val pixels = pixelsOf { canvas ->
            canvas.translate(4f, -100f)
            retained.draw(canvas)
        }

        assertEquals(blue, pixels[1 * 8 + 1])
        assertEquals(blue, pixels[2 * 8 + 2])
        assertEquals(0, pixels[3 * 8 + 3])
    }

    @Test
    fun `a new recording replaces the one held`() {
        val retained = RetainedDrawing()
        TriangleBatch().apply { addSquare(0f, 0f, red) }.draw(retained.beginRecording(0f, 0f, 8f, 4f))
        retained.endRecording()
        TriangleBatch().apply { addSquare(4f, 0f, blue) }.draw(retained.beginRecording(0f, 0f, 8f, 4f))
        retained.endRecording()

        val pixels = pixelsOf { retained.draw(it) }

        assertEquals(0, pixels[0])
        assertEquals(blue, pixels[4])
    }

    @Test
    fun `nothing is drawn before the first recording or after clearing`() {
        val retained = RetainedDrawing()
        assertFalse(retained.isRecorded)
        assertTrue(pixelsOf { retained.draw(it) }.all { it == 0 })

        TriangleBatch().apply { addSquare(0f, 0f, red) }.draw(retained.beginRecording(0f, 0f, 8f, 4f))
        retained.endRecording()
        assertTrue(retained.isRecorded)
        retained.clear()

        assertFalse(retained.isRecorded)
        assertTrue(pixelsOf { retained.draw(it) }.all { it == 0 })
    }

    @Test
    fun `recording calls out of order are refused`() {
        val retained = RetainedDrawing()

        assertFailsWith<IllegalStateException> { retained.endRecording() }
        retained.beginRecording(0f, 0f, 1f, 1f)
        assertFailsWith<IllegalStateException> { retained.beginRecording(0f, 0f, 1f, 1f) }
        assertFailsWith<IllegalStateException> { retained.clear() }
    }
}

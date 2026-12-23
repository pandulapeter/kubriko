/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.sprites

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.sprites.pixels.Pixel
import com.pandulapeter.kubrikoCreator.sprites.pixels.PixelImage
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.testing.uiTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SpriteToolColumnTest {
    private val tools = mapOf(
        SpriteTool.PENCIL to ("Pencil (B)" to Key.B),
        SpriteTool.ERASER to ("Eraser (E)" to Key.E),
        SpriteTool.LINE to ("Line (L)" to Key.L),
        SpriteTool.RECTANGLE to ("Rectangle (R)" to Key.R),
        SpriteTool.ELLIPSE to ("Ellipse (O)" to Key.O),
        SpriteTool.FILL to ("Fill (G)" to Key.G),
        SpriteTool.PICKER to ("Pick a color (I)" to Key.I),
        SpriteTool.SELECT to ("Select (S)" to Key.S),
    )

    @Test
    fun everyToolIsChosenByAClickAndByTheKeyItsLabelNames() = uiTest(width = 900, height = 560) {
        assertEquals(SpriteTool.entries, tools.keys.toList())
        val file = File(testDirectory(), "hero.png").apply { writeBytes(PixelImage(4, 4).toPng()) }
        val state = SpriteEditorState()
        showing { SpriteEditor(path = "drawable/hero.png", file = file, sheet = null, revision = 0, state = state, editing = SpriteEditing(), modifier = Modifier.fillMaxSize()) }
        waitUntil(timeoutMillis = 5_000) { state.draft != null }
        tools.entries.reversed().forEach { (tool, face) ->
            onNodeWithContentDescription(face.first, substring = true).performClick()
            assertEquals(tool, state.tool, "clicked")
        }
        val pencil = onNodeWithContentDescription("Pencil (B)")
        pencil.requestFocus()
        tools.entries.reversed().forEach { (tool, face) ->
            pencil.performKeyInput { pressKey(face.second) }
            assertEquals(tool, state.tool, "its key pressed")
        }
    }

    @Test
    fun theToolChosenDrawsOnThePixelsUnderThePointerAtEveryZoom() = uiTest {
        val red = 0xFFFF0000.toInt()
        val blue = 0xFF0000FF.toInt()
        val drawn = mutableListOf<List<Pixel>>()
        val state = SpriteEditorState().apply { primaryColor = blue }
        val frame = PixelImage(4, 4, IntArray(16) { red })
        showing {
            Row {
                SpriteToolColumn(state = state)
                SpriteCanvas(frame = frame, state = state, onDraw = { drawn += it }, modifier = Modifier.testTag(CANVAS).size(300.dp))
            }
        }
        // The frame is in the middle of the canvas, and the canvas reaches a pixel past each of its sides even at the largest zoom.
        val canvas = onNodeWithTag(CANVAS).fetchSemanticsNode().size.also { assertTrue(it.width >= 6 * SpriteEditorState.ZOOM_STEPS.last()) }
        fun middleOf(x: Int, y: Int) = Offset(canvas.width / 2 + (x - 1.5f) * state.zoom, canvas.height / 2 + (y - 1.5f) * state.zoom)
        fun drag(from: Offset, to: Offset) = onNodeWithTag(CANVAS).performMouseInput {
            moveTo(from)
            press()
            moveTo(to)
            release()
        }
        repeat(SpriteEditorState.ZOOM_STEPS.size) { state.zoomOut() }
        SpriteEditorState.ZOOM_STEPS.forEach { zoom ->
            assertEquals(zoom, state.zoom)
            drawn.clear()
            onNodeWithContentDescription("Eraser (E)").performClick()
            drag(middleOf(-1, 1), middleOf(4, 1))
            onNodeWithContentDescription("Rectangle (R)").performClick()
            drag(middleOf(3, 3), middleOf(2, 1))
            assertEquals(2, drawn.size, "at $zoom")
            assertEquals((0..3).map { Pixel(it, 1, PixelImage.TRANSPARENT) }, drawn.first(), "at $zoom")
            assertEquals((1..3).flatMap { y -> (2..3).map { x -> Pixel(x, y, blue) } }, drawn.last(), "at $zoom")
            state.zoomIn()
            waitForIdle()
        }
    }

    private companion object {
        const val CANVAS = "canvas"
    }
}

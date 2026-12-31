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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toOffset
import com.pandulapeter.kubrikoCreator.sprites.pixels.PixelImage
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.OddWindow
import com.pandulapeter.kubrikoCreator.ui.resize
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Random strokes and pans on a sprite's canvas, while the window is resized and notices come and go above it, against the same ones
 * on a canvas left alone: what is drawn, and how far the frame is moved, has to be the same.
 */
@OptIn(ExperimentalTestApi::class)
class SpriteCanvasRandomWindowTest {
    /**
     * Makes [STEPS] random strokes and pans of [seed], returning what each left. The window is changed by [windows], or left as it is
     * for null.
     */
    private fun edit(seed: Int, windows: Random?): List<String> {
        var frame by mutableStateOf(PixelImage(32, 32))
        var noticeHeight by mutableIntStateOf(0)
        val state = SpriteEditorState()
        val steps = mutableListOf<String>()
        uiTest(900, 700) {
            showing {
                Column {
                    Spacer(Modifier.height(noticeHeight.dp))
                    SpriteCanvas(frame = frame, state = state, onDraw = { frame = frame.with(it) }, modifier = Modifier.testTag(CANVAS).weight(1f).fillMaxWidth())
                }
            }
            val canvas = onNodeWithTag(CANVAS)
            val window = onNode(isRoot())
            fun changeWindow() {
                if (windows == null || windows.nextInt(3) == 0) return
                noticeHeight = windows.nextInt(3) * 40
                resize(OddWindow(windows.nextInt(400, 901), windows.nextInt(420, 701)))
                waitForIdle()
            }
            repeat(STEPS) { step ->
                val random = Random(seed * 1_000 + step)
                changeWindow()
                canvas.performMouseInput {
                    moveTo(topLeft)
                    moveTo(center)
                }
                waitForIdle()
                val isPanning = random.nextInt(3) == 0
                val button = if (isPanning) MouseButton.Tertiary else MouseButton.Primary
                val from = IntOffset(random.nextInt(8, 24), random.nextInt(8, 24))
                state.primaryColor = OPAQUE or random.nextInt(0x1000000)
                val center = checkNotNull(state.cursor) { "Seed $seed, step $step: the pointer is on the canvas." }
                window.performMouseInput {
                    moveBy((from - center).toOffset() * state.zoom.toFloat())
                    press(button)
                }
                repeat(4) {
                    changeWindow()
                    // Whole pixels of the frame, so that rounding can't take a stroke to another one.
                    val by = IntOffset(random.nextInt(-2, 3), random.nextInt(-2, 3)).toOffset() * (if (isPanning) 1f else state.zoom.toFloat())
                    window.performMouseInput { moveBy(by) }
                }
                changeWindow()
                window.performMouseInput { release(button) }
                waitForIdle()
                steps += "$step ${if (isPanning) "pan" else "stroke"} from $from: moved by ${state.pan}, ${frame.toIntArray().contentHashCode()}"
            }
        }
        return steps
    }

    @Test
    fun whatIsDrawnInAWindowThatChangesIsWhatIsDrawnInOneThatDoesNot() {
        val seeds = if (System.getenv("KUBRIKO_STRESS").isNullOrEmpty()) 2 else 30
        for (seed in 0 until seeds) assertEquals(edit(seed, windows = null), edit(seed, windows = Random(seed)), "Seed $seed")
    }

    private companion object {
        const val STEPS = 20
        const val CANVAS = "canvas"
        const val OPAQUE = 0xFF shl 24
    }
}

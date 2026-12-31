/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.components.PanelWidths.Panel
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PanelSplitterTest {
    private var widths by mutableStateOf(emptyMap<String, Float>())
    private var changes = 0
    private var resets = 0

    @Test
    fun draggingResizesThePanelSavingOnceAndDoubleClickingGivesItsDefaultWidthBack() = uiTest(width = 800, height = 400) {
        showing {
            val layout = remember(widths) {
                PanelLayout(
                    sizes = widths,
                    onSizeChange = { panel, width ->
                        changes++
                        widths = widths + (panel.id to width.value)
                    },
                    onSizeReset = { panel ->
                        resets++
                        widths = widths - panel.id
                    },
                )
            }
            BoxWithConstraints {
                val row = PanelRow(maxWidth, panelsInRow = 1)
                val width = rememberPanelWidth(Panel.SIDEBAR, layout)
                Row {
                    Box(Modifier.testTag("panel").sidePanel(width.widthIn(row)))
                    PanelSplitter(width, row)
                }
            }
        }
        val defaultWidth = panelWidth()
        onNodeWithContentDescription("Drag to resize or use the arrow keys, double-click or press Enter for the default width").performTouchInput {
            swipeRight(startX = centerX, endX = centerX + 80f, durationMillis = 200)
        }
        waitForIdle()
        assertTrue(panelWidth() > defaultWidth, "The panel is ${panelWidth()} wide, not wider than its default $defaultWidth")
        assertEquals(1, changes)
        assertEquals(setOf("sidebar"), widths.keys)
        saveSnapshot("panel-splitter-dragged")
        onNodeWithContentDescription("Drag to resize or use the arrow keys, double-click or press Enter for the default width").performMouseInput { doubleClick() }
        waitForIdle()
        assertEquals(defaultWidth, panelWidth())
        assertEquals(1, resets)
        assertEquals(emptyMap(), widths)
    }

    @Test
    fun theArrowKeysResizeThePanelAndEnterGivesItsDefaultWidthBack() = uiTest(width = 800, height = 400) {
        showing {
            val layout = remember(widths) {
                PanelLayout(
                    sizes = widths,
                    onSizeChange = { panel, width -> widths = widths + (panel.id to width.value) },
                    onSizeReset = { panel -> widths = widths - panel.id },
                )
            }
            BoxWithConstraints {
                val row = PanelRow(maxWidth, panelsInRow = 1)
                val width = rememberPanelWidth(Panel.SIDEBAR, layout)
                Row {
                    Box(Modifier.testTag("panel").sidePanel(width.widthIn(row)))
                    PanelSplitter(width, row)
                }
            }
        }
        val defaultWidth = panelWidth()
        val splitter = onNodeWithContentDescription("arrow keys", substring = true)
        fun press(key: Key) {
            splitter.performKeyInput { pressKey(key) }
            waitForIdle()
        }
        splitter.requestFocus()
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        assertAbout(defaultWidth + 32.dp, panelWidth())
        saveSnapshot("panel-splitter-focused")
        press(Key.DirectionLeft)
        assertAbout(defaultWidth + 16.dp, panelWidth())
        press(Key.DirectionUp)
        assertAbout(defaultWidth + 16.dp, panelWidth())
        press(Key.Enter)
        assertEquals(defaultWidth, panelWidth())
        assertEquals(emptyMap(), widths)
    }

    @Test
    fun draggingAHorizontalSplitterUpGrowsThePanelBelowItWithinMostOfTheColumn() = uiTest(width = 400, height = 600) {
        showing {
            val layout = remember(widths) {
                PanelLayout(
                    sizes = widths,
                    onSizeChange = { panel, height ->
                        changes++
                        widths = widths + (panel.id to height.value)
                    },
                    onSizeReset = { panel ->
                        resets++
                        widths = widths - panel.id
                    },
                )
            }
            BoxWithConstraints {
                val available = maxHeight
                val height = rememberPanelHeight(Panel.CONSOLE, layout)
                Column {
                    Box(Modifier.weight(1f))
                    PanelSplitter(height, available)
                    Box(Modifier.testTag("panel").fillMaxWidth().height(height.heightIn(available)))
                }
            }
        }
        val defaultHeight = panelHeight()
        onNodeWithContentDescription("Drag to resize or use the arrow keys, double-click or press Enter for the default height").performTouchInput {
            swipeUp(startY = centerY, endY = centerY - 80f, durationMillis = 200)
        }
        waitForIdle()
        assertTrue(panelHeight() > defaultHeight, "The panel is ${panelHeight()} tall, not taller than its default $defaultHeight")
        assertEquals(setOf("console"), widths.keys)
        onNodeWithContentDescription("Drag to resize or use the arrow keys, double-click or press Enter for the default height").performTouchInput {
            swipeUp(startY = centerY, endY = 0f, durationMillis = 200)
        }
        waitForIdle()
        val columnHeight = onRoot().getBoundsInRoot().let { it.bottom - it.top }
        assertTrue(panelHeight() <= columnHeight * 0.6f + 1.dp, "The panel is ${panelHeight()} tall, more than most of $columnHeight")
        onNodeWithContentDescription("Drag to resize or use the arrow keys, double-click or press Enter for the default height").performMouseInput { doubleClick() }
        waitForIdle()
        assertEquals(defaultHeight, panelHeight())
        assertEquals(emptyMap(), widths)
    }

    @Test
    fun aBottomPanelInALowColumnIsEnlargedOverTheRoomItLeavesByItselfAndTheHeightKeptIsNeverTheLimits() = uiTest(width = 400, height = 600) {
        widths = mapOf("console" to 300f)
        var columnHeight by mutableStateOf(400.dp)
        showing {
            val layout = remember(widths) {
                PanelLayout(
                    sizes = widths,
                    onSizeChange = { panel, height -> widths = widths + (panel.id to height.value) },
                    onSizeReset = { panel -> widths = widths - panel.id },
                )
            }
            val height = rememberPanelHeight(Panel.CONSOLE, layout)
            Column(Modifier.height(columnHeight)) {
                Box(Modifier.weight(1f))
                PanelSplitter(height, columnHeight)
                Box(Modifier.testTag("panel").fillMaxWidth().height(height.heightIn(columnHeight)))
            }
        }
        val splitter = onNodeWithContentDescription("arrow keys", substring = true)
        fun press(key: Key, times: Int = 1) {
            splitter.requestFocus()
            repeat(times) {
                splitter.performKeyInput { pressKey(key) }
                waitForIdle()
            }
        }
        assertAbout(80.dp, panelHeight())
        press(Key.DirectionDown)
        assertAbout(80.dp, panelHeight())
        assertEquals(mapOf("console" to 300f), widths, "The window made it 80 dp, not the user.")
        press(Key.DirectionUp, times = 4)
        assertAbout(144.dp, panelHeight())
        assertEquals(144f, widths.getValue("console"), 0.5f)
        widths = mapOf("console" to 300f)
        waitForIdle()
        assertAbout(80.dp, panelHeight())
        press(Key.DirectionUp, times = 20)
        assertAbout(240.dp, panelHeight())
        assertTrue(widths.getValue("console") >= 224f)
        columnHeight = 390.dp
        waitForIdle()
        assertAbout(230.dp, panelHeight())
        columnHeight = 600.dp
        waitForIdle()
        assertTrue(panelHeight() >= 239.dp, "${panelHeight()}")
    }

    @Test
    fun aBottomPanelKeepsAFewLinesAndLeavesTheEditorAboveItSomeRoom() {
        assertEquals(80.dp, clampedPanelHeight(10.dp, 600.dp))
        assertEquals(200.dp, clampedPanelHeight(200.dp, 600.dp))
        assertEquals(1_000.dp * 0.6f, clampedPanelHeight(900.dp, 1_000.dp))
        assertEquals(240.dp, clampedPanelHeight(500.dp, 600.dp))
        assertEquals(80.dp, clampedPanelHeight(200.dp, 100.dp))
    }

    private fun androidx.compose.ui.test.ComposeUiTest.panelHeight(): Dp = onNodeWithTag("panel").getBoundsInRoot().let { it.bottom - it.top }

    private fun androidx.compose.ui.test.ComposeUiTest.panelWidth(): Dp = onNodeWithTag("panel").getBoundsInRoot().let { it.right - it.left }

    /**
     * Within the pixel a width is rounded to.
     */
    private fun assertAbout(expected: Dp, actual: Dp) = assertTrue(abs((expected - actual).value) < 1f, "Expected about $expected but was $actual")
}

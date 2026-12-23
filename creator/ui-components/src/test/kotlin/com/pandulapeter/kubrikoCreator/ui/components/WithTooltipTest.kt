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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class WithTooltipTest {

    @Test
    fun tabShowsTheTooltipOfWhatItReachesUntilAnotherKeyOrElement() = uiTest(width = 400, height = 120) {
        showing {
            Row {
                listOf("One", "Two").forEach { name -> WithTooltip(label = "About $name", shortcut = "F$name") { TextButton(onClick = {}) { Text(name) } } }
            }
        }
        fun press(key: Key) {
            onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(key) }
            waitForIdle()
        }
        onNodeWithText("One").performClick()
        waitForIdle()
        onNodeWithText("About One").assertDoesNotExist()
        press(Key.Tab)
        onNodeWithText("About Two").assertExists()
        saveSnapshot("tooltip-by-tab")
        press(Key.DirectionDown)
        onNodeWithText("About Two").assertDoesNotExist()
    }

    @Test
    fun aTooltipShownByTabLetsTheMouseThroughAndLeavesWithItsClick() = uiTest(width = 400, height = 200) {
        var clicks = 0
        showing {
            Column {
                TextButton(onClick = {}) { Text("Before") }
                WithTooltip(label = "About One") { TextButton(onClick = {}) { Text("One") } }
                TextButton(onClick = { clicks++ }) { Text("Below") }
            }
        }
        onNodeWithText("Before").performClick()
        waitForIdle()
        pressTab()
        val tooltip = onNodeWithText("About One").fetchSemanticsNode().boundsInWindow
        val covered = onNodeWithText("Below").fetchSemanticsNode().boundsInWindow.center
        assertTrue(tooltip.contains(covered), "The tooltip at $tooltip covers $covered.")
        onNodeWithText("Below").performMouseInput { click() }
        waitForIdle()
        assertEquals(1, clicks)
        onNodeWithText("About One").assertDoesNotExist()
    }

    @Test
    fun aTooltipShownByTabLeavesWhenThePointerComes() = uiTest(width = 400, height = 200) {
        showing {
            Column {
                TextButton(onClick = {}) { Text("Before") }
                WithTooltip(label = "About One") { TextButton(onClick = {}) { Text("One") } }
            }
        }
        onNodeWithText("Before").performClick()
        waitForIdle()
        pressTab()
        onNodeWithText("About One").assertExists()
        mainClock.autoAdvance = false
        onNodeWithText("One").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(100)
        onNodeWithText("About One").assertDoesNotExist()
    }

    private fun ComposeUiTest.pressTab() {
        onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
    }
}

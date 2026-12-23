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

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test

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
}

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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.foundation.FieldEdits
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@OptIn(ExperimentalTestApi::class)
class WaitingMarkTest {

    private fun ComposeUiTest.pixelsOf(tag: String) = onNodeWithTag(tag).captureToImage().toPixelMap().buffer.toList()

    @Test
    fun aFieldIsMarkedOnlyOnceItsEditWaitedForAWhileAndUntilItIsMade() = listOf(ThemeChoice.DARK to "dark", ThemeChoice.LIGHT to "light").forEach { (theme, name) ->
        uiTest(height = 200) {
            var value by mutableStateOf("Ball")
            var settle: (Boolean) -> Unit = {}
            showing(theme) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompactTextField(modifier = Modifier.testTag("edited"), label = "Name", value = value, onValueChange = { value = it; settle = FieldEdits.holding() })
                    CompactTextField(modifier = Modifier.testTag("other"), label = "Other", value = "Paddle", onValueChange = {})
                }
            }
            onNodeWithTag("edited").performTextReplacement("Balloon")
            onNodeWithTag("other").requestFocus()
            waitForIdle()
            val unmarked = pixelsOf("edited")
            mainClock.advanceTimeBy(1_000)
            waitForIdle()
            assertNotEquals(unmarked, pixelsOf("edited"))
            saveSnapshot("field-waiting-$name")
            runOnIdle { settle(true) }
            mainClock.advanceTimeBy(1_000)
            waitForIdle()
            assertEquals(unmarked, pixelsOf("edited"))
        }
    }
}

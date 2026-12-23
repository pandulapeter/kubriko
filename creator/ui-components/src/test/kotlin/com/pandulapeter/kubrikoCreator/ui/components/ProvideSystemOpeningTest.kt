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

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ProvideSystemOpeningTest {

    @Test
    fun whatCantBeOpenedIsShownToCopyInstead() = uiTest(width = 700, height = 400) {
        val opened = mutableListOf<String>()
        var canOpen = false
        val open = { target: String -> if (canOpen) opened += target else throw IOException("No application") }
        val openFile = { file: File -> open(file.path) }
        showing {
            ProvideSystemOpening(browse = open, open = openFile, ioDispatcher = Dispatchers.Unconfined) {
                val opening = LocalSystemOpening.current
                TextButton(onClick = { opening.openAddress("https://nodejs.org/en/download") }) { Text("Install Node") }
            }
        }
        onNodeWithText("Install Node").performClick()
        onNodeWithText("https://nodejs.org/en/download").assertExists()
        saveSnapshot("unopened-address")
        onNodeWithText("Close").performClick()
        onNodeWithText("https://nodejs.org/en/download").assertDoesNotExist()
        canOpen = true
        onNodeWithText("Install Node").performClick()
        waitForIdle()
        assertEquals(listOf("https://nodejs.org/en/download"), opened)
        onNodeWithText("Close").assertDoesNotExist()
    }
}

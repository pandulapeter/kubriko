/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class AssistantBusyDialogTest {

    @Test
    fun theDialogOffersToStopAndLeaveOrToKeepWorking() = uiTest(width = 720, height = 400) {
        val answers = mutableListOf<String>()
        showing { AssistantBusyDialog(onStopAndLeave = { answers += "leave" }, onKeepWorking = { answers += "keep" }) }
        onNodeWithText("The assistant is still working").assertExists()
        saveSnapshot("assistant-busy")
        onNodeWithText("Keep working").performClick()
        onNodeWithText("Stop and leave").performClick()
        assertEquals(listOf("keep", "leave"), answers)
    }
}

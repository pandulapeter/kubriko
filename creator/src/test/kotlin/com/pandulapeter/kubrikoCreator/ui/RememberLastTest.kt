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

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class RememberLastTest {

    @Test
    fun theLastValueStaysOnceThereIsNone() = uiTest {
        var value by mutableStateOf<String?>(null)
        showing { Text(rememberLast(value) ?: "Nothing yet") }
        onNodeWithText("Nothing yet").assertIsDisplayed()
        value = "First"
        onNodeWithText("First").assertIsDisplayed()
        value = null
        onNodeWithText("First").assertIsDisplayed()
        value = "Second"
        onNodeWithText("Second").assertIsDisplayed()
    }
}

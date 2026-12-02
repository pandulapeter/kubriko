/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.uiComponents

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class TextInputTest {

    @Test
    fun typingIsReportedAndShown() = runDesktopComposeUiTest {
        var value by mutableStateOf("ab")
        val reported = mutableListOf<String>()
        setContent {
            TextInput(modifier = Modifier.testTag(TAG), value = value, onValueChanged = { reported += it; value = it })
        }
        onNodeWithTag(TAG).performClick()
        onNodeWithTag(TAG).performTextInput("c")
        waitForIdle()
        assertEquals(listOf("abc"), reported)
        onNodeWithTag(TAG).assertTextEquals("abc")
    }

    @Test
    fun anEditTheCallerDoesNotTakeUpIsUndone() = runDesktopComposeUiTest {
        setContent {
            TextInput(modifier = Modifier.testTag(TAG), value = "ab", onValueChanged = {})
        }
        onNodeWithTag(TAG).performClick()
        onNodeWithTag(TAG).performTextInput("c")
        waitForIdle()
        onNodeWithTag(TAG).assertTextEquals("ab")
    }

    @Test
    fun aValueChangedElsewhereReplacesTheTextWithoutBeingReported() = runDesktopComposeUiTest {
        var value by mutableStateOf("ab")
        val reported = mutableListOf<String>()
        setContent {
            TextInput(modifier = Modifier.testTag(TAG), value = value, onValueChanged = { reported += it })
        }
        value = "xyz"
        waitForIdle()
        onNodeWithTag(TAG).assertTextEquals("xyz")
        assertEquals(emptyList(), reported)
    }

    @Test
    fun leavingTheCompositionWhileFocusedReportsTheFocusLost() = runDesktopComposeUiTest {
        var isShown by mutableStateOf(true)
        val focusChanges = mutableListOf<Boolean>()
        setContent {
            if (isShown) {
                TextInput(modifier = Modifier.testTag(TAG), value = "", onValueChanged = {}, onFocusChanged = { focusChanges += it })
            }
        }
        onNodeWithTag(TAG).performClick()
        waitForIdle()
        isShown = false
        waitForIdle()
        assertEquals(listOf(true, false), focusChanges)
    }

    private companion object {
        const val TAG = "textInput"
    }
}

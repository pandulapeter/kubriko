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

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.text.TextRange
import com.pandulapeter.kubrikoCreator.foundation.FieldEdits
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlinx.coroutines.awaitCancellation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class FieldTextStateTest {

    @Test
    fun anEditNobodyTakesIsPutBackOnlyOnceTheInputMethodIsDoneComposing() = uiTest {
        var isComposing by mutableStateOf(true)
        lateinit var state: TextFieldState
        showing { state = rememberFieldTextState(value = "a", onValueChange = {}, isComposing = { isComposing }) }
        waitForIdle()
        runOnIdle { state.edit { append("n") } }
        waitForIdle()
        assertEquals("an", state.text.toString())
        isComposing = false
        waitForIdle()
        assertEquals("a", state.text.toString())
    }

    @Test
    fun whatIsTypedStaysWhileItWaitsAndIsPutBackOnceItIsRefused() = uiTest {
        lateinit var settle: (Boolean) -> Unit
        lateinit var state: TextFieldState
        showing { state = rememberFieldTextState(value = "a", onValueChange = { settle = FieldEdits.holding() }) }
        waitForIdle()
        runOnIdle { state.edit { append("n") } }
        waitForIdle()
        assertEquals("an", state.text.toString())
        runOnIdle { settle(false) }
        waitForIdle()
        assertEquals("a", state.text.toString())
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun whatAnInputMethodComposesIsKnownToTheField() = uiTest {
        var request: PlatformTextInputMethodRequest? = null
        lateinit var state: TextFieldState
        showing {
            InterceptPlatformTextInput(
                interceptor = { started, _ ->
                    request = started
                    awaitCancellation()
                },
            ) {
                state = remember { TextFieldState("a", TextRange(1)) }
                CompactTextField(state = state)
            }
        }
        onNode(hasSetTextAction()).requestFocus()
        waitForIdle()
        runOnIdle { assertNotNull(request).editText { setComposingText("n", 1) } }
        assertEquals(TextRange(1, 2), state.composition)
        runOnIdle { assertNotNull(request).editText { commitText("ñ", 1) } }
        assertNull(state.composition)
        assertEquals("añ", state.text.toString())
    }
}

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
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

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
}

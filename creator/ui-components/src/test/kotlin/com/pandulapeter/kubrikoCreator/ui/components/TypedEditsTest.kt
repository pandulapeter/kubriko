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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class TypedEditsTest {

    @Test
    fun isTypingOnlyInsideTyping() {
        assertFalse(TypedEdits.isTyping)
        assertTrue(TypedEdits.typing { TypedEdits.isTyping })
        assertFalse(TypedEdits.isTyping)
    }

    @Test
    fun isTypingIsClearedWhenTheBlockThrows() {
        assertFailsWith<IllegalStateException> { TypedEdits.typing { error("rejected") } }
        assertFalse(TypedEdits.isTyping)
    }

    @Test
    fun nestedTypingStaysTypingUntilTheOuterEnds() {
        TypedEdits.typing {
            TypedEdits.typing { }
            assertTrue(TypedEdits.isTyping)
        }
        assertFalse(TypedEdits.isTyping)
    }

    @Test
    fun whatIsTypedIntoAFieldIsReportedAsTyped() = uiTest {
        val reports = mutableListOf<Pair<Float, String?>>()
        showing { NumberField(label = "Width", value = 1f, onValueChange = { reports += it to TypedEdits.current?.text }) }
        onNode(hasSetTextAction()).performTextInput("2,0")
        waitForIdle()
        assertEquals(12f to "12,0", reports.last())
        assertFalse(TypedEdits.isTyping)
    }
}

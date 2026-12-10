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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class UserActivityTest {
    private var now = 10_000L
    private val activity = UserActivity { now }

    @Test
    fun theUserIsIdleBeforeAnyInput() {
        assertFalse(activity.isBusy())
        assertEquals(0, activity.remainingBusyInMillis())
    }

    @Test
    fun theUserIsBusyRightAfterInput() {
        activity.onInput()
        assertTrue(activity.isBusy())
        now += 2_999
        assertTrue(activity.isBusy())
        assertEquals(1, activity.remainingBusyInMillis())
    }

    @Test
    fun theUserIsIdleThreeSecondsAfterTheLastInput() {
        activity.onInput()
        now += 3_000
        assertFalse(activity.isBusy())
        assertEquals(0, activity.remainingBusyInMillis())
    }

    @Test
    fun aForgottenInputLeavesTheUserIdle() {
        activity.onInput()
        activity.forget()
        assertFalse(activity.isBusy())
    }

    @Test
    fun keysAndClicksInsideAreReportedAndStillReachWhatIsInside() = uiTest(width = 300, height = 200) {
        var text by mutableStateOf("")
        var inputs = 0
        var keysReceived = 0
        showing {
            Box(Modifier.size(200.dp).testTag("area").reportingUserInput { inputs++ }) {
                BasicTextField(value = text, onValueChange = { text = it }, modifier = Modifier.testTag("field").onKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown) keysReceived++
                    false
                })
            }
        }
        onNodeWithTag("area").performMouseInput { click() }
        waitForIdle()
        assertEquals(1, inputs)
        onNodeWithTag("field").performClick()
        waitForIdle()
        assertEquals(2, inputs)
        onNodeWithTag("field").performKeyInput { pressKey(Key.A) }
        waitForIdle()
        assertEquals(3, inputs)
        assertEquals(1, keysReceived, "the field still gets the key")
    }
}

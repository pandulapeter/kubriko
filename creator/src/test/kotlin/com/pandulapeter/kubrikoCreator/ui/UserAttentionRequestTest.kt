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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.ExperimentalTestApi
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class UserAttentionRequestTest {

    @Test
    fun theUserIsAskedOnceWhenAnAnswerIsNeededWhileTheWindowIsInTheBackground() = uiTest(width = 200, height = 100) {
        var requests = 0
        var isNeeded by mutableStateOf(false)
        showing { InWindow(isFocused = false) { UserAttentionRequest(isNeeded = isNeeded, request = { requests++ }) } }
        waitForIdle()
        assertEquals(0, requests)
        isNeeded = true
        waitForIdle()
        assertEquals(1, requests)
        isNeeded = false
        waitForIdle()
        isNeeded = true
        waitForIdle()
        assertEquals(2, requests, "each new wait asks again")
    }

    @Test
    fun theUserIsNotAskedWhileTheWindowIsFocused() = uiTest(width = 200, height = 100) {
        var requests = 0
        showing { InWindow(isFocused = true) { UserAttentionRequest(isNeeded = true, request = { requests++ }) } }
        waitForIdle()
        assertEquals(0, requests)
    }

    @Composable
    private fun InWindow(
        isFocused: Boolean,
        content: @Composable () -> Unit,
    ) {
        val window = LocalWindowInfo.current
        val windowInfo = object : WindowInfo by window {
            override val isWindowFocused = isFocused
        }
        CompositionLocalProvider(LocalWindowInfo provides windowInfo, content = content)
    }
}

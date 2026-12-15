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

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class WorkspaceHintTest {

    private fun ComposeUiTest.bounds(text: String): Rect = onNodeWithText(text).fetchSemanticsNode().boundsInRoot

    @Test
    fun withRoomTheCardsStandSideBySideAndShrinkTogether() = uiTest(width = 760, height = 700) {
        showing { WorkspaceHint(Modifier.fillMaxSize()) }
        val cast = bounds("The cast")
        val scenes = bounds("The scenes")
        assertEquals(cast.top, scenes.top)
        assertTrue(scenes.left > cast.right)
        onNodeWithText("make something new with the + at the top of the list", substring = true).assertIsDisplayed()
        saveSnapshot("workspace-hint-side-by-side")
    }

    @Test
    fun withoutRoomTheCardsAreStackedRatherThanOneBeingSqueezed() = uiTest(width = 520, height = 700) {
        showing { WorkspaceHint(Modifier.fillMaxSize()) }
        val cast = bounds("The cast")
        val scenes = bounds("The scenes")
        assertEquals(cast.left, scenes.left)
        assertTrue(scenes.top > cast.bottom)
        saveSnapshot("workspace-hint-stacked")
    }

    @Test
    fun theHintSaysWhereTheAssistantIsOnlyWhileAiFeaturesAreOn() = uiTest(width = 760, height = 700) {
        var isAiEnabled by mutableStateOf(true)
        showing { CompositionLocalProvider(LocalIsAiEnabled provides isAiEnabled) { WorkspaceHint(Modifier.fillMaxSize()) } }
        onNodeWithText("Or say what you want to the assistant: AI, in the toolbar, opens it.").assertIsDisplayed()
        isAiEnabled = false
        waitForIdle()
        onNodeWithText("assistant", substring = true).assertDoesNotExist()
        onNodeWithText("by pressing Shift twice", substring = true).assertIsDisplayed()
        onNodeWithText("Press Play whenever you want to see your game in action.").assertIsDisplayed()
    }
}

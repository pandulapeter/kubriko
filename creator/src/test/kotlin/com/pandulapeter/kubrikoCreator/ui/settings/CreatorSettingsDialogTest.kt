/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.settings

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.settings.CreatorSettings
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CreatorSettingsDialogTest {

    private fun ComposeUiTest.showSettings(onInterfaceScaleChange: (Float) -> Unit = {}) = showing {
        CreatorSettingsDialog(
            settings = CreatorSettings(),
            homeFolder = File("/Users/me"),
            onAiEnabledChange = {},
            onThemeChange = {},
            onInterfaceScaleChange = onInterfaceScaleChange,
            onDefaultProjectFolderChange = {},
            onFollowingAiChange = {},
            onAiFollowDelayChange = {},
            onTurnReviewShownChange = {},
            onConversationProjectsKeptChange = {},
            onSceneGridSizeChange = {},
            onSnappingToGridChange = {},
            onDismiss = {},
        )
    }

    private fun ComposeUiTest.boundsOf(text: String) = onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    @Test
    fun theSizeCreatorStartsAtIsAHundredPercent() = uiTest(width = 960, height = 600) {
        showSettings()
        onNodeWithText("100%").assertIsSelected()
        listOf("88%", "118%", "135%", "153%").forEach { onNodeWithText(it).assertIsNotSelected() }
    }

    @Test
    fun aSizePickedIsSentAsTheScaleThatIsSaved() = uiTest(width = 960, height = 600) {
        val scales = mutableListOf<Float>()
        showSettings(onInterfaceScaleChange = scales::add)
        listOf("88%", "100%", "118%", "135%", "153%").forEach { onNodeWithText(it).performClick() }
        assertEquals(listOf(0.75f, 0.85f, 1f, 1.15f, 1.3f), scales)
    }

    @Test
    fun theInterfaceSizeIsNamedOnOneLineAtTheSmallestWindow() = uiTest(width = 960, height = 600) {
        showSettings()
        assertEquals(boundsOf("Theme").height, boundsOf("Interface size").height)
        saveSnapshot("creator-settings-smallest-window")
    }

    @Test
    fun aControlTooWideForItsLabelsLineGoesUnderIt() = uiTest(width = 560, height = 600) {
        showSettings()
        onNodeWithText("Interface size", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(boundsOf("Theme").height, boundsOf("Interface size").height)
        assertTrue(boundsOf("88%").top >= boundsOf("Interface size").bottom)
        saveSnapshot("creator-settings-narrow")
    }
}

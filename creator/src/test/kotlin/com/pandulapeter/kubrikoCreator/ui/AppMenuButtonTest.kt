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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class AppMenuButtonTest {

    private fun ComposeUiTest.open(menu: String) {
        onNodeWithContentDescription("Menu").performClick()
        waitForIdle()
        onNodeWithText(menu).performClick()
        waitForIdle()
    }

    @Test
    fun theFileMenuClosesTheProjectAndShowsWhatCantBeDoneAsDisabled() = uiTest(width = 520, height = 320) {
        var closings = 0
        val actions = AppActions(hasSystemMenuBar = false).apply { ofWindow = mapOf(AppAction.CLOSE_PROJECT to { closings++ }) }
        showing { CompositionLocalProvider(LocalAppActions provides actions) { AppMenuButton() } }
        open("File")
        onNodeWithText("New project…").assertIsNotEnabled()
        onNodeWithText("Kubriko Creator settings").assertIsNotEnabled()
        saveSnapshot("app-menu-file")
        onNodeWithText("Close project").assertIsEnabled().performClick()
        assertEquals(1, closings)
    }

    @Test
    fun theViewMenuHasTheAiPanelOnlyWithAiFeaturesOn() = uiTest(width = 520, height = 320) {
        showing { CompositionLocalProvider(LocalIsAiEnabled provides false) { AppMenuButton() } }
        open("View")
        onNodeWithText("Quick open…").assertExists()
        onNodeWithText("AI").assertDoesNotExist()
    }

    @Test
    fun theSystemsMenuBarLeavesTheSettingsToItsOwnAppMenu() {
        assertEquals(
            listOf(AppAction.NEW_PROJECT, AppAction.OPEN_PROJECT, AppAction.CLOSE_PROJECT),
            appMenus(isAiEnabled = true, hasSystemMenuBar = true).first().actions,
        )
        assertEquals(true, appMenus(isAiEnabled = true, hasSystemMenuBar = true).any { AppAction.TOGGLE_AI in it.actions })
    }
}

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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.workspace.entryPoint
import com.pandulapeter.kubrikoCreator.workspace.entryPointsOf
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class GameModuleMenuTest {

    @Test
    fun theMenuListsEveryModuleByItsPathWithoutTheLeadingSeparatorAndChoosesTheGame() = uiTest(width = 480, height = 320) {
        val available = listOf(":", ":app:desktop", ":editor:model").map { entryPoint(EntryPoint.Kind.DESKTOP, it) } + entryPoint(EntryPoint.Kind.DESKTOP, ":tool", isTool = true)
        val chosen = mutableListOf<String>()
        showing {
            GameModuleMenu(
                entryPoints = entryPointsOf(available, desktop = available[1]),
                onChosen = { chosen += it.modulePath },
            )
        }
        onNodeWithText("app:desktop").performClick()
        waitForIdle()
        onNodeWithText("Root module").assertExists()
        onNodeWithText("tool").assertDoesNotExist()
        saveSnapshot("game-module-menu")
        onNodeWithText("editor:model").performClick()
        waitForIdle()
        onNodeWithText("Root module").assertDoesNotExist()
        assertEquals(listOf(":editor:model"), chosen)
    }
}

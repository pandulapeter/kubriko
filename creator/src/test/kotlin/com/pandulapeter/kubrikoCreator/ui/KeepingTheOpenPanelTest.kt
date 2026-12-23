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

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import com.pandulapeter.kubrikoCreator.project.LocalProjectStore
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.workspace.LastPanel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class KeepingTheOpenPanelTest {
    private val root = testDirectory()
    private val file = File(root, "${LocalProjectStore.FOLDER}/${LastPanel.FILE_NAME}")
    private val scope = CoroutineScope(Job() + Dispatchers.Unconfined)
    private val conversation = CompletableDeferred<Unit>()
    private val uiState = WorkspaceUiState()

    @AfterTest
    fun stop() = scope.cancel()

    private fun leaveWith(panel: String) {
        file.parentFile.mkdirs()
        file.writeText("""{"name":"$panel"}""")
    }

    private fun ComposeUiTest.open() {
        val lastPanel = LastPanel(root, scope, Dispatchers.Unconfined)
        showing { KeepingTheOpenPanel(uiState, lastPanel, conversation::await) }
        waitForIdle()
    }

    @Test
    fun thePanelLeftOpenIsOpenAgainAndWhatIsOpenedNextIsKept() = uiTest(width = 100, height = 100) {
        leaveWith("SEARCH")
        open()
        assertEquals(SidePanel.SEARCH, uiState.openPanel)
        runOnIdle { uiState.togglePanel(SidePanel.VERSION_CONTROL) }
        waitUntil(timeoutMillis = 5_000) { "VERSION_CONTROL" in file.readText() }
    }

    @Test
    fun theAiPanelOpensOnlyOnceAConversationIsThere() = uiTest(width = 100, height = 100) {
        leaveWith("AI")
        open()
        assertNull(uiState.openPanel)
        assertEquals("""{"name":"AI"}""", file.readText(), "It is still the one left open.")
        conversation.complete(Unit)
        waitForIdle()
        assertEquals(SidePanel.AI, uiState.openPanel)
    }

    @Test
    fun aPanelOpenedAndClosedMeanwhileIsNotOpenedOver() = uiTest(width = 100, height = 100) {
        leaveWith("AI")
        open()
        runOnIdle { repeat(2) { uiState.togglePanel(SidePanel.SEARCH) } }
        conversation.complete(Unit)
        waitForIdle()
        assertNull(uiState.openPanel)
    }

    @Test
    fun aPanelThisVersionDoesntHaveIsNone() = uiTest(width = 100, height = 100) {
        leaveWith("TIMELINE")
        open()
        assertNull(uiState.openPanel)
    }
}

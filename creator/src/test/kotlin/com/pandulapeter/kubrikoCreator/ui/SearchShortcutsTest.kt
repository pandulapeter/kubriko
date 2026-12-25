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

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.test.withKeysDown
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SearchShortcutsTest {

    @Test
    fun findInProjectOpensTheSearchPanelOnItsFieldLeavingTheUsagesItShowed() {
        val uiState = WorkspaceUiState()
        uiState.findUsages(RelationSubject.Type("Ball"))
        uiState.findInProject()
        assertEquals(SidePanel.SEARCH, uiState.openPanel)
        assertEquals(null, uiState.usagesSubject)
        assertTrue(uiState.searchFieldFocus.isPending)
    }

    @Test
    fun theFilterAndFindInProjectReachTheWorkspaceFromAFocusedElement() = uiTest(width = 200, height = 200) {
        val uiState = WorkspaceUiState()
        showing {
            val focusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) { focusRequester.requestFocus() }
            Box(Modifier.fillMaxSize().searchShortcuts(uiState)) {
                Box(Modifier.size(50.dp).focusRequester(focusRequester).focusable().testTag("focused"))
            }
        }
        onNodeWithTag("focused").performKeyInput { withKeyDown(shortcutKey) { pressKey(Key.F) } }
        assertTrue(uiState.sidebarFilter.focus.isPending)
        assertNull(uiState.openPanel)
        onNodeWithTag("focused").performKeyInput { withKeysDown(listOf(shortcutKey, Key.ShiftLeft)) { pressKey(Key.F) } }
        assertEquals(SidePanel.SEARCH, uiState.openPanel)
    }

    @Test
    fun theFilterShortcutFindsInTheFileBeingEditedInstead() = uiTest(width = 200, height = 200) {
        val uiState = WorkspaceUiState()
        uiState.code.open("src/Game.kt")
        uiState.code.onRead("src/Game.kt", "val speed = 1") { _, _, _, onResult -> onResult(true) }
        uiState.code.focusedPath = "src/Game.kt"
        uiState.code.stateOf("src/Game.kt")?.reveal(TextRange(4, 9))
        showing {
            val focusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) { focusRequester.requestFocus() }
            Box(Modifier.fillMaxSize().searchShortcuts(uiState)) {
                Box(Modifier.size(50.dp).focusRequester(focusRequester).focusable().testTag("focused"))
            }
        }
        onNodeWithTag("focused").performKeyInput { withKeyDown(shortcutKey) { pressKey(Key.F) } }
        assertFalse(uiState.sidebarFilter.focus.isPending)
        assertEquals("speed", uiState.code.stateOf("src/Game.kt")?.find?.query)
    }

    @Test
    fun aFocusRequestIsPendingUntilItIsTaken() {
        val request = FocusRequest()
        request.request()
        assertTrue(request.isPending)
        request.consume()
        assertFalse(request.isPending)
    }

    @Test
    fun shiftPressedTwiceOpensQuickOpenAndTheFocusedElementStillSeesBothPresses() = uiTest(width = 200, height = 200) {
        val uiState = WorkspaceUiState()
        val seen = mutableListOf<KeyEventType>()
        showing {
            val focusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) { focusRequester.requestFocus() }
            Box(Modifier.fillMaxSize().searchShortcuts(uiState)) {
                Box(
                    Modifier
                        .size(50.dp)
                        .focusRequester(focusRequester)
                        .focusable()
                        .testTag("focused")
                        .onKeyEvent { event -> false.also { if (event.key == Key.ShiftLeft) seen += event.type } },
                )
            }
        }
        onNodeWithTag("focused").performKeyInput {
            pressKey(Key.ShiftLeft)
            pressKey(Key.ShiftLeft)
        }
        assertTrue(uiState.isQuickOpenShown)
        assertEquals(listOf(KeyEventType.KeyDown, KeyEventType.KeyUp, KeyEventType.KeyDown, KeyEventType.KeyUp), seen)
    }

    @Test
    fun aClickBetweenTwoShiftsIsNoDoubleShift() = uiTest(width = 200, height = 200) {
        val uiState = WorkspaceUiState()
        showing {
            val focusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) { focusRequester.requestFocus() }
            Box(Modifier.fillMaxSize().searchShortcuts(uiState)) {
                Box(Modifier.size(50.dp).focusRequester(focusRequester).focusable().testTag("focused"))
            }
        }
        onNodeWithTag("focused").performKeyInput { pressKey(Key.ShiftLeft) }
        onNodeWithTag("focused").performMouseInput { click() }
        onNodeWithTag("focused").performKeyInput { pressKey(Key.ShiftLeft) }
        assertFalse(uiState.isQuickOpenShown)
    }
}

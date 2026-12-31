/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.code

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinBlockNames
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.LocalOpenEdits
import com.pandulapeter.kubrikoCreator.workspace.OpenEdits
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class KotlinCodeDialogTest {
    private var code by mutableStateOf("body.position = SceneOffset.Zero\n")
    private var isOpen by mutableStateOf(true)
    private var isThere by mutableStateOf(true)
    private val saved = mutableListOf<String>()
    private val openEdits = OpenEdits()

    private fun ComposeUiTest.showingDialog() {
        showing {
            CompositionLocalProvider(LocalOpenEdits provides openEdits) {
                if (isOpen && isThere) {
                    KotlinCodeDialog(
                        title = "Kotlin Block of Ball",
                        hint = "Runs where the Block is.",
                        code = code,
                        onCodeChange = {
                            saved += it
                            code = it
                        },
                        onDismiss = { isOpen = false },
                        names = listOf(KotlinBlockNames.Name("other", "Enemy"), KotlinBlockNames.Name("speed", "Float")),
                    )
                }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.editor() = onNodeWithContentDescription("Kotlin Block of Ball")

    @Test
    fun aNameIsPutAtTheCaretAndTheCodeIsSavedOnceItIsDone() = uiTest(width = 760, height = 620) {
        showingDialog()
        editor().assertIsFocused()
        onNodeWithText("speed: Float").performClick()
        waitForIdle()
        editor().assertIsFocused()
        editor().performTextInput(".toInt()\n")
        waitForIdle()
        saveSnapshot("kotlin-code-dialog")
        assertEquals(emptyList(), saved)
        onNodeWithText("Done").performClick()
        waitForIdle()
        assertFalse(isOpen)
        assertEquals(listOf("speed.toInt()\nbody.position = SceneOffset.Zero\n"), saved)
    }

    @Test
    fun codeChangedBehindItIsTheUsersToSettle() = uiTest(width = 760, height = 620) {
        showingDialog()
        editor().performTextInput("speed\n")
        code = "speed + 1"
        waitForIdle()
        onNodeWithText("Done").performClick()
        waitForIdle()
        assertTrue(isOpen)
        assertEquals("speed + 1", code)
        onNodeWithText("Keep mine").performClick()
        waitForIdle()
        onNodeWithText("Done").performClick()
        waitForIdle()
        assertFalse(isOpen)
        assertEquals("speed\nbody.position = SceneOffset.Zero\n", code)
    }

    @Test
    fun aBuildSavesWhatIsTypedAsDoesTheDialogWhenItGoesWithoutBeingClosed() = uiTest(width = 760, height = 620) {
        showingDialog()
        editor().performTextInput("a")
        waitForIdle()
        openEdits.commitAll()
        assertEquals(1, saved.size)
        editor().performTextInput("b")
        waitForIdle()
        isThere = false
        waitForIdle()
        assertEquals(2, saved.size)
        assertTrue(saved.last().startsWith("ab"), saved.last())
    }
}

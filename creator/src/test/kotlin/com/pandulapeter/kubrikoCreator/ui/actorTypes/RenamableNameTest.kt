/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.historyShortcutTarget
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.command_rename_state
import kubriko.creator.generated.resources.state_name_placeholder
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The renaming inside a workspace, which takes the focus back whenever nothing in it has it.
 */
@OptIn(ExperimentalTestApi::class)
class RenamableNameTest {
    private var name by mutableStateOf("patrol")
    private val asked = mutableListOf<String>()
    private val field = hasSetTextAction()

    private fun showingName(checks: ComposeUiTest.() -> Unit) = uiTest(width = 360, height = 140) {
        showing {
            Column(Modifier.fillMaxSize().testTag(WORKSPACE).historyShortcutTarget()) {
                RenamableName(
                    name = name,
                    placeholder = Res.string.state_name_placeholder,
                    renameLabel = Res.string.command_rename_state,
                    onRename = { newName ->
                        asked += newName
                        if (newName == "nap") CommandProblem.ROUTINE_NAME_TAKEN.toFieldError(listOf("nap", "Guard")) else null.also { name = newName }
                    },
                )
                Text("below")
            }
        }
        waitForIdle()
        checks()
    }

    @Test
    fun aClickStartsRenamingAndEnterRenamesGivingTheFocusBackToTheName() = showingName {
        onNodeWithText("patrol").performClick()
        waitForIdle()
        onNode(field).assertIsFocused()
        saveSnapshot("renamable-name-renaming")
        onNode(field).performTextReplacement("wander")
        onNode(field).performKeyInput { keyDown(Key.Enter) }
        waitForIdle()
        onNodeWithText("wander").assertIsFocused()
        saveSnapshot("renamable-name-focused")
        onNodeWithText("wander").performKeyInput { keyUp(Key.Enter) }
        waitForIdle()
        onNode(field).assertDoesNotExist()
        assertEquals(listOf("wander"), asked)
    }

    @Test
    fun escapeKeepsTheNameAndGivesItTheFocusBack() = showingName {
        onNodeWithText("patrol").performClick()
        onNode(field).performTextReplacement("wander")
        onNode(field).performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        onNodeWithText("patrol").assertIsFocused()
        assertEquals(emptyList(), asked)
    }

    @Test
    fun aRefusedNameSaysWhyAndStaysToBeCorrected() = showingName {
        onNodeWithText("patrol").performClick()
        onNode(field).performTextReplacement("nap")
        onNode(field).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        onNode(field and hasText("nap")).assertIsFocused()
        onNodeWithText("Guard", substring = true).assertExists()
        saveSnapshot("renamable-name-refused")
        onNode(field).performTextReplacement("wander")
        onNodeWithText("Guard", substring = true).assertDoesNotExist()
        onNodeWithContentDescription("Rename").performClick()
        waitForIdle()
        onNodeWithText("wander").assertExists()
        assertEquals(listOf("nap", "wander"), asked)
    }

    @Test
    fun f2StartsRenamingWhileTheNameIsFocused() = showingName {
        onNodeWithText("patrol").requestFocus()
        onNodeWithText("patrol").performKeyInput { pressKey(Key.F2) }
        waitForIdle()
        onNode(field and hasText("patrol")).assertIsFocused()
    }

    @Test
    fun keepingTheSameNameRenamesNothing() = showingName {
        onNodeWithText("patrol").performClick()
        onNode(field).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        onNode(field).assertDoesNotExist()
        assertEquals(emptyList(), asked)
    }

    @Test
    fun anotherNameShownMeanwhileEndsTheRenamingWithoutTakingTheFocus() = showingName {
        onNodeWithText("patrol").performClick()
        waitForIdle()
        name = "guarding"
        waitForIdle()
        onNode(field).assertDoesNotExist()
        onNodeWithTag(WORKSPACE).assertIsFocused()
    }

    private companion object {
        const val WORKSPACE = "workspace"
    }
}

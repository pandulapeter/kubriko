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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.test.withKeysDown
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.actorTypes.EditedType
import com.pandulapeter.kubrikoCreator.ui.sprites.SpriteEditorState
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The undo and redo shortcuts in a workspace holding only the type editor, its commands applied for real.
 */
@OptIn(ExperimentalTestApi::class)
class ProjectBoundFieldsTest {
    private fun velocity(x: Float, y: Float) = BlockDefinition.SetVelocity(NumberValue.Fixed(x), NumberValue.Fixed(y))

    private val edited = EditedType(ActorTypeDefinition("Ball", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(velocity(200f, 300f))))))

    private val blocks get() = edited.current.events.single().blocks

    private fun inAWorkspace(checks: ComposeUiTest.() -> Unit) = uiTest(width = 1200, height = 700) {
        showing {
            CompositionLocalProvider(LocalHistoryKeys provides rememberHistoryKeys(SpriteEditorState(), edited.commands)) {
                Box(Modifier.testTag(WORKSPACE).historyShortcutTarget().onKeyEvent(LocalHistoryKeys.current)) {
                    ProjectBoundFields { edited.Editor() }
                }
            }
        }
        checks()
    }

    private fun ComposeUiTest.field(text: String) = onNode(hasSetTextAction() and hasText(text))

    private fun ComposeUiTest.typeInto(text: String, typed: String) {
        field(text).performTextInput(typed)
        waitForIdle()
    }

    private fun ComposeUiTest.undoIn(text: String) {
        field(text).performKeyInput { withKeyDown(shortcutKey) { pressKey(Key.Z) } }
        waitForIdle()
    }

    @Test
    fun undoInAFocusedValueFieldTakesBackExactlyOneStepAndShowsIt() = inAWorkspace {
        typeInto("200", "5")
        typeInto("300", "7")
        typeInto("3007", "8")
        assertEquals(listOf(velocity(2005f, 30078f)), blocks)
        assertEquals(2, edited.undoableSteps)
        undoIn("30078")
        assertEquals(listOf(velocity(2005f, 300f)), blocks)
        assertEquals(1, edited.undoableSteps)
        field("300").assertExists()
        undoIn("300")
        assertEquals(listOf(velocity(200f, 300f)), blocks)
        field("300").performKeyInput { withKeysDown(listOf(shortcutKey, Key.ShiftLeft)) { pressKey(Key.Z) } }
        waitForIdle()
        assertEquals(listOf(velocity(2005f, 300f)), blocks)
        field("2005").assertExists()
    }

    @Test
    fun undoTakesBackTextThatIsNoNumberBeforeAnyStep() = inAWorkspace {
        typeInto("300", "7")
        field("200").performTextReplacement("abc")
        waitForIdle()
        undoIn("abc")
        field("200").assertExists()
        assertEquals(listOf(velocity(200f, 3007f)), blocks)
    }

    @Test
    fun undoWhileTheTypeIsRenamedIsTheNamesOwnAndTheProjectsOnceTheNameHasTheFocusBack() = inAWorkspace {
        typeInto("300", "7")
        onNodeWithText("Ball").performClick()
        field("Ball").performTextReplacement("Puck")
        waitForIdle()
        undoIn("Puck")
        field("Ball").assertIsFocused()
        assertEquals(listOf(velocity(200f, 3007f)), blocks)
        field("Ball").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        onNodeWithText("Ball").assertIsFocused()
        onNodeWithText("Ball").performKeyInput { withKeyDown(shortcutKey) { pressKey(Key.Z) } }
        waitForIdle()
        assertEquals(listOf(velocity(200f, 300f)), blocks)
    }

    @Test
    fun undoingTheBlockOfTheFocusedFieldLeavesTheShortcutsWorking() = inAWorkspace {
        edited.commands.dispatch(Invocation(AddBlock, AddBlock.Input("Ball", 0, velocity(40f, 50f))))
        waitForIdle()
        typeInto("40", "1")
        undoIn("401")
        undoIn("40")
        assertEquals(listOf(velocity(200f, 300f)), blocks)
        onNodeWithTag(WORKSPACE).assertIsFocused()
        onNodeWithTag(WORKSPACE).performKeyInput { withKeysDown(listOf(shortcutKey, Key.ShiftLeft)) { pressKey(Key.Z) } }
        assertEquals(listOf(velocity(200f, 300f), velocity(40f, 50f)), blocks)
    }

    private companion object {
        const val WORKSPACE = "workspace"
    }
}

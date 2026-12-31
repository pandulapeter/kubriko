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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveBlock
import com.pandulapeter.kubrikoCreator.commands.managerTypes.SetKotlinUi
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.OddWindow
import com.pandulapeter.kubrikoCreator.ui.bringIntoView
import com.pandulapeter.kubrikoCreator.ui.resize
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The code editor of Kotlin in a type, whatever becomes of what opened it.
 */
@OptIn(ExperimentalTestApi::class)
class KotlinBlockDialogTest {
    private val refused = RefusedEdits()
    private var isShown by mutableStateOf(true)
    private val velocities = List(20) { BlockDefinition.SetVelocity(NumberValue.Fixed(it.toFloat()), NumberValue.Fixed(0f)) }
    private val ball = ActorTypeDefinition("Ball", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = velocities + BlockDefinition.Kotlin("a()"))))

    private fun EditedType.code(): String? = when (val type = current) {
        is ManagerTypeDefinition -> type.kotlinUi
        is ActorTypeDefinition -> type.events.single().blocks.filterIsInstance<BlockDefinition.Kotlin>().singleOrNull()?.code
    }

    private fun EditedType.typingInto(button: String, editor: String, block: ComposeUiTest.() -> Unit) = uiTest(width = 1400, height = 1000) {
        showing { CompositionLocalProvider(LocalRefusedEdits provides refused) { if (isShown) Editor() } }
        waitForIdle()
        bringIntoView(hasContentDescription(button) and hasClickAction())
        onNodeWithContentDescription(button).performClick()
        waitForIdle()
        onNodeWithContentDescription(editor).performTextInput("typed()\n")
        waitForIdle()
        block()
    }

    private fun EditedType.typing(block: ComposeUiTest.() -> Unit) = typingInto("Edit in the code editor", "Kotlin Block of Ball", block)

    @Test
    fun whatIsTypedStaysToBeCopiedOnceItsBlockIsRemovedAfterItsCodeWasChangedElsewhere() = with(EditedType(ball)) {
        typing {
            commands.dispatch(Invocation(EditBlock, EditBlock.Input("Ball", 0, 20, BlockDefinition.Kotlin("b()"))))
            waitForIdle()
            onNodeWithText("This was changed elsewhere").assertExists()
            commands.dispatch(Invocation(RemoveBlock, RemoveBlock.Input("Ball", 0, 20)))
            waitForIdle()
            saveSnapshot("kotlin-block-typed-kept")
            assertEquals(null, code())
            assertEquals(listOf<String?>("typed()\na()"), refused.of(current, EditorArea.BLOCKS).map { it.typed })
            onNodeWithText("What you typed: typed()", substring = true).assertExists()
        }
    }

    @Test
    fun whatIsTypedStaysToBeCopiedWithoutDroppingWhatTheCodeWasChangedToOnceItsEditorGoes() = with(EditedType(ball)) {
        typing {
            commands.dispatch(Invocation(EditBlock, EditBlock.Input("Ball", 0, 20, BlockDefinition.Kotlin("b()"))))
            waitForIdle()
            isShown = false
            waitForIdle()
            assertEquals("b()", code())
            assertEquals(listOf<String?>("typed()\na()"), refused.of(current, EditorArea.BLOCKS).map { it.typed })
        }
    }

    @Test
    fun soDoesAManagersKotlinUi() = with(EditedType(ManagerTypeDefinition("Hud", kotlinUi = "Text(a)"))) {
        typingInto("Edit the Kotlin UI", "Kotlin UI of Hud") {
            commands.dispatch(Invocation(SetKotlinUi, SetKotlinUi.Input("Hud", "Text(b)")))
            waitForIdle()
            isShown = false
            waitForIdle()
            assertEquals("Text(b)", code())
            assertEquals(listOf<String?>("typed()\nText(a)"), refused.of(current, EditorArea.DETAILS).map { it.typed })
        }
    }

    @Test
    fun theDialogStaysOpenWhenTheWindowGetsTooLowForTheRowThatOpenedIt() = with(EditedType(ball)) {
        typing {
            resize(OddWindow(1400, 420))
            waitForIdle()
            saveSnapshot("kotlin-block-row-left")
            assertEquals(1, onAllNodesWithContentDescription("Kotlin Block of Ball").fetchSemanticsNodes().size, "Saved meanwhile: ${code()}")
            assertEquals("a()", code())
        }
    }
}

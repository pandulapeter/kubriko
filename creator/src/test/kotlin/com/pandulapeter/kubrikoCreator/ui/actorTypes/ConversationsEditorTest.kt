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

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.Speaker
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddEvent
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ConversationsEditorTest {
    private val villager = ActorTypeDefinition("Villager")
    private val types = listOf(villager)
    private val cast = listOf(CastMemberDefinition("Smith", "Villager", title = "The old smith"))
    private val standIn = Conversations.standIn(
        listOf(
            EventDefinition(EventType.CONVERSATION, name = "Farewell"),
            EventDefinition(
                EventType.CONVERSATION,
                name = "Greeting",
                otherActorType = "Villager",
                description = "The first time they meet",
                blocks = listOf(
                    ConversationBlock.Section("Again"),
                    ConversationBlock.Say(text = "The forge is hot."),
                    ConversationBlock.Say(Speaker.Member("Smith"), "What do you want?"),
                    ConversationBlock.Choice("Work"),
                    ConversationBlock.Say(Speaker.Player, "Work, please."),
                    ConversationBlock.GoToSection("Again"),
                    BlockDefinition.End,
                    BlockDefinition.If(ConditionDefinition.Conversation()),
                    ConversationBlock.Choice("Nothing"),
                    ConversationBlock.EndConversation,
                    BlockDefinition.End,
                    BlockDefinition.End,
                    ConversationBlock.Say(Speaker.Other, "Then off you go.", seconds = NumberValue.Fixed(2f)),
                    ConversationBlock.StartConversation("Farewell"),
                ),
            ),
        ),
    )

    private fun ComposeUiTest.showingEditor(onCommand: (Invocation<*>) -> Unit = {}) = showing {
        BlockTypeEditor(
            definition = standIn,
            scope = BlockScope.of(standIn, types, sceneNames = emptyList(), family = ActorTypeFamily(types, cast = cast), conversations = standIn.events),
            sprites = SpriteChoices(),
            inheritance = Inheritance(),
            isChangedByHand = false,
            onCommand = { invocation, _ -> onCommand(invocation) },
            currentDefinition = { standIn },
            onCommandIfValid = { null },
            onTypeSelected = {},
        )
    }

    @Test
    fun aConversationReadsAsWhatIsSaidInIt() = uiTest(width = 1200, height = 900) {
        showingEditor()
        onNodeWithText("Greeting").performClick()
        waitForIdle()
        onNodeWithText("What do you want?").assertExists()
        onNodeWithText("Work, please.").assertExists()
        assertEquals(0, onAllNodesWithText("Properties").fetchSemanticsNodes().size)
        saveSnapshot("conversations")
    }

    @Test
    fun aNewConversationIsAllThatCanBeAdded() = uiTest(width = 1200, height = 700) {
        val dispatched = mutableListOf<Invocation<*>>()
        showingEditor { dispatched += it }
        saveSnapshot("conversations-empty-one")
        onNodeWithContentDescription("New conversation").performClick()
        waitForIdle()
        assertEquals(listOf<Any>(AddEvent), dispatched.map { it.command })
        assertEquals(EventType.CONVERSATION, (dispatched.single().input as AddEvent.Input).type)
    }
}

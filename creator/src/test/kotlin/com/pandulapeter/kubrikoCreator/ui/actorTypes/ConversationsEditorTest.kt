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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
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
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.Speaker
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditBlock
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.LocalHealthHints
import com.pandulapeter.kubrikoCreator.ui.LocalPlaceOpening
import com.pandulapeter.kubrikoCreator.ui.LocalUsageFinder
import com.pandulapeter.kubrikoCreator.ui.PlaceOpening
import com.pandulapeter.kubrikoCreator.ui.healthHintsOf
import com.pandulapeter.kubrikoCreator.ui.withSelection
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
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

    private fun ComposeUiTest.showingEditor(
        definition: ManagerTypeDefinition = standIn,
        opening: PlaceOpening = PlaceOpening(),
        hints: List<HealthFinding> = emptyList(),
        onFindUsages: (RelationSubject) -> Unit = {},
        onCommand: (Invocation<*>) -> Unit = {},
    ) = showing {
        CompositionLocalProvider(
            LocalPlaceOpening provides opening,
            LocalHealthHints provides healthHintsOf(hints, emptyMap()),
            LocalUsageFinder provides onFindUsages,
        ) {
            BlockTypeEditor(
                definition = definition,
                scope = BlockScope.of(definition, types, sceneNames = emptyList(), family = ActorTypeFamily(types, cast = cast), conversations = definition.events),
                sprites = SpriteChoices(),
                inheritance = Inheritance(),
                isChangedByHand = false,
                onCommand = { invocation, _ -> onCommand(invocation) },
                currentDefinition = { definition },
                onCommandIfValid = { null },
                onTypeSelected = {},
            )
        }
    }

    private fun conversationOf(vararg blocks: BlockDefinition) = Conversations.standIn(listOf(EventDefinition(EventType.CONVERSATION, name = "Greeting", blocks = blocks.toList())))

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

    @Test
    fun anEmptyConversationOffersALineAndAChoice() = uiTest(width = 1200, height = 700) {
        val dispatched = mutableListOf<Any?>()
        showingEditor { dispatched += it.input }
        onNodeWithText("Nothing is said in it yet.").assertExists()
        onNodeWithText("Can be left empty if only the narrator", substring = true).assertExists()
        onNodeWithText("Add a line").performClick()
        onNodeWithText("Add a choice").assertExists()
        waitForIdle()
        assertEquals(listOf<Any?>(AddBlock.Input(Conversations.TYPE_NAME, 0, ConversationBlock.Say())), dispatched)
    }

    @Test
    fun aSectionToGoToIsChosenAmongThoseOfTheConversation() = uiTest(width = 1200, height = 700) {
        val dispatched = mutableListOf<Any?>()
        showingEditor(conversationOf(ConversationBlock.Section("Again"), ConversationBlock.GoToSection("Before"))) { dispatched += it.input }
        saveSnapshot("conversation-section-missing")
        onNodeWithText("Before no longer exists").performClick()
        waitForIdle()
        onAllNodesWithText("Again").onLast().performClick()
        waitForIdle()
        assertEquals(listOf<BlockDefinition>(ConversationBlock.GoToSection("Again")), dispatched.map { (it as EditBlock.Input).block })
    }

    @Test
    fun aSectionIsRenamedOnceItsNameIsTypedAndToNoneTaken() = uiTest(width = 1200, height = 700) {
        val dispatched = mutableListOf<Any?>()
        showingEditor(conversationOf(ConversationBlock.Section("Again"), ConversationBlock.Section("Later"))) { dispatched += it.input }
        fun name(newName: String) {
            onNode(hasSetTextAction() and isFocused()).performTextReplacement(newName)
            onNode(hasSetTextAction() and isFocused()).performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
        }
        onNode(hasSetTextAction() and hasText("Later")).performClick()
        name("Again")
        onNodeWithText("The conversation has another section called Again. Give this one a name of its own.").assertExists()
        assertEquals(emptyList(), dispatched)
        saveSnapshot("conversation-section-taken")
        name("Leaving")
        assertEquals(listOf<BlockDefinition>(ConversationBlock.Section("Leaving")), dispatched.map { (it as EditBlock.Input).block })
    }

    @Test
    fun theSpeakersEndWithAWayToTheCast() = uiTest(width = 1200, height = 700) {
        withSelection(types) { selection ->
            showingEditor(conversationOf(ConversationBlock.Say(text = "The forge is hot.")), PlaceOpening(selection))
            onNodeWithText("The narrator").performClick()
            waitForIdle()
            onNodeWithText("Smith").assertExists()
            saveSnapshot("conversation-speakers")
            onNodeWithText("Go to the cast…").performClick()
            waitForIdle()
            assertEquals<Any?>(WorkspaceSelection.Cast, selection.current.value)
        }
    }

    @Test
    fun aConversationSaysWhatIsWrongWithItAndItsRowKnowsItByItsName() = uiTest(width = 1200, height = 700) {
        val asked = mutableListOf<RelationSubject>()
        showingEditor(hints = listOf(HealthFinding(HealthFinding.Kind.CONVERSATION_NEVER_STARTED, RelationSubject.Conversation("Farewell"))), onFindUsages = { asked += it })
        onNodeWithText("1 hint").assertExists()
        onNodeWithText("Greeting").performMouseInput { rightClick() }
        waitForIdle()
        onNodeWithText("Delete the conversation").assertExists()
        onNodeWithText("Rename").assertExists()
        saveSnapshot("conversation-menu")
        onNodeWithText("Find usages").performClick()
        waitForIdle()
        assertEquals(listOf<RelationSubject>(RelationSubject.Conversation("Greeting")), asked)
    }
}

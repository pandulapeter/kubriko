/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.NoteBlock
import com.pandulapeter.kubrikoCreator.actors.Speaker
import com.pandulapeter.kubrikoCreator.actors.sentences.SentenceWriter
import com.pandulapeter.kubrikoCreator.foundation.english
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Pastes scripts written elsewhere into a conversation.
 */
class WrittenConversationTest {
    private val greeting = EventDefinition(EventType.CONVERSATION, name = "Greeting")
    private val conversations = Conversations.standIn(listOf(greeting))
    private val scope = BlockScope(
        typeName = Conversations.TYPE_NAME,
        kind = BlockTypeKind.MANAGER,
        actorTypeNames = listOf("Villager"),
        family = ActorTypeFamily(listOf(ActorTypeDefinition("Villager")), cast = listOf(CastMemberDefinition("Smith", "Villager", title = "The old smith"))),
        conversations = Conversations.partnersOf(listOf(greeting)),
    )
    private val smith = Speaker.Member("Smith")

    private fun read(text: String) = WrittenPageReader(conversations, scope, KeyChoice::composeKeyName).read(text.trimIndent(), greeting, gap = 0)

    @Test
    fun aScriptBecomesLinesAndChoices() = assertEquals(
        listOf(
            ConversationBlock.Say(smith, "What do you want?"),
            ConversationBlock.Choice("Two horseshoes"),
            ConversationBlock.Say(Speaker.Player, "Two horseshoes, please."),
            ConversationBlock.Say(smith, "Here."),
            BlockDefinition.End,
            ConversationBlock.Choice("Nothing"),
            ConversationBlock.EndConversation,
            BlockDefinition.End,
            NoteBlock("Farrier: Who am I?"),
            ConversationBlock.Say(text = "The forge is hot."),
        ),
        read(
            """
            The old smith: What do you want?
            > Two horseshoes
                You: Two horseshoes, please.
                Smith: Here.
            > Nothing
                End the conversation
            Farrier: Who am I?
            Narrator: The forge is hot.
            """,
        ).blocks,
    )

    @Test
    fun aScreenplaysCuesHoldWhatIsUnderThemUpToAnEmptyLine() {
        val page = read(
            """
            SMITH
            What do you want?
            If you want anything.

            THE OLD SMITH (CONT'D)
            (quietly)
            Go away.

            They look at the fire.

            PLAYER
            Fine.
            """,
        )
        assertEquals(
            listOf(
                ConversationBlock.Say(smith, "What do you want? If you want anything."),
                NoteBlock("(quietly)"),
                ConversationBlock.Say(smith, "Go away."),
                NoteBlock("They look at the fire."),
                ConversationBlock.Say(Speaker.Player, "Fine."),
            ),
            page.blocks,
        )
        assertEquals(listOf(0, 5, 4, 8, 10), page.parts.single().lines.map { it.number })
    }

    @Test
    fun choicesWithWrittenEndsNeedNoIndentation() = assertEquals(
        listOf(ConversationBlock.Choice("Yes"), ConversationBlock.Say(smith, "Good."), BlockDefinition.End, ConversationBlock.Choice("No"), BlockDefinition.End, ConversationBlock.Say(smith, "Bye.")),
        read("Choice “Yes”\nSmith: Good.\nEnd\nChoice “No”\nEnd\nSmith: Bye.").blocks,
    )

    @Test
    fun aCopiedConversationIsReadBack() {
        val blocks = listOf(ConversationBlock.Say(smith, "Hm: “well”.\nYes."), ConversationBlock.Choice("Go"), ConversationBlock.Say(Speaker.Player, "Bye."), BlockDefinition.End)
        val writer = SentenceWriter(scope.forEvent(greeting))
        assertEquals(blocks, read(blocks.joinToString("\n") { writer.sentenceOf(it).english }).blocks)
    }

    @Test
    fun aSectionFurtherDownIsGoneToUnlessItTurnsOutToBeNone() {
        assertEquals(
            listOf(ConversationBlock.GoToSection("Bye"), ConversationBlock.Say(smith, "Hm."), ConversationBlock.Section("Bye"), ConversationBlock.GoToSection("Bye")),
            read("Go to section “Bye”\nSmith: Hm.\nSection “Bye”\nGo to section “Bye”").blocks,
        )
        assertEquals(
            listOf(NoteBlock("Go to section “Bye”"), ConversationBlock.Choice("Leave"), NoteBlock("Section “Bye”"), BlockDefinition.End),
            read("Go to section “Bye”\nChoice “Leave”\n    Section “Bye”").blocks,
            "A section can't be in a choice.",
        )
    }
}

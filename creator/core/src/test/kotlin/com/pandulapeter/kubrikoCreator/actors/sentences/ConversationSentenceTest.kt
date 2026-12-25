/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.sentences

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.Speaker
import com.pandulapeter.kubrikoCreator.foundation.english
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * How what a conversation is made of reads: as in a screenplay, who says it and what is said.
 */
class ConversationSentenceTest {
    private val scope = WordedBlocks.scope.copy(
        typeName = Conversations.TYPE_NAME,
        kind = BlockTypeKind.MANAGER,
        family = ActorTypeFamily(listOf(ActorTypeDefinition("Villager")), cast = listOf(CastMemberDefinition("Smith", "Villager", title = "The old smith"))),
    )
    private val reader = SentenceReader(scope)
    private val writer = SentenceWriter(scope)

    private val sentences: List<Pair<BlockDefinition, String>> = listOf(
        ConversationBlock.Say(text = "The forge is hot.") to "The narrator: “The forge is hot.”",
        ConversationBlock.Say(Speaker.Player, "Two horseshoes: how much?") to "The player: “Two horseshoes: how much?”",
        ConversationBlock.Say(Speaker.Other, "Hm.") to "The other Actor: “Hm.”",
        ConversationBlock.Say(Speaker.Member("Smith"), "What do you want?") to "Smith: “What do you want?”",
        ConversationBlock.Say(Speaker.Member("Smith"), "Wait for me", NumberValue.Fixed(3f)) to "Smith: “Wait for me”, for 3 seconds",
        ConversationBlock.Choice("Work") to "Choice “Work”",
        ConversationBlock.Section("Again") to "Section “Again”",
        ConversationBlock.GoToSection("Again") to "Go to section “Again”",
        ConversationBlock.StartConversation("Farewell") to "Start the conversation Farewell",
        ConversationBlock.EndConversation to "End the conversation",
    )

    @Test
    fun whatIsSaidReadsAsInAScreenplay() = sentences.forEach { (block, sentence) -> assertEquals(sentence, writer.sentenceOf(block).english) }

    @Test
    fun everySentenceOfAConversationIsReadBackIntoItsBlock() {
        val misread = sentences.filterNot { (block, sentence) -> reader.read(sentence).firstOrNull() == block }.map { (block, sentence) -> "$sentence\n    is $block\n    read ${reader.read(sentence)}" }
        assertEquals(emptyList(), misread, misread.joinToString("\n"))
    }

    @Test
    fun aScriptNeedsNoQuotesAndCallsSpeakersByTheirTitles() {
        val smith = Speaker.Member("Smith")
        listOf(
            "Smith: Come in." to ConversationBlock.Say(smith, "Come in."),
            "THE OLD SMITH: Well..." to ConversationBlock.Say(smith, "Well..."),
            "Smith: “Wait,” they said" to ConversationBlock.Say(smith, "“Wait,” they said"),
            "smith: \"Come in.\"" to ConversationBlock.Say(smith, "Come in."),
            "You: No: never!" to ConversationBlock.Say(Speaker.Player, "No: never!"),
            "Narrator: It rains" to ConversationBlock.Say(text = "It rains"),
            "Choice: Two horseshoes." to ConversationBlock.Choice("Two horseshoes."),
            "> Nothing" to ConversationBlock.Choice("Nothing"),
            "Section: Again" to ConversationBlock.Section("Again"),
            "Go to section Again" to ConversationBlock.GoToSection("Again"),
        ).forEach { (line, block) -> assertEquals(listOf(block), reader.read(line), line) }
        listOf("Farrier: Come in.", "Choice of weapons", "Smith", "Smith:").forEach { assertEquals(emptyList(), reader.read(it), it) }
    }

    @Test
    fun aTypeReadsNothingAConversationIsMadeOf() {
        val elsewhere = SentenceReader(WordedBlocks.scope)
        sentences.take(8).forEach { (_, sentence) -> assertEquals(emptyList(), elsewhere.read(sentence), sentence) }
    }
}

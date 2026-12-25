/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NoteBlock
import com.pandulapeter.kubrikoCreator.actors.Speaker
import kotlin.test.Test
import kotlin.test.assertEquals

class ConversationChecksTest {
    private val villager = ActorTypeDefinition("Villager")
    private val smith = CastMemberDefinition("Smith", "Villager")

    private fun conversation(name: String, vararg blocks: BlockDefinition) = EventDefinition(EventType.CONVERSATION, name = name, blocks = blocks.toList())

    private fun starter(name: String) = ActorTypeDefinition("Starter", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(ConversationBlock.StartConversation(name)))))

    private fun findings(conversation: EventDefinition, vararg others: BlockTypeDefinition, placed: Map<String, Int> = emptyMap()): List<Pair<HealthFinding.Kind, RelationPlace?>> {
        val types = listOf(villager, starter("Greeting"), *others, Conversations.standIn(listOf(conversation)))
        val kinds = setOf(HealthFinding.Kind.CONVERSATION_NEVER_STARTED, HealthFinding.Kind.SPEAKER_NEVER_THERE, HealthFinding.Kind.SINGLE_CHOICE, HealthFinding.Kind.UNREACHED_LINE, HealthFinding.Kind.SECTION_MISSING)
        return HealthChecks.of(types, ProjectRelations(types, mapOf("main" to placed + ("Starter" to 1)), cast = listOf(smith)), listOf("main")).filter { it.kind in kinds }.map { it.kind to it.place }
    }

    private fun at(block: Int?) = if (block == null) RelationPlace.Type(Conversations.TYPE_NAME, 0) else RelationPlace.Type(Conversations.TYPE_NAME, 0, block)

    @Test
    fun aConversationNothingStartsIsReportedUnlessKotlinDoes() {
        val lonely = conversation("Farewell", ConversationBlock.Say(text = "Dusk falls."))
        assertEquals(listOf<Pair<HealthFinding.Kind, RelationPlace?>>(HealthFinding.Kind.CONVERSATION_NEVER_STARTED to at(null)), findings(lonely))
        assertEquals(emptyList(), findings(lonely.copy(name = "Greeting")))
        val inKotlin = ActorTypeDefinition("Bard", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Kotlin("GeneratedConversations.of(kubriko).start(\"Farewell\")")))))
        assertEquals(emptyList(), findings(lonely, inKotlin))
    }

    @Test
    fun aSpeakerWhoIsNeverThereIsReported() {
        val greeting = conversation("Greeting", ConversationBlock.Say(Speaker.Member("Smith"), "Good day"))
        assertEquals(listOf<Pair<HealthFinding.Kind, RelationPlace?>>(HealthFinding.Kind.SPEAKER_NEVER_THERE to at(null)), findings(greeting))
        assertEquals(emptyList(), findings(greeting, placed = mapOf("Smith" to 1)))
    }

    @Test
    fun aQuestionWithOneChoiceIsReportedAndOneOfferedAtTimesIsnt() {
        val work = ConversationBlock.Choice("Work")
        val leave = ConversationBlock.Choice("Leave")
        assertEquals(listOf<Pair<HealthFinding.Kind, RelationPlace?>>(HealthFinding.Kind.SINGLE_CHOICE to at(0)), findings(conversation("Greeting", work, BlockDefinition.End, ConversationBlock.Say(text = "So."), BlockDefinition.Log("a"))))
        assertEquals(emptyList(), findings(conversation("Greeting", work, BlockDefinition.End, NoteBlock("or"), leave, BlockDefinition.End)))
        assertEquals(emptyList(), findings(conversation("Greeting", work, BlockDefinition.End, BlockDefinition.If(ConditionDefinition.Chance()), leave, BlockDefinition.End, BlockDefinition.End)))
    }

    @Test
    fun goingToASectionThatIsGoneIsReported() {
        val again = ConversationBlock.Section("Again")
        assertEquals(listOf<Pair<HealthFinding.Kind, RelationPlace?>>(HealthFinding.Kind.SECTION_MISSING to at(1)), findings(conversation("Greeting", again, ConversationBlock.GoToSection("Agan"))))
        assertEquals(emptyList(), findings(conversation("Greeting", again, ConversationBlock.GoToSection("Again"))))
        assertEquals(emptyList(), findings(conversation("Greeting", again, ConversationBlock.GoToSection())), "Its section isn't chosen yet.")
    }

    @Test
    fun linesNothingReachesAreReportedOnce() {
        val line = ConversationBlock.Say(text = "Hm.")
        assertEquals(listOf<Pair<HealthFinding.Kind, RelationPlace?>>(HealthFinding.Kind.UNREACHED_LINE to at(1)), findings(conversation("Greeting", ConversationBlock.EndConversation, line, line)))
        assertEquals(emptyList(), findings(conversation("Greeting", ConversationBlock.GoToSection("Again"), ConversationBlock.Section("Again"), line)))
        assertEquals(emptyList(), findings(conversation("Greeting", BlockDefinition.If(ConditionDefinition.Chance()), ConversationBlock.EndConversation, BlockDefinition.End, line)))
    }
}

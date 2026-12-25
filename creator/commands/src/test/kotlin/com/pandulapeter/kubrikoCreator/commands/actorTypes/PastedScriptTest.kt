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
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What a script written without a thought for Kubriko Creator becomes: laid out in other ways, with others than the cast, and
 * without a conversation to go into.
 */
class PastedScriptTest {
    private val greeting = EventDefinition(EventType.CONVERSATION, name = "Greeting")
    private val smith = Speaker.Member("Smith")

    private fun read(text: String, into: EventDefinition? = greeting, newCast: List<CastMemberDefinition> = emptyList()): WrittenPage {
        val scope = BlockScope(
            typeName = Conversations.TYPE_NAME,
            kind = BlockTypeKind.MANAGER,
            actorTypeNames = listOf("Villager"),
            family = ActorTypeFamily(listOf(ActorTypeDefinition("Villager")), cast = listOf(CastMemberDefinition("Smith", "Villager"))),
            conversations = Conversations.partnersOf(listOf(greeting)),
        )
        return WrittenPageReader(Conversations.standIn(listOf(into ?: greeting)), scope, KeyChoice::composeKeyName, newCast).read(text, into, gap = into?.blocks?.size ?: 0)
    }

    @Test
    fun withoutEmptyLinesTheNextCueOrBlockEndsWhatIsSaid() = assertEquals(
        listOf(
            ConversationBlock.Say(smith, "Hi. Come in."),
            ConversationBlock.Say(Speaker.Player, "Fine."),
            ConversationBlock.Choice("Leave"),
            BlockDefinition.End,
        ),
        read("SMITH\nHi.\nCome in.\nPLAYER\nFine.\nChoice “Leave”\nEnd").blocks,
    )

    @Test
    fun aCueOnItsLineSaysHowInParentheses() = assertEquals(listOf(NoteBlock("(quietly)"), ConversationBlock.Say(smith, "Go.")), read("Smith (quietly): Go.").blocks)

    @Test
    fun aNumberUnderACueIsSaidUnlessTheScriptIsAList() {
        assertEquals(listOf(ConversationBlock.Say(smith, "1918. What a year.")), read("SMITH\n1918. What a year.").blocks)
        assertEquals(listOf(ConversationBlock.Say(smith, "I counted. 7. No more.")), read("SMITH\nI counted.\n7. No more.").blocks)
        assertEquals(listOf(ConversationBlock.Say(smith, "Hi. Come in.")), read("1. SMITH\n2. Hi.\n3. Come in.").blocks)
        assertEquals(listOf(ConversationBlock.Say(smith, "Hi.")), read("SMITH\n- Hi.").blocks)
    }

    @Test
    fun aStageDirectionOverSeveralLinesIsOne() {
        assertEquals(
            listOf(NoteBlock("(quietly, looking at the door)"), ConversationBlock.Say(smith, "Go. Now.")),
            read("SMITH\n(quietly, looking\nat the door)\nGo.\nNow.").blocks,
        )
        assertEquals(listOf(ConversationBlock.Say(smith, "(I mean it Go.")), read("SMITH\n(I mean it\nGo.").blocks, "Without an end it is said.")
    }

    @Test
    fun aStageDirectionHoldsNothingHoweverFarInTheNextLineIs() = assertEquals(
        listOf(ConversationBlock.Say(smith, "Hi."), NoteBlock("When the door opens, they look up."), ConversationBlock.Say(smith, "Go.")),
        read("Smith: Hi.\nWhen the door opens, they look up.\n    Smith: Go.").blocks,
    )

    @Test
    fun whatHeadsAnotherKindOfEventIsALineOfAConversation() {
        val page = read("When the game starts.\nSmith: Hi.\nConversation between the two of them.\nSmith: Bye.")
        assertEquals(listOf(NoteBlock("When the game starts."), ConversationBlock.Say(smith, "Hi."), NoteBlock("Conversation between the two of them."), ConversationBlock.Say(smith, "Bye.")), page.blocks)
        assertEquals(emptyList(), page.events)
    }

    @Test
    fun aSectionCalledAsOneThatIsThereGetsANameOfItsOwn() {
        val page = read("Section: Again\nSmith: Hm.\nGo to section Again", into = greeting.copy(blocks = listOf(ConversationBlock.Section("Again"))))
        assertEquals(listOf(ConversationBlock.Section("Again 2"), ConversationBlock.Say(smith, "Hm."), ConversationBlock.GoToSection("Again 2")), page.blocks)
        assertEquals("Section: Again 2", page.parts.single().lines.first().text)
    }

    @Test
    fun emptyLinesAtTheEndCutNothing() {
        val text = "Smith: Hi.\n".repeat(WrittenPageReader.MAXIMUM_LINES)
        assertEquals(false, read("$text\n\n").isCut)
        assertEquals(true, read("$text\n\nSmith: Bye.").isCut)
    }

    @Test
    fun withoutAConversationAScriptMakesOne() {
        val events = read("Smith: Hi.\nConversation Farewell\nSmith: Bye.", into = null).events
        assertEquals(listOf("Conversation", "Farewell"), events.map { it.name })
        assertEquals(listOf<BlockDefinition>(ConversationBlock.Say(smith, "Hi.")), events.first().blocks)
    }

    @Test
    fun whoIsNotInTheCastIsNamedAndReadOnceTheyJoinIt() {
        val text = "MARTA\nHello\nthere.\n\nSmith: Hm.\n\nMarta: Bye.\n\nNote: they leave"
        val before = read(text)
        assertEquals(listOf("MARTA"), before.speakers)
        assertEquals(listOf(NoteBlock("MARTA: Hello there."), ConversationBlock.Say(smith, "Hm."), NoteBlock("Marta: Bye."), NoteBlock("Note: they leave")), before.blocks)
        val marta = CastMemberDefinition("Marta", "Villager")
        val after = read(text, newCast = listOf(marta))
        assertEquals(listOf("MARTA") to listOf(marta), after.speakers to after.newCast)
        assertEquals(listOf(ConversationBlock.Say(Speaker.Member("Marta"), "Hello there."), ConversationBlock.Say(Speaker.Member("Marta"), "Bye.")), listOf(after.blocks[0], after.blocks[2]))
    }
}

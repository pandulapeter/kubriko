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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.forEventAt
import com.pandulapeter.kubrikoCreator.ui.actorTypes.WrittenLineOffer.CustomBlock
import com.pandulapeter.kubrikoCreator.ui.actorTypes.WrittenLineOffer.Note
import com.pandulapeter.kubrikoCreator.ui.actorTypes.WrittenLineOffer.Sentence
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class WrittenLineOfferTest {
    private val low = BlockDefinition.If(ConditionDefinition.Number("hp", Comparison.LESS, NumberValue.Fixed(3f)))
    private val ball = ActorTypeDefinition("Ball", properties = listOf(PropertyDefinition.Number("hp")))

    private fun offers(line: String, blocks: List<BlockDefinition> = emptyList(), gap: Int = blocks.size, type: EventType = EventType.EVERY_FRAME, isAssistantReady: Boolean = false): List<WrittenLineOffer> {
        val event = EventDefinition(type, blocks = blocks)
        val scope = BlockScope.of(ball, listOf(ball)).forEventAt(event, gap)
        return writtenLineOffers(line, event, scope, TypedSentences(scope, { it.composeKeyName }, isOtherAssumed = false), isInSection = blocks.depthAt(gap) > 0, isAssistantReady)
    }

    private fun sentencesOf(line: String, blocks: List<BlockDefinition> = emptyList(), gap: Int = blocks.size, type: EventType = EventType.EVERY_FRAME) =
        offers(line, blocks, gap, type).filterIsInstance<Sentence>().map { it.block }

    @Test
    fun aLineOffersTheBlocksItIsTheSentenceOf() {
        assertEquals(low, sentencesOf("if hp < 3").first())
        assertEquals(BlockDefinition.SetNumber("hp", NumberValue.Fixed(5f)), sentencesOf("set hp to 5").first())
        assertEquals(emptyList(), offers("  "))
    }

    @Test
    fun nothingIsOfferedThatCantBeThere() {
        assertEquals(emptyList(), sentencesOf("wait 2"), "An Event of a frame can't wait.")
        assertEquals(TimeBlock.Wait(NumberValue.Fixed(2f)), sentencesOf("wait 2", type = EventType.ROUTINE).first())
        assertFalse(BlockDefinition.RemoveOther in sentencesOf("Remove the other Actor"))
        assertEquals<BlockDefinition>(BlockDefinition.RemoveOther, sentencesOf("Remove the other Actor", type = EventType.COLLISION).first())
    }

    @Test
    fun onlyASectionCanBeEnded() {
        assertFalse(BlockDefinition.End in sentencesOf("end"))
        assertEquals<BlockDefinition>(BlockDefinition.End, sentencesOf("end", listOf(low, BlockDefinition.End), gap = 1).first())
    }

    @Test
    fun aLineThatIsNoSentenceIsKept() {
        val custom = CustomBlock("Greet the player")
        assertEquals(listOf(Note("Greet the player", asksAssistant = false), custom), offers("Greet the player "))
        assertEquals("greetThePlayer", custom.call.block)
        assertEquals("Greet the player", custom.event.sentence)
        assertEquals(Note("Greet the player", asksAssistant = true), offers("Greet the player", isAssistantReady = true).last())
    }

    @Test
    fun aLineTooLongForASentenceOrNamingAValueIsNoCustomBlock() {
        listOf("so ".repeat(60).trim(), "Greet {name}").forEach { line -> assertEquals<List<WrittenLineOffer>>(listOf(Note(line, asksAssistant = false)), offers(line)) }
    }
}

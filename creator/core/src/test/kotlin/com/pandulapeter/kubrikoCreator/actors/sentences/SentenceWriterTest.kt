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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.foundation.english
import kotlin.test.Test
import kotlin.test.assertEquals

class SentenceWriterTest {
    private val writer = SentenceWriter(WordedBlocks.scope)

    /**
     * The kinds only a conversation has, which [ConversationSentenceTest] reads.
     */
    private val saidInStorylines = setOf(BlockKind.GO_TO_BEAT, BlockKind.END_STORY)
    private val saidInConversations = setOf(BlockKind.SAY, BlockKind.CHOICE, BlockKind.SECTION, BlockKind.GO_TO_SECTION)

    @Test
    fun everyKindOfBlockReadsAsASentence() {
        WordedBlocks.sentences.forEach { (block, sentence) -> assertEquals(sentence, writer.sentenceOf(block).english) }
        assertEquals(BlockKind.entries.toSet(), WordedBlocks.sentences.map { BlockKind.of(it.first) }.toSet() + saidInConversations + saidInStorylines)
    }

    @Test
    fun aManagerTypesNewActorsAreNeverPlacedFromIt() =
        assertEquals("Add an Actor of Coin at x 0, y 0", SentenceWriter(BlockScope("Hud", BlockTypeKind.MANAGER)).sentenceOf(BlockDefinition.AddActor(ActorTypeValue.Fixed("Coin"))).english)

    @Test
    fun everyEventHasAHeading() {
        val headings = mapOf(
            EventDefinition(EventType.GAME_STARTED) to "When the game starts",
            EventDefinition(EventType.ADDED_TO_SCENE) to "When added to the Scene",
            EventDefinition(EventType.EVERY_FRAME) to "Every frame",
            EventDefinition(EventType.EVERY_FRAME, state = "fleeing") to "Every frame, while fleeing",
            EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE) to "When Spacebar is pressed",
            EventDefinition(EventType.KEY_RELEASED, key = KeyChoice.SPACE) to "When Spacebar is released",
            EventDefinition(EventType.KEY_HELD, key = KeyChoice.SPACE) to "While Spacebar is held",
            EventDefinition(EventType.EDGE_TOUCHED) to "When it reaches an edge of the Scene",
            EventDefinition(EventType.LEFT_SCENE) to "When it leaves the Scene",
            EventDefinition(EventType.REMOVED_FROM_SCENE) to "When it is removed from the Scene",
            EventDefinition(EventType.COLLISION, otherActorType = "Goblin") to "When it collides with Goblin",
            EventDefinition(EventType.TIMER_FINISHED, timer = "spawn") to "When the Timer spawn finishes",
            EventDefinition(EventType.ACTOR_ADDED, otherActorType = "Goblin") to "When an Actor of Goblin is added",
            EventDefinition(EventType.ACTOR_REMOVED) to "When an Actor of … is removed",
            EventDefinition(EventType.CUSTOM_BLOCK, name = "greet") to "Custom Block greet",
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit") to "When it receives Hit",
            EventDefinition(EventType.STATE_STARTED, state = "fleeing") to "When the state fleeing starts",
            EventDefinition(EventType.STATE_ENDED, state = "fleeing") to "When the state fleeing ends",
            EventDefinition(EventType.DECIDE_STATE) to "Decide the state",
            EventDefinition(EventType.DECIDE_STATE, group = "danger") to "Decide the state, group danger",
            EventDefinition(EventType.STATE_ROUTINE, state = "fleeing") to "While in the state fleeing, as a routine",
            EventDefinition(EventType.ROUTINE, routine = "patrol") to "Routine patrol",
            EventDefinition(EventType.OFFER_INTERACTION) to "Offer an interaction",
            EventDefinition(EventType.IN_REACH) to "When it comes into reach",
            EventDefinition(EventType.OUT_OF_REACH) to "When it leaves reach",
            EventDefinition(EventType.INTERACTED_WITH) to "When it is interacted with",
            EventDefinition(EventType.CONVERSATION_STARTED) to "When a conversation with it starts",
            EventDefinition(EventType.CONVERSATION_ENDED) to "When a conversation with it ends",
            EventDefinition(EventType.BEAT, name = "Opening") to "Beat Opening",
            EventDefinition(EventType.CONVERSATION, name = "Greeting") to "Conversation Greeting",
            EventDefinition(EventType.CONVERSATION, name = "Greeting", otherActorType = "Goblin") to "Conversation Greeting, with an Actor of Goblin",
        )
        headings.forEach { (event, heading) -> assertEquals(heading, writer.headingOf(event).english) }
        val reader = SentenceReader(WordedBlocks.scope)
        headings.forEach { (event, heading) ->
            // A custom Block takes what the one of its name does.
            val known = WordedBlocks.scope.customBlocks.firstOrNull { it.name == event.name }
            assertEquals(event.copy(parameters = known?.parameters.orEmpty()), reader.readHeading(heading), heading)
        }
        listOf("Every", "Every frame, while flying", "While in the state flying, as a routine", "When it receives Miss", "Stop").forEach { assertEquals(null, reader.readHeading(it), it) }
        assertEquals(EventType.entries.toSet(), headings.keys.map { it.type }.toSet())
    }
}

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

import com.pandulapeter.kubrikoCreator.actors.BeatCheck
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.StoryBlock
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.foundation.english
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * How a storyline's Blocks and conditions read.
 */
class StorylineSentenceTest {
    private val story = ManagerTypeDefinition("Story", events = listOf("Opening", "Closing").map { EventDefinition(EventType.BEAT, name = it) })
    private val side = ManagerTypeDefinition("SideStory", events = listOf(EventDefinition(EventType.BEAT, name = "FindTheCat")))
    private val scope = WordedBlocks.scope.let { it.copy(typeName = "Story", kind = BlockTypeKind.MANAGER, managerTypes = it.managerTypes + story + side) }
    private val writer = SentenceWriter(scope)

    private val blocks: List<Pair<BlockDefinition, String>> = listOf(
        StoryBlock.GoToBeat("Closing") to "Go on with the beat Closing",
        StoryBlock.EndStory to "End the story",
    )
    private val everywhere: List<Pair<BlockDefinition, String>> = listOf(
        TimeBlock.WaitForEvent("Hit") to "Wait for the custom event Hit",
        BlockDefinition.If(ConditionDefinition.Beat("Closing")) to "If the story is at Closing",
        BlockDefinition.If(ConditionDefinition.Beat("Closing", isSo = false)) to "If the story isn't at Closing",
        BlockDefinition.If(ConditionDefinition.Beat("FindTheCat", BeatCheck.REACHED)) to "If the story has reached FindTheCat",
        BlockDefinition.If(ConditionDefinition.Beat("FindTheCat", BeatCheck.REACHED, isSo = false)) to "If the story hasn't reached FindTheCat",
        BlockDefinition.If(ConditionDefinition.Beat("Opening", BeatCheck.FINISHED)) to "If the story is past Opening",
        TimeBlock.WaitUntil(ConditionDefinition.Beat("Opening", BeatCheck.FINISHED, isSo = false)) to "Wait until the story isn't past Opening",
    )

    @Test
    fun aStoryReadsAsItIsTold() {
        (blocks + everywhere).forEach { (block, sentence) -> assertEquals(sentence, writer.sentenceOf(block).english) }
        assertEquals("Beat Opening", writer.headingOf(story.events.first()).english)
    }

    @Test
    fun whatItSaysIsReadBackWhereItCanBe() {
        val reader = SentenceReader(scope)
        (blocks + everywhere).forEach { (block, sentence) -> assertEquals(block, reader.read(sentence).firstOrNull(), sentence) }
        val elsewhere = SentenceReader(scope.copy(typeName = "SideStory"))
        assertEquals(emptyList(), elsewhere.read("Go on with the beat Closing"), "It is another storyline's.")
        everywhere.forEach { (block, sentence) -> assertEquals(block, elsewhere.read(sentence).firstOrNull(), sentence) }
        listOf("Go on with the beat Closing", "End the story", "If the story is at Closing").forEach { assertEquals(emptyList(), SentenceReader(WordedBlocks.scope).read(it), it) }
    }
}

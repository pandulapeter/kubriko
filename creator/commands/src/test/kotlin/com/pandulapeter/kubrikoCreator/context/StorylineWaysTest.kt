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

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.StoryBlock
import com.pandulapeter.kubrikoCreator.actors.StorylineTypes
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import kotlin.test.Test
import kotlin.test.assertEquals

class StorylineWaysTest {
    private val condition = BlockDefinition.If(ConditionDefinition.Chance())

    private fun beat(name: String, vararg blocks: BlockDefinition) = EventDefinition(EventType.BEAT, name = name, blocks = blocks.toList())

    private fun waysOf(vararg events: EventDefinition) = StorylineWays.of(ManagerTypeDefinition("Story", events = events.toList()))

    /**
     * Where the first of three beats goes on, being made of [blocks].
     */
    private fun waysOfFirst(vararg blocks: BlockDefinition) = waysOf(beat("First", *blocks), beat("Second"), beat("Third")).first().let { it.nextBeats to it.canEndStory }

    @Test
    fun aBeatGoesOnWithTheNextOneAndTheLastEndsTheStory() {
        assertEquals(
            listOf(
                BeatWays("First", eventIndex = 1, nextBeats = listOf(1), canEndStory = false, isReached = true),
                BeatWays("Second", eventIndex = 2, nextBeats = emptyList(), canEndStory = true, isReached = true),
            ),
            waysOf(EventDefinition(EventType.EVERY_FRAME), beat("First"), beat("Second")),
        )
        assertEquals(emptyList(), waysOf(EventDefinition(EventType.EVERY_FRAME)))
    }

    @Test
    fun aConditionGoesEitherWay() {
        assertEquals(listOf(1, 2) to false, waysOfFirst(condition, StoryBlock.GoToBeat("Third"), BlockDefinition.End))
        assertEquals(listOf(1) to true, waysOfFirst(condition, StoryBlock.EndStory))
        assertEquals(listOf(2) to true, waysOfFirst(condition, StoryBlock.GoToBeat("Third"), BlockDefinition.Else, StoryBlock.EndStory, BlockDefinition.End))
        assertEquals(listOf(1, 2) to false, waysOfFirst(condition, condition, StoryBlock.GoToBeat("Third"), BlockDefinition.Else, BlockDefinition.End, BlockDefinition.Else, StoryBlock.GoToBeat("Third"), BlockDefinition.End))
    }

    @Test
    fun whatIsAfterTheWayTakenNeverCounts() {
        assertEquals(listOf(2) to false, waysOfFirst(StoryBlock.GoToBeat("Third"), StoryBlock.EndStory))
        assertEquals(emptyList<Int>() to true, waysOfFirst(StoryBlock.EndStory, StoryBlock.GoToBeat("Third")))
        assertEquals(listOf(0) to false, waysOfFirst(StoryBlock.GoToBeat("First")))
    }

    @Test
    fun repeatingForeverIsLeftOnlyFromInside() {
        assertEquals(emptyList<Int>() to false, waysOfFirst(TimeBlock.RepeatForever, BlockDefinition.End, StoryBlock.EndStory))
        assertEquals(listOf(2) to false, waysOfFirst(TimeBlock.RepeatForever, condition, StoryBlock.GoToBeat("Third"), BlockDefinition.End, BlockDefinition.End))
    }

    @Test
    fun aBeatThatIsNotOfTheStorylineIsNoWay() {
        assertEquals(listOf(1) to false, waysOfFirst(StoryBlock.GoToBeat()))
        assertEquals(listOf(1) to false, waysOfFirst(StoryBlock.GoToBeat("Elsewhere")))
    }

    @Test
    fun theChronicleBranchesAtItsCrossroads() {
        val ways = StorylineWays.of(StorylineTypes.chronicle)
        assertEquals(listOf("Opening", "Listening", "Passing", "Crossroads", "Detour", "Closing"), ways.map { it.name })
        assertEquals(listOf(listOf(1), listOf(2), listOf(3), listOf(1, 5), listOf(5), emptyList()), ways.map { it.nextBeats })
        assertEquals(listOf("Crossroads", "Closing"), ways.filter { it.canEndStory }.map { it.name })
        assertEquals(listOf("Detour"), ways.filterNot { it.isReached }.map { it.name })
    }
}

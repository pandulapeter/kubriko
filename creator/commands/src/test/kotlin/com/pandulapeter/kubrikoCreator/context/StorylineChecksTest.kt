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
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import kotlin.test.Test
import kotlin.test.assertEquals

class StorylineChecksTest {
    private fun beat(name: String, vararg blocks: BlockDefinition) = EventDefinition(EventType.BEAT, name = name, blocks = blocks.toList())

    private fun unreached(vararg beats: EventDefinition) = ManagerTypeDefinition("Story", events = listOf(EventDefinition(EventType.EVERY_FRAME)) + beats).let { story ->
        HealthChecks.of(listOf(story), ProjectRelations(listOf(story), emptyMap()), emptyList()).filter { it.kind == HealthFinding.Kind.BEAT_NEVER_REACHED }.map { (it.subject as RelationSubject.Beat).name to it.place }
    }

    @Test
    fun aBeatNoWayLeadsToIsReported() {
        assertEquals(emptyList(), unreached(beat("First"), beat("Second"), beat("Third", StoryBlock.EndStory)))
        assertEquals(listOf<Pair<String, RelationPlace?>>("Second" to RelationPlace.Type("Story", 2)), unreached(beat("First", StoryBlock.GoToBeat("Third")), beat("Second", StoryBlock.GoToBeat("First")), beat("Third")))
        assertEquals(listOf("Second", "Third"), unreached(beat("First", TimeBlock.RepeatForever, BlockDefinition.End), beat("Second"), beat("Third")).map { it.first })
    }

    @Test
    fun aWayTakenAtTimesLeavesTheNextBeatReached() {
        assertEquals(emptyList(), unreached(beat("First", BlockDefinition.If(ConditionDefinition.Chance()), StoryBlock.GoToBeat("Third"), BlockDefinition.End), beat("Second", StoryBlock.EndStory), beat("Third")))
        assertEquals(emptyList(), unreached(beat("First", StoryBlock.GoToBeat()), beat("Second")), "It goes on as usual while none is chosen.")
    }

    @Test
    fun aBeatAllOfWhoseBranchesGoElsewhereLeavesTheNextOneUnreached() {
        val fork = beat("First", BlockDefinition.If(ConditionDefinition.Chance()), StoryBlock.GoToBeat("Third"), BlockDefinition.Else, StoryBlock.EndStory, BlockDefinition.End)
        assertEquals(listOf("Second"), unreached(fork, beat("Second"), beat("Third")).map { it.first })
    }
}

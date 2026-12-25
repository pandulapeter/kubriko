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
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.StoryBlock
import com.pandulapeter.kubrikoCreator.actors.TimeBlock

/**
 * Finds the beats no way through their storyline leads to.
 */
internal object StorylineChecks {

    fun of(types: List<BlockTypeDefinition>): List<HealthFinding> = types.flatMap { type ->
        val beats = type.events.withIndex().filter { it.value.type == EventType.BEAT }
        val reached = reachedOf(beats.map { it.value })
        beats.filterIndexed { index, _ -> index !in reached }.map { (eventIndex, beat) ->
            HealthFinding(HealthFinding.Kind.BEAT_NEVER_REACHED, RelationSubject.Beat(beat.name.orEmpty()), place = RelationPlace.Type(type.name, eventIndex))
        }
    }

    /**
     * The indexes of those of a storyline's [beats] it can get to from its first.
     */
    private fun reachedOf(beats: List<EventDefinition>): Set<Int> {
        val reached = LinkedHashSet<Int>()
        val waiting = ArrayDeque(beats.indices.take(1))
        while (waiting.isNotEmpty()) {
            val index = waiting.removeFirst()
            if (!reached.add(index)) continue
            if (index < beats.lastIndex && !alwaysGoesElsewhere(beats[index].blocks)) waiting += index + 1
            beats[index].blocks.filterIsInstance<StoryBlock.GoToBeat>().mapNotNullTo(waiting) { block -> beats.indexOfFirst { it.name == block.beat }.takeIf { it >= 0 } }
        }
        return reached
    }

    private fun alwaysGoesElsewhere(blocks: List<BlockDefinition>): Boolean {
        val nesting = BlockNesting.of(blocks).first
        return blocks.indices.any { index ->
            nesting[index].depth == 0 && when (val block = blocks[index]) {
                is StoryBlock.GoToBeat -> block.beat.isNotEmpty()
                StoryBlock.EndStory, TimeBlock.RepeatForever -> true
                else -> false
            }
        }
    }
}

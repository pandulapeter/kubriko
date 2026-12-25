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
 * Where a beat of a storyline can go on, as [StorylineWays] tells it.
 *
 * @param eventIndex Where the beat is among all the Events of its type.
 * @param nextBeats The places among the storyline's beats of those that can come right after it, each once and in
 *   their order: the one after it, or those its Blocks go on with.
 * @param canEndStory Whether the story can end with it.
 * @param isReached Whether any way through the storyline gets to it.
 */
public data class BeatWays(
    val name: String,
    val eventIndex: Int,
    val nextBeats: List<Int>,
    val canEndStory: Boolean,
    val isReached: Boolean,
)

/**
 * Works out how the beats of a storyline lead to each other, conditions counted as going either way.
 */
public object StorylineWays {

    /**
     * The beats of [type] in their order, empty for a type that is no storyline.
     */
    public fun of(type: BlockTypeDefinition): List<BeatWays> {
        val beats = type.events.withIndex().filter { it.value.type == EventType.BEAT }
        val names = beats.map { it.value.name }
        val ways = beats.mapIndexed { index, (_, beat) -> WaysOut(beat, names).apply { follow(index) } }
        val reached = reachedOf(ways)
        return beats.mapIndexed { index, (eventIndex, beat) ->
            BeatWays(
                name = beat.name.orEmpty(),
                eventIndex = eventIndex,
                nextBeats = ways[index].nextBeats.sorted(),
                canEndStory = ways[index].canEndStory,
                isReached = index in reached,
            )
        }
    }

    private fun reachedOf(ways: List<WaysOut>): Set<Int> {
        val reached = LinkedHashSet<Int>()
        val waiting = ArrayDeque(ways.indices.take(1))
        while (waiting.isNotEmpty()) {
            val index = waiting.removeFirst()
            if (reached.add(index)) waiting += ways[index].nextBeats
        }
        return reached
    }

    /**
     * Collects the ways out of one [beat] of a storyline whose beats are called [names].
     */
    private class WaysOut(
        beat: EventDefinition,
        private val names: List<String?>,
    ) {
        private val blocks = beat.blocks
        private val nesting = BlockNesting.of(blocks).first
        val nextBeats = LinkedHashSet<Int>()
        var canEndStory = false
            private set

        fun follow(index: Int) {
            if (alwaysLeaves(0, blocks.size)) return
            if (index < names.lastIndex) nextBeats += index + 1 else canEndStory = true
        }

        /**
         * Notes the ways out among the Blocks from [start] until [end], and returns whether what is after them never runs.
         */
        private fun alwaysLeaves(start: Int, end: Int): Boolean {
            var index = start
            while (index < end) {
                val block = blocks[index]
                when {
                    block is StoryBlock.GoToBeat -> {
                        // One that names no beat of the storyline does nothing in the game.
                        val target = names.indexOf(block.beat)
                        if (target >= 0) {
                            nextBeats += target
                            return true
                        }
                    }
                    block == StoryBlock.EndStory -> {
                        canEndStory = true
                        return true
                    }
                    nesting[index].role == BlockNesting.Role.OPENS -> {
                        val sectionEnd = BlockNesting.endOf(blocks, index) ?: blocks.size
                        if (sectionAlwaysLeaves(index, sectionEnd)) return true
                        index = sectionEnd
                    }
                }
                index++
            }
            return false
        }

        private fun sectionAlwaysLeaves(opening: Int, end: Int): Boolean {
            val otherwise = (opening + 1 until end).firstOrNull { nesting[it].role == BlockNesting.Role.ELSE && nesting[it].depth == nesting[opening].depth }
            val doesFirstPartLeave = alwaysLeaves(opening + 1, otherwise ?: end)
            val doesElseLeave = otherwise != null && alwaysLeaves(otherwise + 1, end)
            return blocks[opening] == TimeBlock.RepeatForever || (blocks[opening] is BlockDefinition.If && doesFirstPartLeave && doesElseLeave)
        }
    }
}

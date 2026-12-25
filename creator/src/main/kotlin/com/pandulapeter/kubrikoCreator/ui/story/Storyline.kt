/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.story

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.context.BeatWays
import com.pandulapeter.kubrikoCreator.context.StorylineWays

/**
 * A storyline as the Story overview shows it: a Manager type with the ways between its beats.
 */
internal data class Storyline(
    val type: ManagerTypeDefinition,
    val beats: List<BeatWays>,
) {
    val name: String get() = type.name

    fun eventOf(beat: BeatWays): EventDefinition = type.events[beat.eventIndex]

    /**
     * Where the beat at [index] goes among all the Events of the type when it is moved [by] a beat up (-1) or down (1), or
     * null at the end of the storyline.
     */
    fun targetOfMove(index: Int, by: Int): Int? = beats.getOrNull(index + by)?.eventIndex
}

/**
 * Whether this is one of the storylines: a Manager type with beats.
 */
internal val BlockTypeDefinition.isStoryline get() = this is ManagerTypeDefinition && events.any { it.type == EventType.BEAT }

/**
 * The storylines among [types], by name, with the Manager types of [alsoListed] whether they have beats or not.
 */
internal fun storylinesOf(types: List<BlockTypeDefinition>, alsoListed: Set<String> = emptySet()): List<Storyline> = types.filterIsInstance<ManagerTypeDefinition>()
    .filter { it.isStoryline || it.name in alsoListed }
    .sortedBy { it.name.lowercase() }
    .map { Storyline(it, StorylineWays.of(it)) }

/**
 * What the Story overview has selected: a storyline, or one of its beats.
 */
internal data class StoryPlace(
    val storyline: String,
    val beat: String? = null,
)

/**
 * The row of [storylines] this is, its storyline's when its beat is gone, and the first storyline's when that is gone too or
 * nothing was selected yet; null without storylines.
 */
internal fun StoryPlace?.rowAmong(storylines: List<Storyline>): StoryRow? {
    val rows = storyRowsOf(storylines)
    return rows.firstOrNull { it.place == this } ?: rows.firstOrNull { it.place == StoryPlace(this?.storyline.orEmpty()) } ?: rows.firstOrNull()
}

/**
 * A row of the outline: a storyline, or the beat at [beatIndex] of it.
 *
 * @param key Tells the row from every other, a second beat of a name included, which only a file written by hand has.
 */
internal data class StoryRow(
    val storyline: Storyline,
    val beatIndex: Int?,
    val key: String,
) {
    val beat: BeatWays? get() = beatIndex?.let(storyline.beats::get)
    val name: String get() = beat?.name ?: storyline.name
    val place: StoryPlace get() = StoryPlace(storyline.name, beat?.name)

    /**
     * Where this is once it was given [newName].
     */
    fun renamedTo(newName: String): StoryPlace = if (beat == null) StoryPlace(newName) else StoryPlace(storyline.name, newName)

    /**
     * What is selected in place of this once it is deleted: the beat after it, or before it, or else its storyline.
     */
    fun placeOnceDeleted(): StoryPlace {
        val neighbor = beatIndex?.let { storyline.beats.getOrNull(it + 1) ?: storyline.beats.getOrNull(it - 1) }
        return StoryPlace(storyline.name, neighbor?.name)
    }

    /**
     * Whether [selected] is what this shows, or one of its beats.
     */
    fun isHolding(selected: StoryPlace?): Boolean = selected != null && selected.storyline == storyline.name && (beat == null || beat?.name == selected.beat)
}

/**
 * The rows of the outline of [storylines]: each with its beats under it, in their order.
 */
internal fun storyRowsOf(storylines: List<Storyline>): List<StoryRow> = storylines.flatMap { storyline ->
    val seen = HashMap<String, Int>()
    listOf(StoryRow(storyline, beatIndex = null, key = storyline.name)) + storyline.beats.mapIndexed { index, beat ->
        val earlier = seen.merge(beat.name, 1, Int::plus)
        StoryRow(storyline, beatIndex = index, key = "${storyline.name}/${beat.name}/$earlier")
    }
}

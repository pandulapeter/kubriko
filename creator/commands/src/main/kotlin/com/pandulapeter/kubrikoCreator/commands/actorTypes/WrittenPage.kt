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

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * What a text of several lines was read as ([WrittenPageReader]): what is before its first heading, and an Event for each.
 *
 * @param isCut Whether the text went on for longer than is read of it.
 * @param speakers Who speaks in it without being in the project's cast, as it first calls them: those [newCast] is for, and those
 *   whose lines are notes.
 * @param newCast The members of the cast it was read with that the project doesn't have yet.
 */
public data class WrittenPage(
    val parts: List<Part>,
    val isCut: Boolean,
    val speakers: List<String> = emptyList(),
    val newCast: List<CastMemberDefinition> = emptyList(),
) {
    /**
     * What goes where the text is put, rather than into an Event of its own.
     */
    val blocks: List<BlockDefinition> get() = parts.firstOrNull { it.heading == null && it.event == null }?.blocks.orEmpty()

    val events: List<EventDefinition> get() = parts.filter { it.problem == null }.mapNotNull { it.event }

    /**
     * @param event The Event, with its [blocks], or null for what goes into one that is there or is under a heading that says no Event.
     * @param heading The line above its [lines], or null for what is before the first.
     * @param problem Why the type can't have it, in which case nothing of it is added.
     * @param blocks What the [lines] are, with the ends of the sections they leave open.
     */
    public data class Part(
        val event: EventDefinition?,
        val heading: String?,
        val problem: Rejection?,
        val lines: List<Line>,
        val blocks: List<BlockDefinition>,
    )

    /**
     * @param number Which line of the text it is, from 0.
     * @param depth How many sections it is in.
     * @param block The Block it became, a note of its [text] if it is the sentence of none that can be there.
     * @param choices The Blocks it is the sentence of when there are several, of which [block] is the one chosen.
     */
    public data class Line(
        val number: Int,
        val text: String,
        val depth: Int,
        val block: BlockDefinition,
        val isNote: Boolean,
        val choices: List<BlockDefinition> = emptyList(),
    )
}

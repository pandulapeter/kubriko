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

import com.pandulapeter.kubrikoCreator.actors.BeatNaming
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.Storylines
import com.pandulapeter.kubrikoCreator.commands.Asked
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveEvent
import com.pandulapeter.kubrikoCreator.commands.managerTypes.DeleteManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType
import com.pandulapeter.kubrikoCreator.commands.storylines.DeleteBeat
import com.pandulapeter.kubrikoCreator.commands.storylines.RenameBeat

/**
 * What the Story overview changes, each through its command.
 *
 * @param onCommand Runs a command, a delete once it is confirmed.
 * @param onCommandIfValid Runs a command, or returns why it can't be run.
 * @param listed Told what a storyline is renamed to, so that it stays listed.
 */
internal class StoryActions(
    private val onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit,
    private val onCommandIfValid: (Invocation<*>) -> Rejection?,
    private val listed: ListedStorylines,
) {
    /**
     * Adds a beat with a name no other has to [storyline] after the one at [index], or after them all, and tells its name once
     * it is there.
     */
    fun addBeat(storyline: Storyline, index: Int, storylines: List<Storyline>, onAdded: (beat: String) -> Unit) {
        val name = BeatNaming.freeName(BeatNaming.DEFAULT_NAME, Storylines.beatNamesOf(storylines.map { it.type }))
        val eventIndex = storyline.beats.getOrNull(index)?.let { it.eventIndex + 1 }
        onCommand(Invocation(AddEvent, AddEvent.Input(storyline.name, EventType.BEAT, name = name, index = eventIndex), asked = Asked(storyline.type))) { onAdded(name) }
    }

    fun moveBeat(storyline: Storyline, index: Int, by: Int) {
        val target = storyline.targetOfMove(index, by) ?: return
        onCommand(Invocation(MoveEvent, MoveEvent.Input(storyline.name, storyline.beats[index].eventIndex, target), asked = Asked(storyline.type))) {}
    }

    /**
     * Renames what [row] shows, or returns why it can't be called [newName].
     */
    fun rename(row: StoryRow, newName: String): Rejection? {
        val beat = row.beat?.name
        return when {
            newName == (beat ?: row.storyline.name) -> null
            beat == null -> onCommandIfValid(Invocation(RenameManagerType, RenameManagerType.Input(row.storyline.name, newName))).also { if (it == null) listed.keep(newName) }
            else -> onCommandIfValid(Invocation(RenameBeat, RenameBeat.Input(beat, newName)))
        }
    }

    fun delete(row: StoryRow, onDeleted: () -> Unit) {
        val beat = row.beat?.name
        onCommand(if (beat == null) Invocation(DeleteManagerType, DeleteManagerType.Input(row.storyline.name)) else Invocation(DeleteBeat, DeleteBeat.Input(beat)), onDeleted)
    }
}

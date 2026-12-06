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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.routineHoldersOf
import com.pandulapeter.kubrikoCreator.actors.routineName
import com.pandulapeter.kubrikoCreator.actors.routineNames
import com.pandulapeter.kubrikoCreator.actors.withRoutineUnchosen
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.ReplaceTypes
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation

/**
 * The routines each type's Blocks may start, by its name: an Actor type's line's ([routineHoldersOf]), or a Manager type's own.
 */
internal fun CommandContext.routinesReached(): Map<String, Set<String>> {
    val types = requireBlockTypes.types.value
    val family = ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>())
    val byName = types.associateBy { it.name }
    return types.associate { type ->
        type.name to if (type is ActorTypeDefinition) family.routineHoldersOf(type.name).flatMapTo(HashSet()) { byName[it]?.routineNames.orEmpty() } else type.routineNames.toSet()
    }
}

/**
 * Runs [change], which may take away a routine's last Event (removing one or deleting a type; a new parent is refused
 * instead while a Block would lose its routine), and
 * then leaves the Start and Stop routine Blocks naming a routine their type reached before but no longer does naming
 * none, so none names what isn't there. Undoing puts those Blocks back before undoing [change].
 */
@OptIn(EditorMutation::class)
internal suspend fun CommandContext.unchoosingGoneRoutines(change: suspend () -> Applied): Applied {
    val before = routinesReached()
    val applied = change()
    val after = routinesReached()
    val originals = requireBlockTypes.types.value.mapNotNull { type ->
        val gone = before[type.name].orEmpty() - after[type.name].orEmpty()
        val unchosen = gone.fold(type) { changed, routine -> changed.withRoutineUnchosen(routine) }
        type.takeIf { gone.isNotEmpty() && unchosen != type }?.also { requireBlockTypes.put(unchosen) }
    }
    if (originals.isEmpty() || applied.failure != null) return applied
    return applied.copy(inverse = Invocation(CompositeCommand, CompositeCommand.Input(listOf(Invocation(ReplaceTypes, ReplaceTypes.Input(originals))) + listOfNotNull(applied.inverse))))
}

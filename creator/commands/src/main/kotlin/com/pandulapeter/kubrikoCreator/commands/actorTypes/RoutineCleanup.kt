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

import com.pandulapeter.kubrikoCreator.actors.NameRole
import com.pandulapeter.kubrikoCreator.actors.NamedKind
import com.pandulapeter.kubrikoCreator.actors.routinesReachedBy
import com.pandulapeter.kubrikoCreator.actors.withNames
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.ReplaceTypes
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation

/**
 * Runs [change], which may take away a routine's last Event (removing one or deleting a type; a new parent is refused
 * instead while a Block would lose its routine), and
 * then leaves the Start and Stop routine Blocks naming a routine their type reached before but no longer does naming
 * none, so none names what isn't there. Undoing puts those Blocks back before undoing [change].
 */
@OptIn(EditorMutation::class)
internal suspend fun CommandContext.unchoosingGoneRoutines(change: suspend () -> Applied): Applied {
    val before = routinesReachedBy(requireBlockTypes.types.value)
    val applied = change()
    val after = routinesReachedBy(requireBlockTypes.types.value)
    val originals = requireBlockTypes.types.value.mapNotNull { type ->
        val gone = before[type.name].orEmpty() - after[type.name].orEmpty()
        val unchosen = type.withNames { use -> if (use.kind == NamedKind.ROUTINE && use.role == NameRole.CONTROLS && use.name in gone) "" else use.name }
        type.takeIf { gone.isNotEmpty() && unchosen != type }?.also { requireBlockTypes.put(unchosen) }
    }
    if (originals.isEmpty() || applied.failure != null) return applied
    return applied.copy(inverse = Invocation(CompositeCommand, CompositeCommand.Input(listOf(Invocation(ReplaceTypes, ReplaceTypes.Input(originals))) + listOfNotNull(applied.inverse))))
}

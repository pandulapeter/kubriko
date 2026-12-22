/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireType

/**
 * Runs [change], which changes types there before and after it, and is undone by putting each back as it was: an inverse
 * worked out by hand can lose what its command didn't think of. Only a change made while typing works its own out.
 */
internal suspend fun CommandContext.keepingTypes(change: suspend () -> Unit): Applied {
    // The stand-in of the shared custom Blocks is there before the first of them is.
    val before = requireBlockTypes.types.value + requireType(ProjectCustomBlocks.TYPE_NAME)
    change()
    val replaced = before.filter { type -> requireType(type.name).let { it !== type && it != type } }
    return if (replaced.isEmpty()) Applied(inverse = null, isUnchanged = true) else Applied(inverse = Invocation(ReplaceTypes, ReplaceTypes.Input(replaced)))
}

/**
 * Runs [change], which adds what each Scene it changes held before to the map it is given, and whose undo then also puts
 * those Scenes back byte for byte: one written by hand isn't laid out as Kubriko Creator would, and may hold what the change
 * dropped. They go first, which leaves the rest of the undo nothing to change in them.
 */
internal suspend fun keepingScenes(change: suspend (replaced: MutableMap<String, String>) -> Applied): Applied {
    val replaced = LinkedHashMap<String, String>()
    val applied = change(replaced)
    if (applied.failure != null || replaced.isEmpty()) return applied
    val restoring = Invocation(ReplaceScenes, ReplaceScenes.Input(replaced))
    return applied.copy(
        inverse = applied.inverse?.let { Invocation(CompositeCommand, CompositeCommand.Input(listOf(restoring, it.copy(isRestoring = true)))) } ?: restoring,
        isUnchanged = false,
    )
}

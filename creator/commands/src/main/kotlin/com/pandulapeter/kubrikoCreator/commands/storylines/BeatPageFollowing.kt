/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.storylines

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NameTransform
import com.pandulapeter.kubrikoCreator.actors.NamedKind
import com.pandulapeter.kubrikoCreator.actors.withNames
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.followInTypes
import com.pandulapeter.kubrikoCreator.commands.thenRestoring
import com.pandulapeter.kubrikoCreator.commands.typesChangedBy
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import com.pandulapeter.kubrikoCreator.screenplay.PathMove
import com.pandulapeter.kubrikoCreator.screenplay.applyTo

/**
 * What [change], which moves a page or a folder of them as [move] says, does, once the beats described on what moved name it where
 * it is now. Undoing it puts them back.
 */
@EditorMutation
internal suspend fun CommandContext.withBeatPagesFollowed(move: PathMove, change: suspend () -> Applied): Applied {
    val applied = change()
    val movingBack = applied.inverse ?: return applied
    return applied.copy(inverse = movingBack.thenRestoring(followInTypes(followingPages(move))))
}

/**
 * The storylines with beats described on what [move] moved, as they are once those name it where it is now.
 */
internal fun CommandContext.storylinesFollowing(move: PathMove): List<BlockTypeDefinition> = followingPages(move).let { following -> typesChangedBy { it.withNames(following) } }

private fun followingPages(move: PathMove) = NameTransform { use ->
    if (use.kind == NamedKind.PAGE) listOf(move).applyTo(PageNaming.pathOf(use.name))?.let(PageNaming::nameOf) ?: use.name else use.name
}

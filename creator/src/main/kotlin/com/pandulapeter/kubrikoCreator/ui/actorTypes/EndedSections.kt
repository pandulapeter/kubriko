/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockNesting

/**
 * The kind of the Block whose section each of [blocks] ends, by their [nesting]: an end Block's If, Repeat, Repeat
 * forever, or With Actors, and null for every other Block, so an end Block can say what it ends.
 */
internal fun endedSectionsOf(blocks: List<BlockDefinition>, nesting: List<BlockNesting>): List<BlockKind?> {
    val openSections = ArrayDeque<BlockKind>()
    return blocks.mapIndexed { index, block ->
        when (nesting[index].role) {
            BlockNesting.Role.OPENS -> null.also { openSections.addLast(BlockKind.of(block)) }
            BlockNesting.Role.CLOSES -> openSections.removeLastOrNull()
            else -> null
        }
    }
}

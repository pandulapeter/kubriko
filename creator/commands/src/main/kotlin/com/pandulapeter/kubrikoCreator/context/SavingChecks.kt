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

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.SavingBlock

/**
 * Finds a game that saves what nothing ever loads.
 */
internal object SavingChecks {

    /**
     * @param kotlin The project's Kotlin, which may load the game itself.
     */
    fun of(types: List<BlockTypeDefinition>, kotlin: Collection<String>): List<HealthFinding> {
        val blocks = types.flatMap { type -> type.events.flatMapIndexed { eventIndex, event -> event.blocks.mapIndexed { blockIndex, block -> block to RelationPlace.Type(type.name, eventIndex, blockIndex = blockIndex) } } }
        if (blocks.any { (block) -> block == SavingBlock.LoadGame } || kotlin.any { GeneratedNames.PROGRESS in it }) return emptyList()
        val (_, place) = blocks.firstOrNull { (block) -> block == SavingBlock.SaveGame } ?: return emptyList()
        return listOf(HealthFinding(HealthFinding.Kind.SAVED_GAME_NEVER_LOADED, RelationSubject.Type(place.name), place = place))
    }
}

/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventTrigger
import com.pandulapeter.kubrikoCreator.actors.StandIn
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypes

/**
 * What names a place inside a type: the Event's [trigger], and the [block] of it, unless the place is the Event itself.
 */
internal data class TypePlaceParts(
    val trigger: EventTrigger,
    val block: BlockPlace?,
)

/**
 * A Block of an Event by its [kind].
 *
 * @param number Which Block of the Event it is, counted from 1, when the Event has another one of its [kind].
 */
internal data class BlockPlace(
    val kind: BlockKind,
    val number: Int?,
)

/**
 * What names the Event at [eventIndex] of [type], or that Event's Block at [blockIndex], or null when it isn't there.
 */
internal fun typePlacePartsOf(type: BlockTypeDefinition?, eventIndex: Int, blockIndex: Int?): TypePlaceParts? {
    val event = type?.events?.getOrNull(eventIndex) ?: return null
    if (blockIndex == null) return TypePlaceParts(event.trigger, block = null)
    val kind = BlockKind.of(event.blocks.getOrNull(blockIndex) ?: return null)
    return TypePlaceParts(event.trigger, BlockPlace(kind, number = if (event.blocks.count { BlockKind.of(it) == kind } > 1) blockIndex + 1 else null))
}

/**
 * The project's types by name, for wording places in them. It stays the same while they change, so that an edit reaches
 * only the places it words differently.
 *
 * @param types Reads the types there are, from snapshot state.
 */
@Stable
internal class PlaceTypes(types: () -> List<BlockTypeDefinition> = { emptyList() }) {
    private val byName by derivedStateOf { types().associateBy { it.name } }

    operator fun get(name: String): BlockTypeDefinition? = byName[name]
}

/**
 * The types whose places are worded, where the workspace provides them; none elsewhere, which leaves places counted.
 */
internal val LocalPlaceTypes = staticCompositionLocalOf { PlaceTypes() }

/**
 * The [LocalPlaceTypes] of the project of [blockTypes], which is null for one without types.
 */
@Composable
internal fun rememberPlaceTypes(blockTypes: BlockTypes?): PlaceTypes {
    val types = blockTypes?.types?.collectAsState()
    val standIns = StandIn.entries.map { it to blockTypes?.definitions(it.kind)?.collectAsState() }
    return remember(types, standIns.map { it.second }) { PlaceTypes { types?.value.orEmpty() + standIns.map { (standIn, definitions) -> standIn.of(definitions?.value.orEmpty()) } } }
}

/**
 * The [typePlacePartsOf] a place, read again only by what shows it, and only when they change.
 */
@Composable
internal fun rememberTypePlaceParts(typeName: String, eventIndex: Int, blockIndex: Int?): TypePlaceParts? {
    val types = LocalPlaceTypes.current
    return remember(types, typeName, eventIndex, blockIndex) { derivedStateOf { typePlacePartsOf(types[typeName], eventIndex, blockIndex) } }.value
}

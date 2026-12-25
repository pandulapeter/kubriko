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
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.RoutinePlacement
import com.pandulapeter.kubrikoCreator.actors.opensSection

/**
 * Where a Block works that the Event shown can't have.
 */
internal sealed interface BlockPlace {

    /**
     * An Event of [type], a custom Block's having [result].
     */
    data class Event(val type: EventType, val result: CustomBlockResult? = null) : BlockPlace

    /**
     * A With Actors section, in any Event.
     */
    data object AmongActors : BlockPlace
}

/**
 * A Block the Event shown can't have, as the palette would offer it ([found]), and the [place] of the same type where it works.
 */
internal data class BlockElsewhere(
    val found: PaletteBlock,
    val place: BlockPlace,
)

/**
 * The Blocks a type has only elsewhere than in the Event shown, and [customBlocks], the ones the calls among them call.
 */
internal data class BlocksElsewhere(
    val blocks: List<BlockElsewhere> = emptyList(),
    val customBlocks: List<CallableCustomBlock> = emptyList(),
)

/**
 * The Blocks that an Event of [eventType] (a custom Block's having [result]) of a type of [typeKind] can't have, though the
 * type can, in one of its [eventTypes] or a With Actors section: the kinds that [paletteEntriesOf] leaves out there, and
 * calls of [waitedFor], the custom Blocks that take time where nothing [canWait] for them. A With Actors section is only a
 * place if [areThereActorTypes].
 */
internal fun blocksElsewhere(
    eventType: EventType,
    typeKind: BlockTypeKind,
    eventTypes: Collection<EventType>,
    waitedFor: List<CallableCustomBlock>,
    result: CustomBlockResult?,
    hasOther: Boolean,
    canWait: Boolean,
    areThereActorTypes: Boolean = true,
): BlocksElsewhere {
    val kinds = BlockCategory.entries.flatMap { category ->
        category.kinds.filter { it != BlockKind.CALL_BLOCK && !it.isOfferedIn(eventType, typeKind, result, hasOther, canWait) }.mapNotNull { kind ->
            kind.placeIn(typeKind, eventTypes)?.takeIf { areThereActorTypes || it != BlockPlace.AmongActors }?.let { BlockElsewhere(PaletteBlock(kind.createDefaultIn(typeKind), PaletteTab.BuiltIn(category)), it) }
        }
    }
    val calls = if (EventType.ROUTINE in eventTypes) waitedFor.map { BlockElsewhere(PaletteBlock(it.toCall(), it.tab), BlockPlace.Event(EventType.ROUTINE)) } else emptyList()
    return BlocksElsewhere(kinds + calls, waitedFor)
}

/**
 * Where a Block of this kind that not every Event can have works in a type of [typeKind] with [eventTypes], or null if the type
 * can't have it at all.
 */
private fun BlockKind.placeIn(typeKind: BlockTypeKind, eventTypes: Collection<EventType>): BlockPlace? {
    if (needsActor && typeKind == BlockTypeKind.MANAGER) return BlockPlace.AmongActors.takeIf { canActOnOther }
    val only = onlyIn
    val place = when {
        only != null -> BlockPlace.Event(only, givenResult)
        routines == RoutinePlacement.ONLY_IN_ROUTINES -> BlockPlace.Event(EventType.ROUTINE)
        routines == RoutinePlacement.OUTSIDE_ROUTINES -> BlockPlace.Event(EventType.EVERY_FRAME)
        needsOther -> BlockPlace.Event(EventType.COLLISION).takeIf { it.type in eventTypes } ?: BlockPlace.AmongActors
        else -> return null
    }
    return place.takeIf { it !is BlockPlace.Event || it.type in eventTypes }
}

/**
 * The index of the first of [events], of the type [scope] is about, that is one of this place and takes [blocks], or null if the
 * type has none yet. One limited to a state isn't, as what is added there would run only then, but every routine is as good as
 * another.
 */
internal fun BlockPlace.Event.indexIn(events: List<EventDefinition>, scope: BlockScope, blocks: List<BlockDefinition>): Int? = events
    .indexOfFirst { event ->
        (if (type.isRoutine && type != EventType.BEAT) event.type.isRoutine else event.type == type && !event.isLimitedToState) && (result == null || event.result == result) && !event.kotlinBody && scope.allows(blocks, event)
    }
    .takeIf { it >= 0 }

/**
 * [this] Block as it is added, with its end Block if it opens a section, so that what is added after it goes inside.
 */
internal fun BlockDefinition.withItsEnd(): List<BlockDefinition> = if (opensSection) listOf(this, BlockDefinition.End) else listOf(this)

private val EventDefinition.isLimitedToState: Boolean get() = type.canBeLimitedToState && state != null

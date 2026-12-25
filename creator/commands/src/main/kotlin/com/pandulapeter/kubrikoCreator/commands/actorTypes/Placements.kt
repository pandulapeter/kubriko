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

import com.pandulapeter.kubrikoCreator.actors.ActingBlock
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.PropertyReference
import com.pandulapeter.kubrikoCreator.actors.isAvailableIn

/**
 * Why a type of [kind] can't have an Event of this type, or null if it can: the Event's own reason
 * ([EventType.misplacedProblem]), named as the editor names it.
 */
internal fun EventType.problemIn(kind: BlockTypeKind): PlacementProblem? = if (isAvailableIn(kind)) {
    null
} else {
    checkNotNull(misplacedProblem) { "$this has no misplacedProblem, though a $kind type can't have it." }
}

/**
 * Why [this] Block can't be in an Event of [eventType] of a type of [kind], where it [hasOther] Actor to reach or not, or null if it
 * can: what a Manager type lacks comes first, since no Event of one could take the Block, then what the Block needs of where it is.
 * Except for acting on the other Actor, each reason is its kind's own ([BlockKind.managerTypeProblem], [BlockKind.otherEventProblem]).
 */
internal fun BlockDefinition.problemIn(eventType: EventType, kind: BlockTypeKind, hasOther: Boolean): PlacementProblem? = when {
    isAvailableIn(eventType, kind, hasOther) -> null
    this is ActingBlock && onOther -> PlacementProblem.BLOCK_ON_OTHER_WITHOUT_OTHER
    else -> BlockKind.of(this).let { blockKind ->
        checkNotNull(blockKind.managerTypeProblem.takeIf { kind == BlockTypeKind.MANAGER } ?: blockKind.exceptedProblemIn(eventType) ?: blockKind.otherEventProblem) { "$this has no reason for not being in a $eventType Event of a $kind type." }
    }
}

private fun BlockKind.exceptedProblemIn(eventType: EventType) = PlacementProblem.BLOCK_WAIT_FOR_EVENT_IN_CONVERSATION.takeIf { eventType == exceptIn }

/**
 * Why a Block can't name a Property of this kind that its type (or the Manager type it names) doesn't have.
 */
internal val PropertyKind.missingProblem: PlacementProblem
    get() = when (this) {
        PropertyKind.NUMBER -> PlacementProblem.NUMBER_PROPERTY_MISSING
        PropertyKind.TEXT -> PlacementProblem.TEXT_PROPERTY_MISSING
        PropertyKind.TOGGLE -> PlacementProblem.TOGGLE_PROPERTY_MISSING
        PropertyKind.COLOR -> PlacementProblem.COLOR_PROPERTY_MISSING
        PropertyKind.ACTOR_TYPE -> PlacementProblem.ACTOR_TYPE_PROPERTY_MISSING
        PropertyKind.SOUND -> PlacementProblem.SOUND_PROPERTY_MISSING
        PropertyKind.MUSIC -> PlacementProblem.MUSIC_PROPERTY_MISSING
        PropertyKind.SCENE -> PlacementProblem.SCENE_PROPERTY_MISSING
        PropertyKind.KEY -> PlacementProblem.KEY_PROPERTY_MISSING
        PropertyKind.NUMBER_LIST, PropertyKind.TEXT_LIST -> PlacementProblem.LIST_PROPERTY_MISSING
        PropertyKind.ACTOR, PropertyKind.PLACE -> noActorProperty()
    }

/**
 * Why a Block can't name a Property of this kind that its type (or the Manager type it names) doesn't have, when some it
 * has are named similarly.
 */
internal val PropertyKind.missingSimilarProblem: PlacementProblem
    get() = when (this) {
        PropertyKind.NUMBER -> PlacementProblem.NUMBER_PROPERTY_MISSING_SIMILAR
        PropertyKind.TEXT -> PlacementProblem.TEXT_PROPERTY_MISSING_SIMILAR
        PropertyKind.TOGGLE -> PlacementProblem.TOGGLE_PROPERTY_MISSING_SIMILAR
        PropertyKind.COLOR -> PlacementProblem.COLOR_PROPERTY_MISSING_SIMILAR
        PropertyKind.ACTOR_TYPE -> PlacementProblem.ACTOR_TYPE_PROPERTY_MISSING_SIMILAR
        PropertyKind.SOUND -> PlacementProblem.SOUND_PROPERTY_MISSING_SIMILAR
        PropertyKind.MUSIC -> PlacementProblem.MUSIC_PROPERTY_MISSING_SIMILAR
        PropertyKind.SCENE -> PlacementProblem.SCENE_PROPERTY_MISSING_SIMILAR
        PropertyKind.KEY -> PlacementProblem.KEY_PROPERTY_MISSING_SIMILAR
        PropertyKind.NUMBER_LIST, PropertyKind.TEXT_LIST -> PlacementProblem.LIST_PROPERTY_MISSING_SIMILAR
        PropertyKind.ACTOR, PropertyKind.PLACE -> noActorProperty()
    }

/**
 * Why a Block can't name a Property that its type (or the Manager type it names) has only of a kind it can't use.
 */
internal val PropertyReference.otherKindProblem: PlacementProblem
    get() = if (otherKind != null) PlacementProblem.LIST_PROPERTY_OF_OTHER_KIND else when (kind) {
        PropertyKind.NUMBER -> PlacementProblem.NUMBER_PROPERTY_OF_OTHER_KIND
        PropertyKind.TEXT -> PlacementProblem.TEXT_PROPERTY_OF_OTHER_KIND
        PropertyKind.TOGGLE -> PlacementProblem.TOGGLE_PROPERTY_OF_OTHER_KIND
        PropertyKind.COLOR -> PlacementProblem.COLOR_PROPERTY_OF_OTHER_KIND
        PropertyKind.ACTOR_TYPE -> PlacementProblem.ACTOR_TYPE_PROPERTY_OF_OTHER_KIND
        PropertyKind.SOUND -> PlacementProblem.SOUND_PROPERTY_OF_OTHER_KIND
        PropertyKind.MUSIC -> PlacementProblem.MUSIC_PROPERTY_OF_OTHER_KIND
        PropertyKind.SCENE -> PlacementProblem.SCENE_PROPERTY_OF_OTHER_KIND
        PropertyKind.KEY -> PlacementProblem.KEY_PROPERTY_OF_OTHER_KIND
        PropertyKind.NUMBER_LIST -> PlacementProblem.NUMBER_LIST_PROPERTY_OF_OTHER_KIND
        PropertyKind.TEXT_LIST -> PlacementProblem.TEXT_LIST_PROPERTY_OF_OTHER_KIND
        PropertyKind.ACTOR, PropertyKind.PLACE -> noActorProperty()
    }

private fun noActorProperty(): Nothing = throw IllegalArgumentException("No Property is an Actor or a place.")

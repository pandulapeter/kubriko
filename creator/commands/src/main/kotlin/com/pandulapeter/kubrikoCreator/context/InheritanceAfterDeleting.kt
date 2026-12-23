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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily.Companion.replaces
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.withoutParent

/**
 * What deleting the Actor types [deleted] together copies into the ones that inherit from them and stay ([withoutParent]),
 * so that the usages of what is deleted are those left once that is done.
 */
internal class InheritanceAfterDeleting(
    private val types: List<BlockTypeDefinition>,
    private val deleted: Set<String>,
    private val customEvents: List<CustomEventDefinition>,
) {
    private val heirs = types.filterIsInstance<ActorTypeDefinition>().filter { it.name !in deleted }.mapNotNull(::heirOf).associateBy { it.before.name }

    /**
     * The first Actor type to delete that can't be, with the child that can't do without it.
     */
    val refused: Pair<String, String>? = heirs.values.firstNotNullOfOrNull { heir -> heir.refusedParent?.let { it to heir.before.name } }

    /**
     * The Actor types the copying changes, as it leaves them.
     */
    val heirsAfter: List<ActorTypeDefinition> = heirs.values.filter { it.refusedParent == null }.map { it.after }

    /**
     * The types as the copying leaves them.
     */
    val typesAfter: List<BlockTypeDefinition> = types.map { heirs[it.name]?.after ?: it }

    /**
     * [typesAfter] with every Event and Block where it is now: an heir's own as they are, followed by those it takes over.
     */
    val typesNow: List<BlockTypeDefinition> = types.map { type ->
        heirs[type.name]?.let { heir -> heir.after.copy(events = heir.before.events + heir.takenOver.map { it.event }) } ?: type
    }

    /**
     * That each heir takes over what it inherits, or keeps its parent from being deleted.
     */
    val usages: List<Usage> = heirs.values.map { heir ->
        val parent = heir.refusedParent ?: checkNotNull(heir.before.parent)
        val effect = if (heir.refusedParent == null) UsageEffect.INHERITED_COPIED else UsageEffect.PREVENTS_DELETING
        Usage(UsagePlace.InModel(RelationPlace.Type(heir.before.name)), RelationKind.INHERITS_FROM, RelationSubject.Type(parent), effect)
    }

    /**
     * [usage] of [typesNow], in the Event it is in now if an heir takes that over.
     */
    fun whereItIsNow(usage: Usage): Usage {
        val place = (usage.place as? UsagePlace.InModel)?.place as? RelationPlace.Type ?: return usage
        val heir = heirs[place.name] ?: return usage
        val origin = place.eventIndex?.let { heir.takenOver.getOrNull(it - heir.before.events.size) } ?: return usage
        return usage.copy(place = UsagePlace.InModel(place.copy(name = origin.type, eventIndex = origin.eventIndex)))
    }

    private fun heirOf(type: ActorTypeDefinition): Heir? {
        if (type.parent !in deleted) return null
        var current = type
        val takenOver = ArrayList<TakenOver>()
        while (true) {
            val family = ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>().map { if (it.name == type.name) current else it })
            val parent = family.parentOf(type.name)?.takeIf { it in deleted } ?: break
            current = family.withoutParent(type.name, customEvents) ?: return Heir(type, type, emptyList(), refusedParent = parent)
            val events = type.events + takenOver.map { it.event }
            family.definitionOf(parent)?.events.orEmpty().forEachIndexed { index, event ->
                val replacing = events.filter { it.replaces(event) }
                if (replacing.isEmpty() || replacing.any { BlockDefinition.RunParentEvent in it.blocks }) takenOver += TakenOver(parent, index, event)
            }
        }
        return if (current === type) null else Heir(type, current, takenOver, refusedParent = null)
    }

    private class Heir(
        val before: ActorTypeDefinition,
        val after: ActorTypeDefinition,
        val takenOver: List<TakenOver>,
        val refusedParent: String?,
    )

    /**
     * The [event] at [eventIndex] of the deleted [type], which an heir takes over.
     */
    private class TakenOver(
        val type: String,
        val eventIndex: Int,
        val event: EventDefinition,
    )
}

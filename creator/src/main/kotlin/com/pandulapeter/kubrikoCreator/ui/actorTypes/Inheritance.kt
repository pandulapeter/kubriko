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

import com.pandulapeter.kubrikoCreator.actors.ActorAppearance
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventTrigger
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.PropertyKind

/**
 * What a type's editor shows about inheritance: the Properties an Actor type gets from its parent, the Events it does and
 * doesn't replace, the types and classes it can have as a parent, and the ones that have it as theirs.
 *
 * @param replacedTriggers What makes the parent's Events happen that the type has Events of its own for.
 * @param kotlinParent The hand-written class it, or an Actor type's family, extends.
 */
internal data class Inheritance(
    val properties: List<InheritedProperty> = emptyList(),
    val events: List<EventDefinition> = emptyList(),
    val replacedTriggers: Set<EventTrigger> = emptySet(),
    val parentChoices: List<String> = emptyList(),
    val children: List<String> = emptyList(),
    val appearance: ActorAppearance = ActorAppearance(),
    val kotlinParent: KotlinParent? = null,
) {
    /**
     * With the hand-written classes [parents] among the parents to choose from, of which it extends [parent].
     */
    fun withKotlinParents(parents: List<KotlinParent>, parent: KotlinParent?) = if (parents.isEmpty()) this else copy(
        parentChoices = parentChoices + parents.map { it.qualifiedName },
        kotlinParent = parent,
    )

    companion object {

        /**
         * The inheritance of [definition] among [types]; nothing for a Manager type, which only hand-written classes can be a parent of. The Events come from [types], so
         * [family] only has to match their names, parents, and Properties.
         */
        fun of(
            definition: BlockTypeDefinition,
            types: List<BlockTypeDefinition>,
            family: ActorTypeFamily = ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>()),
        ): Inheritance {
            if (definition !is ActorTypeDefinition) return Inheritance()
            val actorTypes = types.filterIsInstance<ActorTypeDefinition>()
            val descendants = family.descendantsOf(definition.name).toSet()
            val byName = actorTypes.associateBy { it.name }
            val inheritedEvents = family.parentOf(definition.name)?.let { family.eventsOf(it, byName::get) }.orEmpty()
            val (replaced, kept) = with(ActorTypeFamily) { inheritedEvents.partition { inherited -> definition.events.any { it.replaces(inherited) } } }
            val ancestors = family.ancestorsOf(definition.name)
            return Inheritance(
                properties = family.parentOf(definition.name)?.let(family::propertiesOf).orEmpty().mapNotNull { inherited ->
                    val own = definition.properties.firstOrNull { it.name == inherited.name }
                    if (own != null && PropertyKind.of(own) != PropertyKind.of(inherited)) return@mapNotNull null
                    val owner = ancestors.first { ancestor -> byName[ancestor]?.properties?.any { it.name == inherited.name } == true }
                    InheritedProperty(property = own ?: inherited, owner = owner, hasOwnValue = own != null)
                },
                events = kept,
                replacedTriggers = replaced.mapTo(LinkedHashSet()) { it.trigger },
                parentChoices = actorTypes.map { it.name }.filter { it != definition.name && it !in descendants },
                children = actorTypes.filter { it.parent == definition.name }.map { it.name }.sorted(),
                appearance = family.parentOf(definition.name)?.let { family.appearanceOf(it, byName::get) } ?: ActorAppearance(),
            )
        }
    }
}

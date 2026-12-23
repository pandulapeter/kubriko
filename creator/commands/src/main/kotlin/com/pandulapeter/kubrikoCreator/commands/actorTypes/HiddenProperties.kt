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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * A Property of [type], at [index] among its own, that something of its family would hide.
 */
internal data class HiddenProperty(
    val type: ActorTypeDefinition,
    val index: Int,
    val rejection: Rejection,
)

/**
 * Why a new Property of [typeName] can't be called [name]: something in the Events of its family would hide it
 * ([NamesHidingProperties]).
 */
internal fun CommandContext.validatePropertyNotHidden(typeName: String, name: String): Rejection? {
    val family = model.family
    val members = if (requireType(typeName) is ActorTypeDefinition) family.familyOf(family.rootOf(typeName)) else listOf(typeName)
    return NamesHidingProperties(members.map(::requireType), model.receivableEvents).validate(name)
}

/**
 * The Properties in the family [root] is the topmost type of that a type neither having nor inheriting them hides, which its
 * own Events don't tell. One a type declares again is said of the type it comes from alone.
 */
internal fun hiddenPropertiesOf(family: ActorTypeFamily, root: String, receivableEvents: List<CustomEventDefinition>): Sequence<HiddenProperty> {
    val members = family.familyOf(root).mapNotNull(family::definitionOf)
    if (members.size < 2) return emptySequence()
    val hiding = NamesHidingProperties(members, receivableEvents)
    return members.asSequence().filter { it.properties.isNotEmpty() }.flatMap { type ->
        val heirs = family.familyOf(type.name).toSet()
        val inherited = family.ancestorsOf(type.name).flatMap { name -> family.definitionOf(name)?.properties.orEmpty().map { it.name.lowercase() } }.toSet()
        type.properties.mapIndexedNotNull { index, property ->
            if (property.name.lowercase() in inherited) null else hiding.validate(property.name, exceptIn = heirs)?.let { HiddenProperty(type, index, it) }
        }
    }
}

/**
 * Why the family of [typeName] can't become as [changed], some of its types, would leave it: a Property would be hidden in it
 * ([hiddenPropertiesOf]) that isn't already.
 */
internal fun CommandContext.validateNothingHiddenBy(changed: List<ActorTypeDefinition>, typeName: String): Rejection? {
    val family = ActorTypeFamily(actorTypesWith(changed))
    val root = family.rootOf(typeName)
    val hidden = hiddenPropertiesOf(family, root, model.receivableEvents).map { it.type.name to it.rejection }.toList()
    if (hidden.isEmpty()) return null
    val before = family.familyOf(root).map(model.family::rootOf).distinct().flatMap { rootBefore -> hiddenPropertiesOf(model.family, rootBefore, model.receivableEvents).map { it.type.name to it.rejection } }
    return hidden.firstOrNull { it !in before }?.second
}

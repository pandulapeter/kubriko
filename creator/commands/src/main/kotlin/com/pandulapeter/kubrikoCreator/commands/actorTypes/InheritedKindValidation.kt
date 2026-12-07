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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * Why the Actor type [actorType] can't have [property]: one of its ancestors or descendants has a Property of that name
 * of another kind. One of the same kind only gives it another initial value.
 */
internal fun CommandContext.validateInheritedKind(actorType: String, property: PropertyDefinition): Rejection? {
    validateAgainstKotlinParent(actorType, property)?.let { return it }
    val family = ActorTypeFamily(requireBlockTypes.actorTypes.value)
    val kind = PropertyKind.of(property)
    val parent = family.parentOf(actorType)
    val inherited = parent?.let { family.propertiesOf(it).firstOrNull { inherited -> inherited.name == property.name } }
    if (inherited != null && PropertyKind.of(inherited) != kind) return Rejection(CommandProblem.PARENT_PROPERTY_KIND, property.name, parent)
    return family.descendantsOf(actorType)
        .firstOrNull { descendant -> requireActorType(descendant).properties.any { it.name == property.name && PropertyKind.of(it) != kind } }
        ?.let { Rejection(CommandProblem.PROPERTY_KIND_IN_DESCENDANT, property.name, it) }
}

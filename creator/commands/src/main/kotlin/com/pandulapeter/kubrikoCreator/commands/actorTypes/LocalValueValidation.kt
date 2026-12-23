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
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.LocalValues
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames

/**
 * Why [event] of the type [scope] is about can't have its local values: one of a kind a local value can't be, one with a
 * number that isn't finite, one named as no Property may be, twice, like one of the custom Block's parameters, or like a
 * Property of the type (its family's too), which it would hide. One that starts as the one in its place in [previous], the
 * Event's local values before the change, may start as no number.
 */
internal fun validateLocalValues(event: EventDefinition, scope: BlockScope, previous: List<PropertyDefinition> = emptyList()): Rejection? = event.locals.indices.firstNotNullOfOrNull { index ->
    val local = event.locals[index]
    when {
        PropertyKind.of(local) !in LocalValues.KINDS -> Rejection(CommandProblem.LOCAL_KIND_NOT_ALLOWED)
        local is PropertyDefinition.Number && !local.initialValue.isFinite() && previous.getOrNull(index)?.let(local::startsAs) != true -> Rejection(CommandProblem.NUMBER_INVALID)
        (event.parameters + event.locals.take(index)).any { it.name.equals(local.name, ignoreCase = true) } -> Rejection(CommandProblem.LOCAL_TAKEN, local.name)
        scope.properties.any { it.name.equals(local.name, ignoreCase = true) } -> Rejection(CommandProblem.LOCAL_IS_PROPERTY, scope.typeName, local.name)
        else -> PropertyNaming.validateLocal(local.name, emptyList(), scope.kind)?.let(::Rejection)
    }
}

/**
 * Why a parameter of [target] can't be called [name]: one of its declarations has a local value of that name, which would
 * hide the parameter in its Blocks.
 */
internal fun CommandContext.validateParameterAgainstLocals(target: CustomBlockTarget, name: String): Rejection? = target.declarers
    .firstOrNull { declarer -> requireType(declarer).customBlocks.any { it.name == target.name && it.locals.any { local -> local.name.equals(name, ignoreCase = true) } } }
    ?.let { Rejection(CommandProblem.LOCAL_TAKEN, name) }

/**
 * Why the Event at [eventIndex] of [typeName] has no local value called [name] to change.
 */
internal fun CommandContext.validateLocalValue(typeName: String, eventIndex: Int, name: String): Rejection? = validateEvent(typeName, eventIndex) ?: run {
    val names = requireType(typeName).events[eventIndex].locals.map { it.name }
    if (name in names) null else SimilarNames.rejection(LookupProblem.LOCAL_UNKNOWN, LookupProblem.LOCAL_UNKNOWN_SIMILAR, name, names, eventIndex.toString(), name)
}

/**
 * Why the Event at [eventIndex] of [typeName] can't have [locals] as its local values ([validateLocalValues]), checking
 * the names against every Property of the type's family, which a local value would hide in an Event it inherits too.
 */
internal fun CommandContext.validateLocalValuesOf(typeName: String, eventIndex: Int, locals: List<PropertyDefinition>): Rejection? {
    val definition = requireType(typeName)
    val event = definition.events[eventIndex]
    return validateLocalValuesIn(definition, event.copy(locals = locals), previous = event.locals)
}

/**
 * Why [event], one of [definition]'s or one to be, can't have its local values, as [validateLocalValuesOf] says; [previous]
 * are those it had before the change.
 */
internal fun CommandContext.validateLocalValuesIn(definition: BlockTypeDefinition, event: EventDefinition, previous: List<PropertyDefinition> = emptyList()): Rejection? {
    val family = model.family
    val members = if (definition is ActorTypeDefinition) family.familyOf(family.rootOf(definition.name)) else listOf(definition.name)
    val properties = members.flatMap { requireType(it).properties }
    return validateLocalValues(event, scopeOf(definition).copy(properties = properties), previous)
}

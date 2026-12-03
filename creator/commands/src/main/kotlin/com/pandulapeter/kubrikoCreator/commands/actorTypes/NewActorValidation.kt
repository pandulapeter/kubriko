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

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.fixedName
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * Why [block] can't give the Actor it adds the values it does: its type isn't named, so nothing tells what Properties it has,
 * or a value is for a Property it doesn't have, of another kind, or given twice.
 */
internal fun validateNewActorValues(block: BlockDefinition.AddActor, scope: BlockScope): Rejection? {
    if (block.arguments.isEmpty()) return null
    val actorType = block.actorType.fixedName ?: return Rejection(CommandProblem.NEW_ACTOR_VALUES_WITHOUT_TYPE)
    return validateArguments(
        arguments = block.arguments,
        parameters = scope.propertiesOfNew(block),
        owner = actorType,
        missing = LookupProblem.ACTOR_PROPERTY_MISSING,
        missingSimilar = LookupProblem.ACTOR_PROPERTY_MISSING_SIMILAR,
        ofOtherKind = CommandProblem.NEW_ACTOR_VALUE_OF_OTHER_KIND,
        repeated = CommandProblem.NEW_ACTOR_VALUE_REPEATED,
    )
}

/**
 * [this] Block as it is judged when it replaces [previous]: without the values both give Properties the new Actor no longer has
 * (its type's parent changed, for one), so that each can be taken from it one at a time, and the rest of the Block be edited.
 */
internal fun BlockDefinition.withoutLostNewActorValues(previous: BlockDefinition, scope: BlockScope): BlockDefinition {
    if (this !is BlockDefinition.AddActor || previous !is BlockDefinition.AddActor || actorType != previous.actorType) return this
    val properties = scope.propertiesOfNew(this)
    return copy(arguments = arguments.filter { argument -> argument !in previous.arguments || properties.any { it.name == argument.parameter && PropertyKind.of(it) == argument.kind } })
}

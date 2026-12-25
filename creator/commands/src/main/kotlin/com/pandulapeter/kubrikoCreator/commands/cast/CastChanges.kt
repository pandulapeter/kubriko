/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.cast

import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.ReplaceDefinitions
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateActorType
import com.pandulapeter.kubrikoCreator.commands.scenes.validateNotOnlyParent

/**
 * The member of the cast called [name], which the command has validated to exist.
 */
internal fun CommandContext.requireCastMember(name: String): CastMemberDefinition = checkNotNull(model.castMember(name))

/**
 * Why there is no member of the cast called [name] to change.
 */
internal fun CommandContext.validateCastMember(name: String): Rejection? = when {
    blockTypes == null -> Rejection(CommandProblem.NO_ACTOR_TYPES)
    model.castMember(name) == null -> SimilarNames.rejection(LookupProblem.CAST_MEMBER_UNKNOWN, LookupProblem.CAST_MEMBER_UNKNOWN_SIMILAR, name, model.cast.map { it.name }, name)
    else -> null
}

/**
 * Why no member of the cast can be of the Actor type [name].
 */
internal fun CommandContext.validateTypeOfCastMember(name: String): Rejection? = validateActorType(name) ?: validateNotOnlyParent(checkNotNull(model.actorType(name)))

/**
 * What puts [member] in place of the one called [replacedName] (itself, unless it is renamed).
 */
internal fun replacingCastMember(member: CastMemberDefinition, replacedName: String = member.name): Invocation<*> = Invocation(
    ReplaceDefinitions,
    ReplaceDefinitions.Input(
        put = DefinitionSets.EMPTY.with(DefinitionKinds.CAST, listOf(member)),
        delete = mapOf(DefinitionKinds.CAST to listOf(replacedName).filter { it != member.name }),
    ),
)

internal suspend fun CommandContext.changeCastMember(member: CastMemberDefinition): Applied =
    replacingCastMember(member).apply(this).also { check(requireBlockTypes.model.value.castMember(member.name) != null) }

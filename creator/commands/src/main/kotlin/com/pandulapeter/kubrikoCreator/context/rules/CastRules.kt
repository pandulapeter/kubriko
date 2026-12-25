/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context.rules

import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateProperty
import com.pandulapeter.kubrikoCreator.commands.scenes.validateNotOnlyParent
import com.pandulapeter.kubrikoCreator.commands.scenes.validatePropertyName

/**
 * What the members of the cast are: Actors of a type that can have some, with values its Properties take. A portrait that is
 * gone is the health checks' to find.
 */
internal object CastRules : ProjectRule {
    override fun brokenIn(project: RuleProject): Sequence<Broken> = project.model.cast.asSequence().flatMap { member ->
        val path = DefinitionKinds.CAST.pathOf(member.name)
        val typeProblem = if (member.actorType.isEmpty()) Rejection(CommandProblem.CAST_MEMBER_WITHOUT_TYPE, member.name) else project.model.validateActorType(member.actorType) ?: validateNotOnlyParent(checkNotNull(project.model.actorType(member.actorType)))
        if (typeProblem != null) sequenceOf(Broken(path, " actorType", typeProblem)) else brokenValues(project, member, path)
    }

    private fun brokenValues(project: RuleProject, member: CastMemberDefinition, path: String): Sequence<Broken> {
        val properties = project.model.family.propertiesOf(member.actorType)
        val seen = HashSet<String>()
        return member.values.asSequence().mapIndexedNotNull { index, value ->
            val rejection = validatePropertyName(value.name, properties, member.actorType)
                ?: Rejection(CommandProblem.PROPERTY_VALUE_INVALID, value.name).takeIf { properties.first { it.name == value.name }::class != value::class || !seen.add(value.name) }
                ?: validateProperty(value, emptyList(), BlockTypeKind.ACTOR, project.model.actorNames, project.model.managerTypes.map { it.name }, audioFiles = project.surroundings.audioFiles)
            rejection?.let { Broken(path, " values[$index]", it) }
        }
    }
}

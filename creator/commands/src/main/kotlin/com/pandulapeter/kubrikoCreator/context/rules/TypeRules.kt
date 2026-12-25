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

import com.pandulapeter.kubrikoCreator.actors.ActorAppearance
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.isStandIn
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateKotlinProperties
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateNewParent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateSize
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateSpriteAmong
import com.pandulapeter.kubrikoCreator.commands.project.validateDescription

/**
 * What a type is: how big its Actors are, what it inherits from, what they are drawn as, and what it is for.
 */
internal object TypeRules : ProjectRule {
    override fun brokenIn(project: RuleProject): Sequence<Broken> = project.types.asSequence().flatMap { type ->
        val actorType = (type as? ActorTypeDefinition)?.takeUnless { it.isStandIn }
        listOfNotNull(
            actorType?.let { project.broken(it, "", validateSize(it.width ?: ActorAppearance().width, it.height ?: ActorAppearance().height)) },
            type.parent?.let { parent ->
                val rejection = project.model.validateNewParent(type.name, parent, listOf(type), project.sharedNames) ?: project.model.validateKotlinProperties(type)
                project.broken(type, " parent", rejection)
            },
            actorType?.sprite?.ifEmpty { null }?.let { project.broken(type, " sprite", validateSpriteAmong(it, project.surroundings.sprites)) },
            type.description?.let { project.broken(type, " description", validateDescription(it)) },
        )
    }
}

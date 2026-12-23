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

import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateProperty

/**
 * What the Properties of a type are called, and what they start as.
 */
internal object PropertyRules : ProjectRule {
    override fun brokenIn(project: RuleProject): Sequence<Broken> {
        val actorTypeNames = project.model.actorTypes.map { it.name }
        val managerTypeNames = project.model.types.filterIsInstance<ManagerTypeDefinition>().map { it.name }
        val audioFiles = project.surroundings.audioFiles
        return project.types.asSequence().flatMap { type ->
            type.properties.mapIndexedNotNull { index, property ->
                val rejection = validateProperty(property, type.properties.take(index), type.kind, actorTypeNames, managerTypeNames, audioFiles = audioFiles)
                project.broken(type, " properties[$index]", rejection)
            }
        }
    }
}

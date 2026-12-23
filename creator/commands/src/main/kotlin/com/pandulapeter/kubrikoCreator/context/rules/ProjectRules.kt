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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.commands.CommandContext

/**
 * Every rule about a project's content, in the order a command says them.
 */
internal object ProjectRules {
    private val ofTypes: List<ProjectRule> = listOf(TypeRules, PropertyRules, EventRules, FamilyRules, InteractorRules, TextRules, StateRules)
    private val all: List<ProjectRule> = ofTypes + CustomEventRules + SceneRules

    /**
     * What [project] breaks, worked out as it is asked for.
     */
    fun brokenIn(project: RuleProject): Sequence<Broken> = brokenIn(project, all)

    /**
     * What the new type [definition] would break in the project of [context]: every rule about it, and in its family what isn't
     * broken without it.
     */
    fun brokenBy(definition: BlockTypeDefinition, context: CommandContext): Sequence<Broken> {
        val before = context.model
        val surroundings = ProjectSurroundings(context)
        val model = before.withType(definition)
        val path = DefinitionPaths.definitionPath(definition)
        val brokenAlready by lazy {
            val relatives = if (definition is ActorTypeDefinition) model.family.run { familyOf(rootOf(definition.name)) }.mapNotNull(before.family::definitionOf) else emptyList()
            brokenIn(RuleProject(before, surroundings, relatives), ofTypes).toSet()
        }
        return brokenIn(RuleProject(model, surroundings, listOf(definition)), ofTypes).filter { it.path == path || it !in brokenAlready }
    }

    private fun brokenIn(project: RuleProject, rules: List<ProjectRule>) = rules.asSequence().flatMap { it.brokenIn(project) }
}

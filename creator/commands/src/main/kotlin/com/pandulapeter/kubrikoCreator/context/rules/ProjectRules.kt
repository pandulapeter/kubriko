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
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.commands.CommandContext

/**
 * Every rule about a project's content, in the order a command says them.
 */
internal object ProjectRules {
    private val ofTypes: List<ProjectRule> = listOf(TypeRules, PropertyRules, EventRules, FamilyRules, InteractorRules, TextRules, StateRules)
    private val all: List<ProjectRule> = ofTypes + CustomEventRules + CastRules + SceneRules

    /**
     * What [project] breaks, worked out as it is asked for.
     */
    fun brokenIn(project: RuleProject): Sequence<Broken> = brokenIn(project, all)

    /**
     * What the new type [definition] would break in the project of [context]: every rule about it, and in its family what isn't
     * broken without it.
     */
    fun brokenBy(definition: BlockTypeDefinition, context: CommandContext): List<Broken> = brokenBy(definition, context.model.withType(definition), context, ofTypes)

    /**
     * What the family of [typeName] would no longer agree on in the project of [context] with [changed], some of its Actor
     * types, as a change leaves them: only what the change brings, never what is broken already.
     */
    fun brokenInFamilyBy(changed: List<ActorTypeDefinition>, typeName: String, context: CommandContext): List<Broken> {
        val changedByName = changed.associateBy { it.name }
        val after = context.model.run { withTypes(types.map { changedByName[it.name] ?: it }) }
        return after.actorType(typeName)?.let { brokenBy(it, after, context, listOf(FamilyRules)) }.orEmpty()
    }

    /**
     * What the types of the project of [context] would name in vain with [member] in place of the one of its name in the cast.
     */
    fun brokenByMember(member: CastMemberDefinition, context: CommandContext): List<Broken> {
        val before = context.model
        val after = before.copy(definitions = before.definitions.with(DefinitionKinds.CAST, before.cast.map { if (it.name == member.name) member else it }))
        val surroundings = ProjectSurroundings(context)
        return brokenIn(RuleProject(after, surroundings), ofTypes).toList().broughtTo(brokenIn(RuleProject(before, surroundings), ofTypes).toList())
    }

    /**
     * What [rules] find about [type] in the project as [after], and not already about its family in the project of [context].
     */
    private fun brokenBy(type: BlockTypeDefinition, after: ProjectModel, context: CommandContext, rules: List<ProjectRule>): List<Broken> {
        val surroundings = ProjectSurroundings(context)
        val broken = brokenIn(RuleProject(after, surroundings, listOf(type)), rules).toList()
        if (broken.isEmpty()) return broken
        val before = context.model
        val relatives = if (type is ActorTypeDefinition) after.family.run { familyOf(rootOf(type.name)) }.mapNotNull(before::actorType) else emptyList()
        return broken.broughtTo(brokenIn(RuleProject(before, surroundings, relatives), rules).toList())
    }

    private fun brokenIn(project: RuleProject, rules: List<ProjectRule>) = rules.asSequence().flatMap { it.brokenIn(project) }
}

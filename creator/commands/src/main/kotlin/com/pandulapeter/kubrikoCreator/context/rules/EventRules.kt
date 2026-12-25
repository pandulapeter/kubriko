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
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.Storylines
import com.pandulapeter.kubrikoCreator.actors.isStandIn
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateCustomBlockDetails
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateEachBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateOneRoutinePerState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateProperty
import com.pandulapeter.kubrikoCreator.commands.conversations.validateFitting
import com.pandulapeter.kubrikoCreator.commands.storylines.validateStartingFacts

/**
 * What the Events of a type react to, and what each of their Blocks does: an Event's own findings, then those of its Blocks.
 */
internal object EventRules : ProjectRule {
    override fun brokenIn(project: RuleProject): Sequence<Broken> = project.types.asSequence().flatMap { type ->
        val scope = project.scopeOf(type)
        // An Actor type calls the shared custom Blocks as its own, so it may not declare one of their names.
        val takenNames = if (type is ActorTypeDefinition && !type.isStandIn) project.sharedNames else emptyList()
        type.events.indices.asSequence().flatMap { index -> brokenIn(project, type, index, scope, takenNames) }
    }

    private fun brokenIn(project: RuleProject, type: BlockTypeDefinition, index: Int, scope: BlockScope, takenNames: List<String>): List<Broken> {
        val event = type.events[index]
        val isStandIn = type.isStandIn
        val place = if (isStandIn) "/${event.name}.json" else " events[$index]"
        val otherNames = type.events.filterIndexed { otherIndex, other -> otherIndex != index && other.type == event.type }.mapNotNull { it.name } + takenNames +
            if (event.type == EventType.BEAT) Storylines.beatNamesOf(project.types.filter { it.name != type.name }) else emptyList()
        val rejection = validateEvent(event.copy(blocks = emptyList()), scope, otherNames) ?: validateOneRoutinePerState(event, type.events.take(index), type.name)
        val details = when {
            !event.type.isCustomBlock -> validateFitting(type.name, listOf(event.type))
            isStandIn && event.kotlinBody -> Rejection(CommandProblem.PROJECT_BLOCK_KOTLIN_BODY)
            else -> validateCustomBlockDetails(event)
        } ?: validateStartingFacts(event, type) { fact ->
            validateProperty(fact, emptyList(), type.kind, project.model.actorNames, project.model.managerTypes.map { it.name }, audioFiles = project.surroundings.audioFiles)
        }
        return listOfNotNull(project.broken(type, place, rejection), project.broken(type, place, details)) + validateEachBlock(event, scope).mapIndexedNotNull { blockIndex, blockRejection ->
            project.broken(type, "$place${if (isStandIn) " " else "."}blocks[$blockIndex]", blockRejection)
        }
    }
}

/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.KotlinIdentifiers
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.actors.stateNames
import com.pandulapeter.kubrikoCreator.actors.without

/**
 * The usages of the state [subject] ([ProjectReferences.usagesOf]) in its family: the Events about it or limited to
 * it, removed with their Blocks, the Switch to Blocks naming it, the if Blocks checking it, which lose the check or,
 * with nothing else left to check, their section, and the Kotlin using its generated members
 * ([StateNaming.generatedNamesOf], and the functions of the Events limited to it), left as it is.
 */
internal fun stateUsagesOf(subject: RelationSubject.State, types: List<BlockTypeDefinition>, family: ActorTypeFamily): List<Usage> = buildList {
    val state = stateOf(subject, types, family)
    val members = family.familyOf(state.owner).toSet()
    val generatedNames = StateNaming.generatedNamesOf(subject.name).toSet()
    types.filter { it is ActorTypeDefinition && it.name in members }.forEach { type ->
        type.events.forEachIndexed { eventIndex, event ->
            if (event.trigger.state == subject.name) {
                add(Usage(UsagePlace.InModel(RelationPlace.Type(type.name, eventIndex)), RelationKind.USES_STATE, state, UsageEffect.EVENT_REMOVED))
                return@forEachIndexed
            }
            event.blocks.forEachIndexed { blockIndex, block ->
                val place = UsagePlace.InModel(RelationPlace.Type(type.name, eventIndex, blockIndex))
                when {
                    block is BlockDefinition.SwitchState && block.state == subject.name -> add(Usage(place, RelationKind.USES_STATE, state, UsageEffect.BLOCK_REMOVED))
                    block is BlockDefinition.If && subject.name in block.stateNames -> if (block.condition.withoutState(subject.name) == null) {
                        add(Usage(place, RelationKind.USES_STATE, state, UsageEffect.SECTION_REMOVED, blocksInside = BlockNesting.sectionOf(event.blocks, blockIndex).count() - 1))
                    } else {
                        add(Usage(place, RelationKind.USES_STATE, state, UsageEffect.CONDITION_DROPPED))
                    }
                    block is BlockDefinition.Kotlin && KotlinIdentifiers.find(block.code).any { (it.name in generatedNames || StateNaming.isLimitedFunctionOf(it.name, subject.name)) && (it.receiver == null || it.receiver == "this") } ->
                        add(Usage(place, RelationKind.NAMES_IN_KOTLIN, state, UsageEffect.KOTLIN_TO_CHANGE))
                }
            }
        }
    }
}

/**
 * The state [subject] as one subject whichever type of its family it was asked about through.
 */
internal fun stateOf(subject: RelationSubject.State, types: List<BlockTypeDefinition>, family: ActorTypeFamily) =
    if (types.firstOrNull { it.name == subject.owner } is ActorTypeDefinition) subject.copy(owner = family.rootOf(subject.owner)) else subject

/**
 * [this] condition without its checks of the state [name], or null once nothing else is left to check.
 */
internal fun ConditionDefinition.withoutState(name: String) = without { it is ConditionDefinition.InState && it.state == name }

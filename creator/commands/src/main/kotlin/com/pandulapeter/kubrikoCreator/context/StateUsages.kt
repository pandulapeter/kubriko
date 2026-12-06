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
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.KotlinIdentifiers
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.actors.checkedCondition
import com.pandulapeter.kubrikoCreator.actors.extentOf
import com.pandulapeter.kubrikoCreator.actors.without

/**
 * The usages of the state [subject] ([ProjectReferences.usagesOf]): in its family, the Events about it or limited to it,
 * removed with their Blocks, the Switch to Blocks naming it, and the Kotlin using its generated members
 * ([StateNaming.generatedNamesOf], and the functions of the Events limited to it), left as it is, and in every type the if
 * Blocks checking it, on the other Actor too, which lose the check or, with nothing else left to check, their section.
 */
internal fun stateUsagesOf(subject: RelationSubject.State, types: List<BlockTypeDefinition>, family: ActorTypeFamily): List<Usage> = buildList {
    val state = stateOf(subject, types, family)
    val members = family.familyOf(state.owner).toSet()
    val generatedNames = StateNaming.generatedNamesOf(subject.name).toSet()
    types.forEach { type ->
        val isMember = type is ActorTypeDefinition && type.name in members
        type.events.forEachIndexed { eventIndex, event ->
            if (isMember && event.trigger.state == subject.name) {
                add(Usage(UsagePlace.InModel(RelationPlace.Type(type.name, eventIndex)), RelationKind.USES_STATE, state, UsageEffect.EVENT_REMOVED))
                return@forEachIndexed
            }
            event.blocks.forEachIndexed { blockIndex, block ->
                val place = UsagePlace.InModel(RelationPlace.Type(type.name, eventIndex, blockIndex))
                val checked = block.checkedCondition
                val left = checked?.withoutState(subject.name, type.name, members)
                when {
                    isMember && block is BlockDefinition.SwitchState && block.state == subject.name -> add(Usage(place, RelationKind.USES_STATE, state, UsageEffect.BLOCK_REMOVED))
                    checked != null && left != checked -> if (left == null) {
                        add(Usage(place, RelationKind.USES_STATE, state, UsageEffect.SECTION_REMOVED, blocksInside = extentOf(event.blocks, blockIndex).count() - 1))
                    } else {
                        add(Usage(place, RelationKind.USES_STATE, state, UsageEffect.CONDITION_DROPPED))
                    }
                    isMember && block is BlockDefinition.Kotlin &&
                        KotlinIdentifiers.find(block.code).any { (it.name in generatedNames || StateNaming.isLimitedFunctionOf(it.name, subject.name)) && (it.receiver == null || it.receiver == "this") } ->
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
 * [this] condition of the type [typeName] without its checks of the state [name] of the family of [members], on itself or on
 * the other Actor, or null once nothing else is left to check.
 */
internal fun ConditionDefinition.withoutState(name: String, typeName: String, members: Set<String>) =
    without { it is ConditionDefinition.InState && it.state == name && (it.actorType ?: typeName) in members }

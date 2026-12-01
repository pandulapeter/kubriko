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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.KotlinIdentifiers
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.customBlockCallersOf
import com.pandulapeter.kubrikoCreator.actors.customBlockDeclarersOf

/**
 * The usages of the custom Block [subject] ([ProjectReferences.usagesOf]) besides its calls, which [ProjectRelations]
 * finds: the customBlock Events declaring it (its owner's and, in an Actor type's family, those replacing it), removed with
 * their Blocks, and the Kotlin calling its function, left as it is: in the types calling it as their own, or, for a
 * Manager type's, anywhere through the Manager's field.
 */
internal fun customBlockUsagesOf(subject: RelationSubject.CustomBlock, types: List<BlockTypeDefinition>, family: ActorTypeFamily): List<Usage> = buildList {
    val declarers = customBlockDeclarersOf(subject.owner, subject.name, types, family).toSet()
    val callers = customBlockCallersOf(subject.owner, types, family).toSet()
    val isManagerType = types.firstOrNull { it.name == subject.owner } is ManagerTypeDefinition
    val managerField = BlockScope.managerFieldOf(subject.owner)
    fun isCalling(typeName: String, code: String) = KotlinIdentifiers.find(code).any { occurrence ->
        occurrence.name == subject.name && KotlinIdentifiers.isCall(code, occurrence) && when (occurrence.receiver) {
            null, "this" -> typeName in callers
            else -> isManagerType && occurrence.receiver == managerField
        }
    }
    types.forEach { type ->
        type.events.forEachIndexed { eventIndex, event ->
            if (type.name in declarers && event.type.isCustomBlock && event.name == subject.name) {
                add(Usage(UsagePlace.InModel(RelationPlace.Type(type.name, eventIndex)), RelationKind.DECLARES, subject, UsageEffect.EVENT_REMOVED))
                return@forEachIndexed
            }
            event.blocks.forEachIndexed { blockIndex, block ->
                if (block is BlockDefinition.Kotlin && isCalling(type.name, block.code)) {
                    add(Usage(UsagePlace.InModel(RelationPlace.Type(type.name, eventIndex, blockIndex)), RelationKind.NAMES_IN_KOTLIN, subject, UsageEffect.KOTLIN_TO_CHANGE))
                }
            }
        }
        if ((type as? ManagerTypeDefinition)?.kotlinUi?.let { isCalling(type.name, it) } == true) {
            add(Usage(UsagePlace.InModel(RelationPlace.KotlinUi(type.name)), RelationKind.NAMES_IN_KOTLIN, subject, UsageEffect.KOTLIN_TO_CHANGE))
        }
    }
}

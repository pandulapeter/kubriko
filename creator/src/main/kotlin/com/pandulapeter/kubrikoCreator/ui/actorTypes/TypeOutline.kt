/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.routineNames
import com.pandulapeter.kubrikoCreator.actors.timerNames

/**
 * What a type's scope and family depend on.
 *
 * @param definition The type without what neither reads: what it looks like, what it shows, and its Blocks. Of its Events it
 *   has its custom Blocks, with only what makes them take time, the groups of rules it has, each without the rules, and the
 *   names of its beats, in their order. It leaves parts out rather than naming those it keeps, so that a new part of a type is
 *   followed from the start.
 */
internal data class TypeOutline(
    val definition: BlockTypeDefinition,
    val timerNames: List<String>,
    val routineNames: List<String>,
) {
    companion object {
        fun of(definition: BlockTypeDefinition) = TypeOutline(
            definition = definition.withDescription(null).withFolder("").withEvents(definition.events.mapNotNull { it.outlineIn(definition.kind) }.distinct()).let { outline ->
                when (outline) {
                    is ActorTypeDefinition -> outline.copy(shape = null, sprite = null, color = null, tintsSprite = null, width = null, height = null)
                    is ManagerTypeDefinition -> outline.copy(texts = emptyList(), kotlinUi = null, composable = null)
                }
            },
            timerNames = definition.timerNames,
            routineNames = definition.routineNames,
        )

        private fun EventDefinition.outlineIn(kind: BlockTypeKind): EventDefinition? = when {
            type.isCustomBlock -> copy(locals = emptyList(), blocks = blocks.mapNotNull { it.timeOutlineIn(kind) }.distinct())
            type == EventType.DECIDE_STATE -> EventDefinition(type = type, group = group)
            type == EventType.BEAT -> EventDefinition(type = type, name = name)
            else -> null
        }

        /**
         * What tells whether this Block takes time: that it does, or which custom Block it calls.
         */
        private fun BlockDefinition.timeOutlineIn(kind: BlockTypeKind): BlockDefinition? = when {
            this is BlockDefinition.CallBlock -> BlockDefinition.CallBlock(block, manager = manager)
            this is TimeBlock && (this !is MovingBlock || kind == BlockTypeKind.ACTOR) -> TimeBlock.Wait()
            else -> null
        }
    }
}

/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockCalls
import com.pandulapeter.kubrikoCreator.actors.CustomEventGraph
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.commands.CommandContext

/**
 * What the Blocks of each type of the project can refer to while it is as it was when this was made, or as [types] say it
 * would be, with what the scopes share worked out once: with many types that costs far more than a scope.
 */
internal class BlockScopes(context: CommandContext, private val types: List<BlockTypeDefinition> = context.requireBlockTypes.types.value) {
    private val sceneNames = context.scenes.names()
    private val audioFiles = context.audioFiles()
    private val projectBlocks = context.requireBlockTypes.projectBlocks.value
    private val customEvents = context.requireBlockTypes.customEvents.value
    private val words = context.requireBlockTypes.words.value
    private val typesWithProject = types + ProjectCustomBlocks.standIn(projectBlocks)

    val family = ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>())
    private val customBlockCalls = CustomBlockCalls(typesWithProject, family)
    private val customEventGraph = CustomEventGraph(typesWithProject, customBlockCalls)

    fun of(definition: BlockTypeDefinition): BlockScope =
        BlockScope.of(definition, types, sceneNames, audioFiles, family, projectBlocks, customEvents, words, customBlockCalls, customEventGraph)
}

/**
 * What the Blocks of [definition] can refer to; [BlockScopes] makes many.
 */
internal fun CommandContext.scopeOf(definition: BlockTypeDefinition, types: List<BlockTypeDefinition> = requireBlockTypes.types.value) = BlockScopes(this, types).of(definition)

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
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.actors.StandIn
import com.pandulapeter.kubrikoCreator.actors.isStandIn
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.sharedCustomBlockNames
import com.pandulapeter.kubrikoCreator.commands.customEvents.scopeOfParameters

/**
 * The project the rules read, as it is or as a change would leave it. It can be read on any thread once its
 * [surroundings] are taken ([ProjectSurroundings.taken]).
 *
 * @param types Those of [model]'s types the rules are about, the stand-ins ([StandIn]) among them when it is any of theirs.
 */
internal class RuleProject(
    val model: ProjectModel,
    val surroundings: ProjectSurroundings,
    val types: List<BlockTypeDefinition> = model.typesWithStandIns,
) {
    /**
     * The names only the shared custom Blocks may have ([sharedCustomBlockNames]).
     */
    val sharedNames: List<String> by lazy { sharedCustomBlockNames(model, surroundings.unreadableFiles) }

    /**
     * The Actor types among [types], without the stand-in of the shared custom Blocks, which holds only those.
     */
    val actorTypes: List<ActorTypeDefinition> = types.filterIsInstance<ActorTypeDefinition>().filterNot { it.isStandIn }

    /**
     * The topmost type of each family the [actorTypes] are in, for the rules a family has to keep together.
     */
    val familyRoots: List<String> by lazy { actorTypes.map { model.family.rootOf(it.name) }.distinct() }

    fun scopeOf(type: BlockTypeDefinition): BlockScope = model.scopeOf(type, surroundings.sceneNames, surroundings.audioFiles)

    /**
     * What the parameters of the custom Event [event] can start as.
     */
    fun scopeOfCustomEvent(event: String): BlockScope = scopeOfParameters(event, model.actorNames, surroundings.sceneNames, surroundings.audioFiles)

    /**
     * That [type] breaks a rule at [place] of its file, or nothing if [rejection] is null.
     */
    fun broken(type: BlockTypeDefinition, place: String, rejection: Rejection?): Broken? =
        rejection?.let { Broken(StandIn.called(type.name)?.kind?.directory ?: DefinitionPaths.definitionPath(type), place, it) }
}

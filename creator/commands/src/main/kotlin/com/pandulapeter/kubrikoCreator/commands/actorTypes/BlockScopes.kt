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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.commands.CommandContext

/**
 * What the Blocks of each type of [project] (the open one, as it was when this was made, unless given) can refer to, with the
 * Scenes and audio files looked up once.
 */
internal class BlockScopes(context: CommandContext, private val project: ProjectModel = context.model) {
    private val sceneNames = context.scenes.names()
    private val audioFiles = context.audioFiles()
    val family: ActorTypeFamily get() = project.family

    fun of(definition: BlockTypeDefinition): BlockScope = project.scopeOf(definition, sceneNames, audioFiles)
}

/**
 * What the Blocks of [definition] can refer to in [project]; [BlockScopes] makes many.
 */
internal fun CommandContext.scopeOf(definition: BlockTypeDefinition, project: ProjectModel = model) = project.scopeOf(definition, scenes.names(), audioFiles())

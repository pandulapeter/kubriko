/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.scenes.SceneStore
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import java.io.File

private const val SCENES_FOLDER = "/files/scenes/"

/**
 * What the file at [path], from the project's root, holds, as the commands that change it name it: a type, a custom
 * Event, a Scene, or a page, or the file itself.
 */
internal fun CommandContext.targetOfPath(path: String): CommandTarget {
    val name = File(path).nameWithoutExtension
    val definitionKind = DefinitionKinds.all.firstOrNull { it.holds(path) }
    return when {
        BlockTypeKind.entries.any { path.startsWith(DefinitionPaths.folderPath(it, "") + "/") } -> CommandTarget.BlockType(name)
        definitionKind != null -> targetOf(definitionKind, name)
        SCENES_FOLDER in path && path.endsWith(".json") -> CommandTarget.Scene(SceneStore.nameOf(File(project.rootDirectory, path)))
        else -> PageNaming.nameOf(path)?.let(CommandTarget::Page) ?: CommandTarget.File(path)
    }
}

/**
 * What the commands name the definition of [kind] called [name] as. The project custom Blocks are all one target, the type
 * standing in for them, and a kind without an answer here fails `DefinitionKindsTest`.
 */
internal fun targetOf(kind: DefinitionKind<*>, name: String): CommandTarget = when (kind) {
    DefinitionKinds.PROJECT_BLOCKS -> CommandTarget.BlockType(ProjectCustomBlocks.TYPE_NAME)
    DefinitionKinds.CUSTOM_EVENTS -> CommandTarget.CustomEvent(name)
    else -> error("No command target for a definition of the kind $kind.")
}

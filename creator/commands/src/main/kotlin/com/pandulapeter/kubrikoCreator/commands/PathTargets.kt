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
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.DefinitionKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.project.KubrikoBuildFiles
import com.pandulapeter.kubrikoCreator.scenes.SceneDescriptions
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
        isTypeDefinition(path) -> CommandTarget.BlockType(name)
        definitionKind != null -> targetOf(definitionKind, name)
        SCENES_FOLDER in path && path.endsWith(".json") -> CommandTarget.Scene(SceneStore.nameOf(File(project.rootDirectory, path)))
        else -> PageNaming.nameOf(path)?.let(CommandTarget::Page) ?: CommandTarget.File(path)
    }
}

private fun isTypeDefinition(path: String) = BlockTypeKind.entries.any { path.startsWith(DefinitionPaths.folderPath(it, "") + "/") }

/**
 * Whether Creator changes the file at [path] by itself only to follow what the others say: the build files, and the
 * definitions whose Blocks call renamed functions
 * ([FollowKotlinWords][com.pandulapeter.kubrikoCreator.commands.actorTypes.FollowKotlinWords]). It follows them again once
 * they are put back.
 */
internal fun CommandContext.isKeptInLine(path: String): Boolean = isSyncedBuildFile(path) || isTypeDefinition(path) || DefinitionKinds.all.any { it.holds(path) }

/**
 * Whether the file at [path] is one of those that [KubrikoBuildFiles] brings in line with the code.
 */
internal fun CommandContext.isSyncedBuildFile(path: String): Boolean =
    path in KubrikoBuildFiles.pathsIn(project.rootDirectory, blockTypes?.codeLocation?.sourceDirectory)

/**
 * Whether one of the files at [paths] holds [target], or is in the folder it names.
 */
internal fun CommandContext.isInAnyOf(target: CommandTarget, paths: Collection<String>): Boolean = when (val whole = target.withoutDetails()) {
    is CommandTarget.SceneDescription -> SceneDescriptions.FILE in paths
    is CommandTarget.File -> paths.any { it == whole.path || it.startsWith("${whole.path}/") }
    else -> paths.any { targetOfPath(it) == whole }
}

/**
 * Whether a turn's change to [target] is undone once the files at [putBack] are as before the turn and those at [left]
 * aren't. One naming none of them, such as a change to the whole project, is only if [isAllUndone], with nothing left.
 */
internal fun CommandContext.isUndone(target: CommandTarget?, putBack: Set<String>, left: Collection<String>, isAllUndone: Boolean): Boolean = when {
    target != null && isInAnyOf(target, left) -> false
    target != null && isInAnyOf(target, putBack) -> true
    else -> isAllUndone
}

/**
 * What the commands name the definition of [kind] called [name] as. The project custom Blocks are all one target, the type
 * standing in for them, as the conversations are, and a kind without an answer here fails `DefinitionKindsTest`.
 */
public fun targetOf(kind: DefinitionKind<*>, name: String): CommandTarget = when (kind) {
    DefinitionKinds.PROJECT_BLOCKS -> CommandTarget.BlockType(ProjectCustomBlocks.TYPE_NAME)
    DefinitionKinds.CUSTOM_EVENTS -> CommandTarget.CustomEvent(name)
    DefinitionKinds.CONVERSATIONS -> CommandTarget.BlockType(Conversations.TYPE_NAME)
    DefinitionKinds.CAST -> CommandTarget.CastMember(name)
    else -> error("No command target for a definition of the kind $kind.")
}

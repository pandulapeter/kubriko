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

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.NameTransform
import com.pandulapeter.kubrikoCreator.commands.project.SetProjectSettings
import com.pandulapeter.kubrikoCreator.commands.screenplay.RestoreMarkdown
import com.pandulapeter.kubrikoCreator.commands.screenplay.markdownTargetOf
import com.pandulapeter.kubrikoCreator.project.GradlePropertiesFile
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Everything that names something by another name, each as it is once it names it by the right one.
 *
 * @param definitions The project-wide definitions, but for the project custom Blocks, which are among [types].
 * @param scenes The whole text of each Scene, by its name.
 * @param markdown The whole text of each page and document, by its path from the project's root.
 * @param firstScene The Scene the game starts from, if that changes.
 * @param onDisk Finds the Scenes and pages, for something in memory, whose new name shows before anything is read from the
 *   disk, so that they are only looked for afterwards. Blocks.
 */
internal data class FollowedPlaces(
    val types: List<BlockTypeDefinition> = emptyList(),
    val definitions: DefinitionSets = DefinitionSets.EMPTY,
    val scenes: Map<String, String> = emptyMap(),
    val markdown: Map<String, String> = emptyMap(),
    val firstScene: String? = null,
    val onDisk: (() -> FollowedPlaces)? = null,
) {
    /**
     * What each of these is in.
     */
    val targets: Set<CommandTarget>
        get() = buildSet {
            types.mapTo(this) { CommandTarget.BlockType(it.name) }
            addAll(definitions.mapNames(::targetOf))
            scenes.keys.mapTo(this) { CommandTarget.Scene(it) }
            markdown.keys.mapTo(this, ::markdownTargetOf)
            if (firstScene != null) add(settings)
        }

    /**
     * These with the Scenes and pages [onDisk] finds.
     */
    suspend fun withOnDisk(ioDispatcher: CoroutineDispatcher): FollowedPlaces {
        val find = onDisk ?: return this
        val found = withContext(ioDispatcher) { find() }
        return copy(scenes = found.scenes, markdown = found.markdown, onDisk = null)
    }

    fun without(left: Set<CommandTarget>): FollowedPlaces = FollowedPlaces(
        types = types.filter { CommandTarget.BlockType(it.name) !in left },
        definitions = definitions.filter { kind, name -> targetOf(kind, name) !in left },
        scenes = scenes.filterKeys { CommandTarget.Scene(it) !in left },
        markdown = markdown.filterKeys { markdownTargetOf(it) !in left },
        firstScene = firstScene.takeIf { settings !in left },
    )

    /**
     * What makes each of these so.
     */
    fun asParts(): List<Invocation<*>> = replacing(types, definitions) + listOfNotNull(
        scenes.takeIf { it.isNotEmpty() }?.let { Invocation(ReplaceScenes, ReplaceScenes.Input(it)) },
        markdown.takeIf { it.isNotEmpty() }?.let { Invocation(RestoreMarkdown, RestoreMarkdown.Input(it)) },
        firstScene?.let { Invocation(SetProjectSettings, SetProjectSettings.Input(firstScene = it), isRestoring = true) },
    )

    private companion object {
        val settings = CommandTarget.File(GradlePropertiesFile.NAME)
    }
}

/**
 * The project's types, the shared custom Blocks among them, that [change] changes, as it makes them.
 */
internal fun CommandContext.typesChangedBy(change: (BlockTypeDefinition) -> BlockTypeDefinition): List<BlockTypeDefinition> =
    model.typesWithProjectBlocks.mapNotNull { type -> change(type).takeIf { it != type } }

/**
 * The project-wide definitions beside the types that naming what [renaming] says changes, as it makes them.
 */
internal fun CommandContext.definitionsChangedBy(renaming: NameTransform): DefinitionSets =
    model.definitionsBesideTypes.let { it.withNames(renaming) - it }

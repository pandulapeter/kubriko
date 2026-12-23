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

import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.actors.store.UnreadableBlockTypeFile
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.actorTypes.drawableSprites
import com.pandulapeter.kubrikoCreator.commands.resources.gameResourcePaths
import com.pandulapeter.kubrikoCreator.commands.scenes.pathOfScene
import com.pandulapeter.kubrikoCreator.scenes.SceneStore

/**
 * What the rules read of a project besides its types and what those share: each part is looked up once, when first asked for,
 * so a command judging one change on the main thread sees one moment and pays for what it reads alone. What is read on
 * another thread, where the project can change meanwhile, is all taken first ([taken]).
 */
internal class ProjectSurroundings(private val context: CommandContext) {
    private val lookups = ArrayList<Lazy<*>>()

    val sceneNames: List<String> by lookedUp { context.scenes.names() }
    val audioFiles: AudioFiles? by lookedUp { context.audioFiles() }

    /**
     * The sprites and the fonts there are, or null if they aren't known, so they aren't checked.
     */
    val sprites: List<String>? by lookedUp { context.drawableSprites() }
    val fonts: List<String>? by lookedUp { context.gameResourcePaths(ResourceKind.FONT) }

    /**
     * The files of definitions that couldn't be read, which no type tells of.
     */
    val unreadableFiles: List<UnreadableBlockTypeFile> by lookedUp { context.blockTypes?.unreadableFiles?.value.orEmpty() }

    /**
     * What the Scenes hold, which their store reads from files, so it is as they are when asked.
     */
    val scenes: SceneStore get() = context.scenes

    /**
     * Itself, with everything looked up now.
     */
    fun taken(): ProjectSurroundings = apply { lookups.forEach { it.value } }

    fun pathOfScene(name: String): String = context.pathOfScene(name)

    private fun <T> lookedUp(find: () -> T): Lazy<T> = lazy(find).also { lookups += it }
}

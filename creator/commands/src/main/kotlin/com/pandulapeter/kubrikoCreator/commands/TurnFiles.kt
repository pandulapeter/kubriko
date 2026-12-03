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

import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.context.mentionPathsOf
import com.pandulapeter.kubrikoCreator.project.FileCheckpoint
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming

/**
 * The paths of the files changes of [targets] made since [before] may have written. A change that names no file of its own
 * (a drawn sprite, a project setting) counts as every file Kubriko Creator wrote since then. Reads the disk.
 */
internal fun CommandContext.filesChangedBy(targets: Collection<CommandTarget>, before: FileCheckpoint): Set<String> = buildSet {
    addAll(mentionPathsOf(targets))
    targets.forEach { target ->
        when (target) {
            is CommandTarget.Page -> add(PageNaming.pathOf(target.name))
            is CommandTarget.Document -> add(target.path)
            is CommandTarget.File -> add(target.path)
            is CommandTarget.CustomEvent -> add(DefinitionPaths.customEventPath(target.name))
            is CommandTarget.BlockType -> if (target.name == ProjectCustomBlocks.TYPE_NAME) blockTypes?.projectBlocks?.value?.forEach { add(DefinitionPaths.projectBlockPath(it.name.orEmpty())) }
            CommandTarget.Project -> scenes.ownWrites.writtenSince(before.ownWritesGeneration).mapTo(this) { it.relativeTo(project.rootDirectory.absoluteFile).invariantSeparatorsPath }
            is CommandTarget.Scene, CommandTarget.VersionControl, CommandTarget.Game -> Unit
        }
    }
}

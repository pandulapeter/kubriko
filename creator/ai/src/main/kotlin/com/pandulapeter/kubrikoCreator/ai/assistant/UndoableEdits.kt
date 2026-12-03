/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ai.assistant

import com.agentclientprotocol.model.SessionUpdate
import com.agentclientprotocol.model.ToolCallContent
import com.agentclientprotocol.model.ToolKind
import com.pandulapeter.kubrikoCreator.project.ProjectTree
import java.io.File
import java.io.IOException

/**
 * Tells which of an agent's own changes need no question: edits and deletes of files a turn's Undo puts back, in the
 * project at [rootDirectory]. What decides how the project is built or how tools behave is asked about even so (build
 * scripts, and every hidden file but Kubriko Creator's), and so is a move, since it may name only where a file was.
 */
internal class UndoableEdits(rootDirectory: File) {
    private val root = rootDirectory.canonicalFile

    /**
     * Whether [toolCall] only makes such changes, going by every path it names. Blocks.
     */
    fun covers(toolCall: SessionUpdate.ToolCallUpdate): Boolean {
        if (toolCall.kind != ToolKind.EDIT && toolCall.kind != ToolKind.DELETE) return false
        val paths = toolCall.locations.orEmpty().map { it.path } + toolCall.content.orEmpty().filterIsInstance<ToolCallContent.Diff>().map { it.path }
        return paths.isNotEmpty() && paths.all(::isUndoable)
    }

    private fun isUndoable(path: String): Boolean {
        val file = try {
            // Follows links, so one in the project can't lead out of it.
            File(path).let { if (it.isAbsolute) it else File(root, path) }.canonicalFile
        } catch (_: IOException) {
            return false
        }
        if (file == root || !file.startsWith(root) || file.isDirectory) return false
        val names = file.relativeTo(root).invariantSeparatorsPath.lowercase().split('/')
        val folders = names.dropLast(1)
        val isCreatorFile = names.first() == CREATOR_FOLDER && names.getOrNull(1) != LOCAL_FOLDER
        return when {
            (if (isCreatorFile) names.drop(1) else names).any { it.startsWith('.') } -> false
            "src" !in folders && folders.any(ProjectTree::isLeftOut) -> false
            else -> !isBuildFile(names)
        }
    }

    private fun isBuildFile(names: List<String>) = names.first() in buildFolders ||
        names.last().let { name -> name.startsWith("gradlew") || buildSuffixes.any(name::endsWith) || name == "gradle.properties" || name == "local.properties" }

    private companion object {
        const val CREATOR_FOLDER = ".kubriko"
        const val LOCAL_FOLDER = "local"
        val buildFolders = setOf("gradle", "buildsrc")
        val buildSuffixes = listOf(".gradle", ".gradle.kts")
    }
}

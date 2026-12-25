/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.project.GameNotes
import com.pandulapeter.kubrikoCreator.project.ProjectTree
import java.io.File
import java.io.IOException

/**
 * The files that say how to work on what is in their folder and below it (`CLAUDE.md` and `AGENTS.md`), by their paths in the
 * project. The root's `AGENTS.md` isn't among them, since every conversation starts with it ([ConversationStart]), and neither
 * is one that only imports the other, or a second name of the same file. For an agent that reads every `CLAUDE.md` by itself,
 * only the `AGENTS.md` that none of them leads to is. Every call blocks.
 */
public object FolderRules {
    private const val CLAUDE_FILE_NAME = "CLAUDE.md"
    private const val IMPORT = "@${GameNotes.FILE_NAME}"
    private val fileNames = listOf(CLAUDE_FILE_NAME, GameNotes.FILE_NAME)
    private const val LISTED_LIMIT = 100

    /**
     * What an agent is told at the start of a conversation about the project in [root] of those it doesn't read by itself, or
     * null if there are none.
     *
     * @param readsClaudeFiles Whether it reads every `CLAUDE.md` by itself.
     */
    internal fun listed(root: File, readsClaudeFiles: Boolean = false): String? {
        val folders = ProjectTree.walk(root).filter { it.isFile && it.name in fileNames }.map { it.relativeTo(root).invariantSeparatorsPath.substringBeforeLast('/', "") }.toSortedSet()
        val paths = rulesIn(root, folders, readsClaudeFiles)
        if (paths.isEmpty()) return null
        val left = (paths.size - LISTED_LIMIT).takeIf { it > 0 }?.let { "\n($it more, in the folders below)" }.orEmpty()
        return "How to work on a folder and what is in it is in these files. Read each on the way from a file to the project's root before you change the file, " +
            "and keep them in step with what you change:\n" + paths.take(LISTED_LIMIT).joinToString("\n") + left
    }

    /**
     * Those on the way from each of [files] to [root], but for those among [files] themselves and [known], all paths from [root].
     */
    internal fun above(root: File, files: Collection<String>, known: Collection<String> = emptyList(), readsClaudeFiles: Boolean = false): List<String> {
        val folders = files.flatMapTo(sortedSetOf()) { file -> generateSequence(file.substringBeforeLast('/', "")) { folder -> folder.takeIf { it.isNotEmpty() }?.substringBeforeLast('/', "") } }
        val read = (files + known).mapNotNullTo(HashSet()) { canonicalOf(root, it) }
        return rulesIn(root, folders, readsClaudeFiles).filter { canonicalOf(root, it) !in read }
    }

    private fun rulesIn(root: File, folders: Collection<String>, readsClaudeFiles: Boolean): List<String> {
        val told = canonicalOf(root, GameNotes.FILE_NAME)
        return folders.flatMap { folder ->
            val claudeText = textOf(File(root, folder), CLAUDE_FILE_NAME)
            fileNames.filter { name ->
                val text = if (name == CLAUDE_FILE_NAME) claudeText else textOf(File(root, folder), name)
                !text.isNullOrEmpty() && text != IMPORT && !(readsClaudeFiles && (name == CLAUDE_FILE_NAME || claudeText?.contains(IMPORT) == true))
            }.map { if (folder.isEmpty()) it else "$folder/$it" }
        }.distinctBy { canonicalOf(root, it) ?: it }.filter { canonicalOf(root, it) != told }
    }

    private fun textOf(folder: File, name: String): String? = try {
        File(folder, name).takeIf { it.isFile }?.readText()?.trim()
    } catch (_: IOException) {
        null
    }

    private fun canonicalOf(root: File, path: String): File? = try {
        File(root, path).canonicalFile
    } catch (_: IOException) {
        null
    }
}

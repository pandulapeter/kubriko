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
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.commands.screenplay.newStyleMistakes
import com.pandulapeter.kubrikoCreator.context.ProjectMistake
import com.pandulapeter.kubrikoCreator.context.projectMistakes
import com.pandulapeter.kubrikoCreator.project.FileCheckpoint
import com.pandulapeter.kubrikoCreator.scenes.SceneStore
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * The turns of the assistant's conversations, each undone by putting the files it changed back, whichever way the agent
 * changed them. A turn is named by its conversation's tool address and the project's revision when it began.
 *
 * @param changes Held while files are kept or put back, so no change is made meanwhile.
 * @param forgetSteps Takes the undo steps a conversation made after a revision out of the history, once its turn is undone.
 */
public class AssistantTurns internal constructor(
    private val context: CommandContext,
    private val changeLog: ChangeLog,
    private val changes: Mutex,
    private val forgetSteps: (conversationId: String, sinceRevision: Int) -> Unit,
) {
    private val turns = HashMap<Pair<String, Int>, Turn>()

    private class Turn(val before: FileCheckpoint, val mistakes: List<ProjectMistake>?, var after: FileCheckpoint? = null)

    /**
     * Keeps the files as they are before a turn. If they can't be kept (a full disk), the turn goes on and can't be undone.
     */
    public suspend fun begin(conversationId: String, revision: Int) {
        val before = checkpoint() ?: return
        turns[conversationId to revision] = Turn(before, mistakes = mistakes())
    }

    /**
     * The mistakes in the project's files that weren't there when the turn began, each on a line, and where the pages the
     * turn changed newly break the screenplay's writing rules: the other pages are the user's own. A mistake whose place
     * changed (an Event was added above it, or its type was renamed) was there before.
     */
    public suspend fun newMistakes(conversationId: String, revision: Int): List<String> {
        val turn = turns[conversationId to revision] ?: return emptyList()
        return turn.newFileMistakes().map { it.toString() } + turn.newPageMistakes(conversationId, revision)
    }

    private suspend fun Turn.newFileMistakes(): List<ProjectMistake> {
        val known = mistakes ?: return emptyList()
        val now = mistakes() ?: return emptyList()
        val moved = (known - now.toSet()).toMutableList()
        return withContext(context.ioDispatcher) {
            (now - known.toSet()).filterNot { mistake ->
                val old = moved.firstOrNull { it.reason == mistake.reason && (it.path == mistake.path || isRenamed(it.path, mistake.path)) }
                old != null && moved.remove(old)
            }
        }
    }

    private fun Turn.isRenamed(oldPath: String, newPath: String) = newPath !in before && !File(context.project.rootDirectory, oldPath).exists()

    private suspend fun Turn.newPageMistakes(conversationId: String, revision: Int): List<String> {
        val now = checkpoint() ?: return emptyList()
        return withContext(context.ioDispatcher) {
            val changed = before.changesUntil(now)
            (changed.filter { PageNaming.nameOf(it) != null } - filesOthersChanged(conversationId, revision)).flatMap { path ->
                try {
                    val text = context.checkpoints.contentAt(now, path)?.decodeToString()
                    val old = text?.let { contentBefore(path, now, changed) }
                    if (old == null) emptyList() else context.newStyleMistakes(path, old, text)
                } catch (_: IOException) {
                    emptyList()
                }
            }
        }
    }

    /**
     * Keeps the files as the turn left them, and records what it changed without a command as changes of the conversation's.
     */
    public suspend fun end(conversationId: String, revision: Int) {
        val turn = turns[conversationId to revision] ?: return
        val after = checkpoint()
        turn.after = after
        val changed = after?.let(turn.before::changesUntil).orEmpty()
        if (changed.isEmpty()) {
            turns -= conversationId to revision
            return
        }
        val recorded = changeLog.since(revision).mapNotNull { it.target }
        val known = withContext(context.ioDispatcher) { context.filesChangedBy(recorded, turn.before) }
        val generated = context.blockTypes?.codeLocation?.directoryOf(GENERATED_PACKAGE)
        changed.filter { it !in known && (generated == null || !it.startsWith("$generated/")) }.map(::targetOf).distinct()
            .forEach { changeLog.record(EDIT_FILES, it, AiStepOrigin(conversationId), isByAi = true) }
    }

    /**
     * Puts the files the turn changed back as they were before it, except those changed since, and those someone else
     * changed through Kubriko Creator during it.
     *
     * @return How many files were left as they are.
     */
    public suspend fun undo(conversationId: String, revision: Int): Int {
        val turn = turns[conversationId to revision]
        val after = turn?.after ?: return 1
        val left = changes.withLock {
            context.blockTypes?.awaitWrites()
            withContext(context.ioDispatcher) { context.checkpoints.restore(turn.before, after, excluded = turn.filesOthersChanged(conversationId, revision)) }
                .also { context.reloadTypes() }
        }
        forgetSteps(conversationId, revision)
        turns -= conversationId to revision
        return left.size
    }

    /**
     * What the page [page] held before the turn, as undoing the turn brings it back: an empty text for a page the turn
     * created, and null for one that undoing it leaves as it is. A page the turn moved is followed back to where it was.
     */
    public suspend fun pageBefore(conversationId: String, revision: Int, page: String): String? {
        val turn = turns[conversationId to revision]
        val after = turn?.after ?: return null
        val path = PageNaming.pathOf(page)
        return withContext(context.ioDispatcher) {
            val changed = turn.before.changesUntil(after)
            if (path !in changed || path in turn.filesOthersChanged(conversationId, revision)) return@withContext null
            try {
                if (context.checkpoints.isAsAt(after, path)) turn.contentBefore(path, after, changed) else null
            } catch (_: IOException) {
                null
            }
        }
    }

    /**
     * What the page at [path], one of the files [changed] from before the turn to [after], held before it: an empty text if
     * the turn created it, and null if the turn only moved or deleted it.
     */
    private fun Turn.contentBefore(path: String, after: FileCheckpoint, changed: List<String>): String? {
        context.checkpoints.contentAt(before, path)?.let { return it.decodeToString() }
        val text = context.checkpoints.contentAt(after, path)?.decodeToString() ?: return null
        val removed = changed.filter { PageNaming.nameOf(it) != null && it !in after }.associateWith { context.checkpoints.contentAt(before, it)?.decodeToString().orEmpty() }
        return if (text in removed.values) null else removed.entries.singleOrNull { File(it.key).name == File(path).name }?.value.orEmpty()
    }

    private fun Turn.filesOthersChanged(conversationId: String, revision: Int) =
        context.filesChangedBy(changeLog.since(revision).filter { it.origin?.conversationId != conversationId }.mapNotNull { it.target }, before)

    /**
     * Null if they can't be read, so that none is taken for new.
     */
    private suspend fun mistakes(): List<ProjectMistake>? = changes.withLock {
        context.blockTypes?.awaitWrites()
        try {
            context.projectMistakes()
        } catch (_: IOException) {
            null
        }
    }

    private suspend fun checkpoint(): FileCheckpoint? = changes.withLock {
        context.blockTypes?.awaitWrites()
        try {
            withContext(context.ioDispatcher) { context.checkpoints.take() }
        } catch (_: IOException) {
            null
        }
    }

    private fun targetOf(path: String): CommandTarget {
        val name = File(path).nameWithoutExtension
        return when {
            BlockTypeKind.entries.any { path.startsWith(DefinitionPaths.folderPath(it, "") + "/") } -> CommandTarget.BlockType(name)
            path.startsWith(DefinitionPaths.PROJECT_BLOCKS_DIRECTORY + "/") -> CommandTarget.BlockType(ProjectCustomBlocks.TYPE_NAME)
            path.startsWith(DefinitionPaths.CUSTOM_EVENTS_DIRECTORY + "/") -> CommandTarget.CustomEvent(name)
            SCENES_FOLDER in path && path.endsWith(".json") -> CommandTarget.Scene(SceneStore.nameOf(File(context.project.rootDirectory, path)))
            else -> PageNaming.nameOf(path)?.let(CommandTarget::Page) ?: CommandTarget.File(path)
        }
    }

    public companion object {
        /**
         * What [end] calls the changes it records, which no command made.
         */
        public const val EDIT_FILES: String = "edit_files"
        private const val GENERATED_PACKAGE = "generated"
        private const val SCENES_FOLDER = "/files/scenes/"
    }
}

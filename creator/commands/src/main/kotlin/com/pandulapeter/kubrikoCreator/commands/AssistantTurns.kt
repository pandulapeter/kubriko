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
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.scenes.SceneStore
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * The turns of the assistant's conversations, each undone by putting the files it changed back, whichever way the agent
 * changed them. A turn is named by its conversation's tool address and the project's revision when it began.
 *
 * @param changes Held while files are kept or put back, so no change is made meanwhile.
 * @param inFlight Counts an undo as a change in flight, which a closing workspace waits for, and refuses one once it closes.
 * @param forgetSteps Takes the undo steps a conversation made after a revision out of the history, once its turn is undone.
 * @param runApprovals Hears when turns begin and end, and when one is undone, since what they changed waits for the user
 *   to allow running it.
 */
public class AssistantTurns internal constructor(
    private val context: CommandContext,
    private val changeLog: ChangeLog,
    private val changes: Mutex,
    private val inFlight: ChangesInFlight,
    private val runApprovals: RunApprovals,
    private val forgetSteps: (conversationId: String, sinceRevision: Int) -> Unit,
) {
    private val turns = HashMap<Pair<String, Int>, Turn>()

    private class Turn(val before: FileCheckpoint) {
        var mistakes: List<ProjectMistake>? = null
        var after: FileCheckpoint? = null
        var isRunning = true

        /**
         * The turns of other conversations that ran at any time during this one.
         */
        val overlapping: MutableSet<Turn> = ConcurrentHashMap.newKeySet()

        /**
         * The files the agent said it edits, as it named them.
         */
        val editedPaths: MutableSet<String> = ConcurrentHashMap.newKeySet()

        /**
         * What someone else changed during the turn, and what the turn changed itself, once it ended.
         */
        var othersFiles = emptySet<String>()
        var changes = emptyList<ChangeRecord>()
    }

    /**
     * Keeps the files as they are before a turn. If they can't be kept (a full disk), the turn goes on and can't be undone.
     */
    public suspend fun begin(conversationId: String, revision: Int) {
        val before = checkpoint()
        runApprovals.onTurnBegun(conversationId, revision, before)
        try {
            if (before == null) return
            val turn = Turn(before)
            turns.filter { (key, other) -> other.isRunning && key.first != conversationId }.values.forEach { other ->
                other.overlapping += turn
                turn.overlapping += other
            }
            turns[conversationId to revision] = turn
            turn.mistakes = mistakes()
        } catch (throwable: Throwable) {
            // The turn doesn't run, so it never ends.
            runApprovals.onTurnLeft(conversationId, revision)
            throw throwable
        }
    }

    /**
     * Notes that the turn's agent edits the files at [paths] itself, so that a turn of another conversation running meanwhile
     * doesn't take them for its own.
     */
    public fun noteEdits(conversationId: String, revision: Int, paths: Collection<String>) {
        turns[conversationId to revision]?.editedPaths?.addAll(paths)
    }

    /**
     * The mistakes in the project's files that weren't there when the turn began, each on a line, and where the pages the
     * turn changed newly break the screenplay's writing rules: the other pages are the user's own. A mistake whose place
     * changed (an Event was added above it, or its type was renamed) was there before.
     */
    public suspend fun newMistakes(conversationId: String, revision: Int): List<String> {
        val turn = turns[conversationId to revision] ?: return emptyList()
        return turn.newFileMistakes().map { it.toString() } + turn.newPageMistakes(conversationId)
    }

    private suspend fun Turn.newFileMistakes(): List<ProjectMistake> {
        val known = mistakes ?: return emptyList()
        val now = mistakes() ?: return emptyList()
        val moved = (known - now.toSet()).toMutableList()
        return withContext(context.ioDispatcher) {
            val othersEdits = filesOtherTurnsEdited()
            (now - known.toSet()).filter { it.path !in othersEdits }.filterNot { mistake ->
                val old = moved.firstOrNull { it.reason == mistake.reason && (it.path == mistake.path || isRenamed(it.path, mistake.path)) }
                old != null && moved.remove(old)
            }
        }
    }

    private fun Turn.isRenamed(oldPath: String, newPath: String) = newPath !in before && !File(context.project.rootDirectory, oldPath).exists()

    private suspend fun Turn.newPageMistakes(conversationId: String): List<String> {
        val now = checkpoint() ?: return emptyList()
        return withContext(context.ioDispatcher) {
            val changed = before.changesUntil(now)
            (changed.filter { PageNaming.nameOf(it) != null } - filesOthersChanged(conversationId)).flatMap { path ->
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
        val turn = turns[conversationId to revision]
        val after = checkpoint()
        try {
            if (turn != null) keepEnded(turn, conversationId, revision, after)
        } finally {
            runApprovals.onTurnEnded(conversationId, revision, after)
        }
    }

    private suspend fun keepEnded(turn: Turn, conversationId: String, revision: Int, after: FileCheckpoint?) {
        turn.after = after
        turn.isRunning = false
        val changed = after?.let(turn.before::changesUntil).orEmpty()
        if (changed.isEmpty()) {
            turns -= conversationId to revision
            return
        }
        val known = withContext(context.ioDispatcher) {
            turn.othersFiles = turn.filesOthersChanged(conversationId)
            turn.writersSinceBegun().keys + (turn.filesOtherTurnsEdited() - turn.editedPaths.toProjectPaths())
        }
        changed.filter { it !in known && !isGenerated(it) }.map(::targetOf).distinct()
            .forEach { changeLog.record(EDIT_FILES, it, AiStepOrigin(conversationId), isByAi = true) }
        turn.changes = changeLog.since(revision).filter { it.step == null && it.origin?.conversationId == conversationId }
    }

    /**
     * Puts the files the turn changed back as they were before it, except those changed since, and those someone else
     * changed through Kubriko Creator, or another conversation's agent itself, during it. The agent hears of it as a change of
     * the user's.
     *
     * Once it holds the change lock, it puts every file back even if its caller is cancelled meanwhile.
     *
     * @return How many files were left as they are, or null if there is no such turn to undo: it is undone or kept
     *   already, still runs, its files couldn't be kept, or the project is being closed.
     */
    public suspend fun undo(conversationId: String, revision: Int): Int? {
        if (inFlight.isClosed) return null
        val key = conversationId to revision
        val turn = turns[key]
        val after = turn?.after ?: return null
        turns -= key
        val left = try {
            inFlight.counting {
                changes.withLock {
                    context.blockTypes?.awaitWrites()
                    withContext(NonCancellable) {
                        withContext(context.ioDispatcher) { context.checkpoints.restore(turn.before, after, excluded = turn.othersFiles) }
                            .also { context.reloadTypes() }
                    }
                }
            }
        } catch (exception: Exception) {
            turns[key] = turn
            throw exception
        }
        turn.changes.distinctBy { it.commandName to it.target }.forEach { changeLog.record(it.commandName, it.target, step = ChangeRecord.Step.UNDO) }
        forgetSteps(conversationId, revision)
        runApprovals.recheck()
        return left.size
    }

    /**
     * Forgets the turn that began at [revision] once it ended, since the user kept its changes, so that its checkpoints
     * aren't held any longer.
     */
    public fun keep(conversationId: String, revision: Int) {
        if (turns[conversationId to revision]?.isRunning == false) turns -= conversationId to revision
    }

    /**
     * Forgets every turn of the conversation, which ended, so their checkpoints aren't held any longer.
     */
    public fun forget(conversationId: String) {
        runApprovals.onConversationForgotten(conversationId)
        turns.keys.removeAll { it.first == conversationId }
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
            if (path !in changed || path in turn.othersFiles) return@withContext null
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

    /**
     * The files someone else changed since the turn began: those Kubriko Creator wrote for anyone but the conversation
     * ([OwnWrites.writer], its background work included, so a file is kept when in doubt), and those another
     * conversation's agent said it edits. Generated code isn't among them: it follows its definitions, regenerated once
     * they are put back. Reads the disk.
     */
    private fun Turn.filesOthersChanged(conversationId: String): Set<String> =
        writersSinceBegun().filter { (path, writers) -> !isGenerated(path) && writers.any { it != conversationId } }.keys + filesOtherTurnsEdited()

    /**
     * Who wrote each file Kubriko Creator wrote since the turn began, by its path from the project's root.
     */
    private fun Turn.writersSinceBegun(): Map<String, Set<String>> {
        val root = context.project.rootDirectory.absoluteFile
        return context.scenes.ownWrites.writersSince(before.ownWritesGeneration).mapKeys { (file, _) -> file.relativeTo(root).invariantSeparatorsPath }
    }

    private fun isGenerated(path: String): Boolean {
        val generated = context.blockTypes?.codeLocation?.directoryOf(GENERATED_PACKAGE) ?: return false
        return path.startsWith("$generated/")
    }

    private fun Turn.filesOtherTurnsEdited() = overlapping.flatMapTo(HashSet()) { it.editedPaths.toProjectPaths() }

    private fun Collection<String>.toProjectPaths(): List<String> {
        if (isEmpty()) return emptyList()
        val root = context.project.rootDirectory.canonicalFile
        return mapNotNull { path ->
            try {
                File(path).let { if (it.isAbsolute) it else File(root, path) }.canonicalFile.takeIf { it.startsWith(root) }?.relativeTo(root)?.invariantSeparatorsPath
            } catch (_: IOException) {
                null
            }
        }
    }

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

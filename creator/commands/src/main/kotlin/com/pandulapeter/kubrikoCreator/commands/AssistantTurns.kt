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

import com.pandulapeter.kubrikoCreator.commands.screenplay.newStyleMistakes
import com.pandulapeter.kubrikoCreator.context.ProjectMistake
import com.pandulapeter.kubrikoCreator.context.asLines
import com.pandulapeter.kubrikoCreator.context.projectMistakes
import com.pandulapeter.kubrikoCreator.project.FileCheckpoint
import com.pandulapeter.kubrikoCreator.project.FileCheckpoints
import com.pandulapeter.kubrikoCreator.project.KubrikoBuildFiles
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.project.keepOnly
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The turns of the assistant's conversations, each undone by putting the files it changed back, whichever way the agent
 * changed them. A turn is named by its conversation's tool address and the project's revision when it began, which no other
 * turn that can be undone shares, since each made a change that raised it.
 *
 * @param changes Held while files are kept or put back, so no change is made meanwhile.
 * @param inFlight Counts an undo as a change in flight, which a closing workspace waits for, and refuses one once it closes.
 * @param forgetSteps Takes the undo steps a conversation made after one revision, up to and including another, out of the
 *   history, once the turn between them is undone.
 * @param runApprovals Hears when turns begin and end, and when one is undone, since what they changed waits for the user
 *   to allow running it.
 */
public class AssistantTurns internal constructor(
    private val context: CommandContext,
    private val changeLog: ChangeLog,
    private val changes: Mutex,
    private val inFlight: ChangesInFlight,
    private val runApprovals: RunApprovals,
    private val forgetSteps: (conversationId: String, sinceRevision: Int, untilRevision: Int) -> Unit,
) {
    /**
     * The turns that can still be undone, by conversation and revision. A plain map, since only the assistant's chats use it,
     * from their scope.
     */
    private val turns = HashMap<Pair<String, Int>, Turn>()

    /**
     * The project's last health check, with the files as they were when it was made, so a turn beginning with nothing
     * changed since doesn't check again. Only compared ([FileCheckpoint.forComparing]).
     */
    private var lastChecked: Pair<FileCheckpoint, List<ProjectMistake>>? = null

    /**
     * @param unapproved The files that waited for the user's approval already when the turn began
     *   ([RunApprovals.onTurnBegun]), or null if that couldn't be told.
     */
    private class Turn(before: FileCheckpoint, val mistakes: List<ProjectMistake>?, val unapproved: Set<String>?) {
        /**
         * The files as they were before the turn and as it left them, those it changed alone once it ended, since a project
         * has many more ([keepOnlyChanged]).
         */
        var before = before
            private set
        var after: FileCheckpoint? = null
        var isRunning = true

        /**
         * The files as the last check for the turn's mistakes found them, when it found none, and the change log's revision
         * then: the turn's [after] if nothing changed before it ended.
         */
        var lastLook: FileCheckpoint? = null
        var lastLookRevision = 0

        /**
         * The files the agent said it edits, as it named them.
         */
        val editedPaths: MutableSet<String> = ConcurrentHashMap.newKeySet()

        /**
         * The [editedPaths] of each turn of another conversation that ran at any time during this one.
         */
        val editedMeanwhile: MutableList<Set<String>> = CopyOnWriteArrayList()

        /**
         * What someone else changed during the turn, and what the turn changed itself, once it ended.
         */
        var othersFiles = emptySet<String>()
        var changes = emptyList<ChangeRecord>()

        /**
         * The project's revision once the turn ended, which tells its undo steps from a later turn's.
         */
        var endRevision = 0

        /**
         * Lets go of what [before] and [after] hold of the files that aren't among [changed].
         */
        fun keepOnlyChanged(changed: Set<String>, checkpoints: FileCheckpoints) {
            val left = checkNotNull(after)
            before = checkpoints.keepOnly(before, changed)
            after = checkpoints.keepOnly(left, changed)
            if (lastLook === left) lastLook = null
        }
    }

    /**
     * Keeps the files as they are before a turn. If they can't be kept (a full disk), the turn goes on and can't be undone.
     */
    public suspend fun begin(conversationId: String, revision: Int) {
        val look = lookBeforeTurn()
        val before = look.checkpoint
        val unapproved = before.releasedOnFailure { runApprovals.onTurnBegun(conversationId, revision, before) }
        if (before == null) return
        val turn = Turn(before, look.mistakes, unapproved)
        turns.filter { (key, other) -> other.isRunning && key.first != conversationId }.values.forEach { other ->
            other.editedMeanwhile += turn.editedPaths
            turn.editedMeanwhile += other.editedPaths
        }
        turns[conversationId to revision] = turn
    }

    /**
     * Notes that the turn's agent edits the files at [paths] itself, so that a turn of another conversation running meanwhile
     * doesn't take them for its own, and running the project asks about those no checkpoint holds.
     */
    public fun noteEdits(conversationId: String, revision: Int, paths: Collection<String>) {
        runApprovals.noteEdits(paths)
        turns[conversationId to revision]?.editedPaths?.addAll(paths)
    }

    /**
     * Notes that the tool call [callId] of the conversation works on the project with no turn running, editing the files at
     * [paths] itself, until it [isOver].
     */
    public fun noteLateWork(conversationId: String, callId: String, paths: Collection<String>, isOver: Boolean) {
        runApprovals.onLateWork(conversationId, callId, paths, isOver)
    }

    /**
     * The mistakes in the project's files that weren't there when the turn began, each on a line, and where the pages the
     * turn changed newly break the screenplay's writing rules: the other pages are the user's own. A mistake whose place
     * changed (an Event was added above it, or its type was renamed) was there before.
     */
    public suspend fun newMistakes(conversationId: String, revision: Int): List<String> {
        val turn = turns[conversationId to revision] ?: return emptyList()
        val look = lookChecked()
        val mistakes = look.checkpoint.releasedOnFailure {
            turn.newFileMistakes(look.mistakes).asLines() + look.checkpoint?.let { turn.newPageMistakes(conversationId, it) }.orEmpty()
        }
        turn.lastLook?.let(context.checkpoints::release)
        // Mistakes found are sent back, and the agent's own edits that follow raise neither number `end` compares.
        turn.lastLook = look.checkpoint.takeIf { mistakes.isEmpty() }
        turn.lastLookRevision = look.revision
        if (mistakes.isNotEmpty()) look.checkpoint?.let(context.checkpoints::release)
        if (turns[conversationId to revision] !== turn) turn.release()
        return mistakes
    }

    private suspend fun Turn.newFileMistakes(now: List<ProjectMistake>?): List<ProjectMistake> {
        val known = mistakes ?: return emptyList()
        if (now == null) return emptyList()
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

    private suspend fun Turn.newPageMistakes(conversationId: String, now: FileCheckpoint): List<String> =
        withContext(context.ioDispatcher) {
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

    /**
     * Keeps the files as the turn left them, and records what it changed without a command as changes of the conversation's.
     * At most [UNDOABLE_TURNS] of a conversation's turns stay undoable: the oldest beyond them are forgotten.
     *
     * @return The revisions at which the turns forgotten for it began, whose changes can no longer be undone.
     */
    public suspend fun end(conversationId: String, revision: Int): List<Int> {
        val turn = turns[conversationId to revision]
        var after: FileCheckpoint? = null
        try {
            after = lookAtEnd(turn)
            if (turn == null) return emptyList()
            keepEnded(turn, conversationId, revision, after)
            return forgetOldest(conversationId)
        } finally {
            if (turn == null) after?.let(context.checkpoints::release)
            // Its files couldn't even be looked at, so there is nothing to undo it to.
            if (turn?.isRunning == true) drop(conversationId to revision)
            runApprovals.onTurnEnded(conversationId, revision, after)
        }
    }

    /**
     * The files as [turn] leaves them: as its last check found them, if nothing changed since.
     */
    private suspend fun lookAtEnd(turn: Turn?): FileCheckpoint? {
        val lastLook = turn?.lastLook ?: return checkpoint()
        if (lastLook.ownWritesGeneration == context.scenes.ownWrites.generation && turn.lastLookRevision == changeLog.revision) return lastLook
        turn.lastLook = null
        context.checkpoints.release(lastLook)
        return checkpoint()
    }

    private fun forgetOldest(conversationId: String): List<Int> {
        val ended = turns.filter { (key, turn) -> key.first == conversationId && !turn.isRunning }.keys.map { it.second }.sorted()
        return ended.dropLast(UNDOABLE_TURNS).onEach { drop(conversationId to it) }
    }

    /**
     * Forgets the turn at [key], letting go of the contents its checkpoints hold.
     */
    private fun drop(key: Pair<String, Int>) {
        turns.remove(key)?.release()
    }

    private fun Turn.release() {
        listOfNotNull(before, after, lastLook).distinct().forEach(context.checkpoints::release)
    }

    private suspend fun keepEnded(turn: Turn, conversationId: String, revision: Int, after: FileCheckpoint?) {
        turn.after = after
        turn.isRunning = false
        val changed = after?.let(turn.before::changesUntil).orEmpty()
        if (changed.isEmpty()) {
            drop(conversationId to revision)
            return
        }
        turn.keepOnlyChanged(changed.toSet(), context.checkpoints)
        val known = withContext(context.ioDispatcher) {
            turn.othersFiles = turn.filesOthersChanged(conversationId)
            turn.writersSinceBegun().keys.filterNotTo(HashSet()) { turn.isBuildFileEdited(it) } + (turn.filesOtherTurnsEdited() - turn.editedPaths.toProjectPaths())
        }
        changed.filter { it !in known && !isGenerated(it) }.map(context::targetOfPath).distinct()
            .forEach { changeLog.record(EDIT_FILES, it, AiStepOrigin(conversationId), isByAi = true) }
        turn.endRevision = changeLog.revision
        turn.changes = changeLog.since(revision).filter { it.step == null && it.origin?.conversationId == conversationId }
        // Only others changed files, or generated code did, so there is nothing to undo, and the next turn may begin at this revision too.
        if (turn.changes.isEmpty()) drop(conversationId to revision)
    }

    /**
     * Puts the files the turn changed back as they were before it, except those changed since, and those someone else
     * changed through Kubriko Creator, or another conversation's agent itself, during it. The agent hears of it as a change of
     * the user's. The turn stays undoable while files changed since are left, for once they are as it left them again: a later
     * turn that changed them too is undone.
     *
     * Once it holds the change lock, it puts every file back even if its caller is cancelled meanwhile.
     *
     * @return Null if there is no such turn to undo: it is undone or kept already, still runs, its files couldn't be kept, or
     *   the project is being closed.
     */
    public suspend fun undo(conversationId: String, revision: Int): UndoneTurn? {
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
                        withContext(context.ioDispatcher) {
                            context.checkpoints.restore(turn.before, after, excluded = turn.othersFiles, isUsers = { turn.unapproved != null && it !in turn.unapproved })
                        }
                            .also { context.reloadTypes() }
                            // The generated code follows its definitions, whatever became of its files.
                            .filterNot(::isGenerated)
                    }
                }
            }
        } catch (exception: Exception) {
            turns[key] = turn
            throw exception
        }
        val rest = turn.before.changesUntil(after).toSet().intersect(left.toSet()) - turn.othersFiles
        if (rest.isEmpty()) {
            turn.release()
        } else {
            turn.keepOnlyChanged(rest, context.checkpoints)
            turns[key] = turn
        }
        turn.changes.distinctBy { it.commandName to it.target }.forEach { changeLog.record(it.commandName, it.target, step = ChangeRecord.Step.UNDO) }
        forgetSteps(conversationId, revision, turn.endRevision)
        runApprovals.recheck()
        return UndoneTurn(leftFileCount = left.size, isRestUndoable = rest.isNotEmpty())
    }

    /**
     * Forgets the turn that began at [revision] once it ended, since the user kept its changes, so that its checkpoints
     * aren't held any longer.
     */
    public fun keep(conversationId: String, revision: Int) {
        if (turns[conversationId to revision]?.isRunning == false) drop(conversationId to revision)
    }

    /**
     * Forgets every turn of the conversation, which ended, so their checkpoints aren't held any longer.
     */
    public fun forget(conversationId: String) {
        runApprovals.onConversationForgotten(conversationId)
        turns.keys.filter { it.first == conversationId }.forEach(::drop)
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
     * they are put back. Nor are the build files Creator only brought in line with the sources, synced again then. Reads the
     * disk.
     */
    private fun Turn.filesOthersChanged(conversationId: String): Set<String> =
        writersSinceBegun().filter { (path, writers) -> !isGenerated(path) && (writers - conversationId - listOfNotNull(OwnWrites.CREATOR.takeIf { path in KubrikoBuildFiles.PATHS })).isNotEmpty() }.keys + filesOtherTurnsEdited()

    /**
     * Who wrote each file Kubriko Creator wrote since the turn began, by its path from the project's root.
     */
    private fun Turn.writersSinceBegun(): Map<String, Set<String>> {
        val root = context.project.rootDirectory.absoluteFile
        return context.scenes.ownWrites.writersSince(before.ownWritesGeneration).mapKeys { (file, _) -> file.relativeTo(root).invariantSeparatorsPath }
    }

    /**
     * Whether [path] is a build file that also changed since the turn began in a way Creator didn't make while keeping it in
     * line with the sources ([KubrikoBuildFiles]).
     */
    private fun Turn.isBuildFileEdited(path: String): Boolean {
        if (path !in KubrikoBuildFiles.PATHS) return false
        val root = context.project.rootDirectory
        val ownWrites = context.scenes.ownWrites
        return path in ownWrites.foundSince(before, root) || !ownWrites.isAsLastWritten(File(root, path))
    }

    private fun isGenerated(path: String): Boolean {
        val generated = context.blockTypes?.codeLocation?.directoryOf(GENERATED_PACKAGE) ?: return false
        return path.startsWith("$generated/")
    }

    private fun Turn.filesOtherTurnsEdited() = editedMeanwhile.flatMapTo(HashSet()) { it.toProjectPaths() }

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
     * The files as a turn begins, and the mistakes in them, checked only when they changed since [lastChecked], in one hold
     * of the change lock.
     */
    private suspend fun lookBeforeTurn(): Look = changes.withLock {
        val checkpoint = takeCheckpoint() ?: return@withLock Look(null, null, changeLog.revision)
        val last = lastChecked
        val mistakes = checkpoint.releasedOnFailure {
            val isUnchanged = last != null && withContext(context.ioDispatcher) { last.first.isSameAs(checkpoint) }
            if (isUnchanged) last.second else checkMistakes()
        }
        if (mistakes !== last?.second) mistakes?.let { lastChecked = checkpoint.forComparing() to it }
        Look(checkpoint, mistakes, changeLog.revision)
    }

    private fun FileCheckpoint.isSameAs(later: FileCheckpoint) = later.unknownPaths.isEmpty() && unreadChangesUntil(later).isEmpty() && changesUntil(later).isEmpty()

    /**
     * The mistakes in the files and the files as they are now, in one hold of the change lock, checked first so that the
     * checkpoint holds the code the check regenerated.
     */
    private suspend fun lookChecked(): Look = changes.withLock {
        val mistakes = checkMistakes()
        val checkpoint = takeCheckpoint()
        if (checkpoint != null && mistakes != null) lastChecked = checkpoint.forComparing() to mistakes
        Look(checkpoint, mistakes, changeLog.revision)
    }

    /**
     * @param mistakes Null if they can't be read, so that none is taken for new.
     */
    private class Look(val checkpoint: FileCheckpoint?, val mistakes: List<ProjectMistake>?, val revision: Int)

    private suspend fun checkMistakes(): List<ProjectMistake>? {
        context.blockTypes?.awaitWrites()
        return try {
            context.projectMistakes()
        } catch (_: IOException) {
            null
        }
    }

    private suspend fun checkpoint(): FileCheckpoint? = changes.withLock { takeCheckpoint() }

    private suspend fun takeCheckpoint(): FileCheckpoint? {
        context.blockTypes?.awaitWrites()
        return try {
            // A cancelled caller gets the checkpoint too, since one nobody gets is never released.
            withContext(NonCancellable) { withContext(context.ioDispatcher) { context.checkpoints.take() } }
        } catch (_: IOException) {
            null
        }
    }

    /**
     * Runs [use], which goes on with this checkpoint, releasing it if [use] throws or is cancelled, as it is when the
     * conversation ends meanwhile.
     */
    private inline fun <T> FileCheckpoint?.releasedOnFailure(use: () -> T): T = try {
        use()
    } catch (throwable: Throwable) {
        this?.let(context.checkpoints::release)
        throw throwable
    }

    public companion object {
        /**
         * What [end] calls the changes it records, which no command made.
         */
        public const val EDIT_FILES: String = "edit_files"

        /**
         * How many of a conversation's turns stay undoable ([end]).
         */
        public const val UNDOABLE_TURNS: Int = 20
        private const val GENERATED_PACKAGE = "generated"
    }
}

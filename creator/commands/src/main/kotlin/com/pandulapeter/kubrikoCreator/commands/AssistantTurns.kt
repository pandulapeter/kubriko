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
import com.pandulapeter.kubrikoCreator.context.FolderRules
import com.pandulapeter.kubrikoCreator.context.ProjectMistake
import com.pandulapeter.kubrikoCreator.context.asLines
import com.pandulapeter.kubrikoCreator.context.projectMistakes
import com.pandulapeter.kubrikoCreator.project.FileCheckpoint
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * The turns of the assistant's conversations, each undone by putting the files it changed back, whichever way the agent
 * changed them. A turn is named by its conversation's tool address and the project's revision when it began, which no other
 * turn that can be undone shares, since each made a change that raised it.
 *
 * @param changes Held while files are kept or put back, so no change is made meanwhile.
 * @param inFlight Counts an undo as a change in flight, which a closing workspace waits for, and refuses one once it closes.
 * @param forgetSteps Takes the undo steps a conversation made after one revision, up to and including another, out of the
 *   history, once the turn between them is undone: those touching the files put back, or all once none was left (null).
 * @param runApprovals Hears when turns begin and end, and when one is undone, since what they changed waits for the user
 *   to allow running it.
 */
public class AssistantTurns internal constructor(
    private val context: CommandContext,
    private val changeLog: ChangeLog,
    private val changes: Mutex,
    private val inFlight: ChangesInFlight,
    private val runApprovals: RunApprovals,
    private val forgetSteps: suspend (conversationId: String, sinceRevision: Int, untilRevision: Int, paths: Set<String>?) -> Unit,
) {
    /**
     * The turns that can still be undone, by conversation and revision. A plain map, since only the assistant's chats use it,
     * from their scope.
     */
    private val turns = HashMap<Pair<String, Int>, AssistantTurn>()

    /**
     * The project's last health check, with the files as they were when it was made, so a turn beginning with nothing
     * changed since doesn't check again. Only compared ([FileCheckpoint.forComparing]).
     */
    private var lastChecked: Pair<FileCheckpoint, List<ProjectMistake>>? = null

    /**
     * Keeps the files as they are before a turn. If they can't be kept (a full disk), the turn goes on and can't be undone.
     */
    public suspend fun begin(conversationId: String, revision: Int) {
        val look = lookBeforeTurn()
        val before = look.checkpoint
        val unapproved = before.releasedOnFailure { runApprovals.onTurnBegun(conversationId, revision, before) }
        if (before == null) return
        val turn = AssistantTurn(before, look.mistakes, unapproved)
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
     * The rules ([FolderRules]) of the folders of the files at [edited] that aren't among those at [known], as the agent wrote
     * both.
     *
     * @param readsClaudeFiles Whether the agent reads every `CLAUDE.md` by itself.
     */
    public suspend fun rulesUnreadFor(edited: Collection<String>, known: Collection<String>, readsClaudeFiles: Boolean): List<String> = withContext(context.ioDispatcher) {
        FolderRules.above(context.project.rootDirectory, context.projectPathsOf(edited), context.projectPathsOf(known), readsClaudeFiles)
    }

    /**
     * The mistakes in the project's files that weren't there when the turn began, each on a line, but in files the user
     * changed through Kubriko Creator since, whose mistakes may be theirs (put back with an older turn, say), and where the
     * pages the turn changed newly break the screenplay's writing rules: the other pages are the user's own. A mistake whose
     * place changed (an Event was added above it, or its type was renamed) was there before.
     *
     * @param goesOn Whether the agent is prompted again whatever this finds, so that these aren't the files the turn leaves.
     */
    public suspend fun newMistakes(conversationId: String, revision: Int, goesOn: Boolean = false): List<String> {
        val turn = turns[conversationId to revision] ?: return emptyList()
        val look = lookChecked()
        val mistakes = look.checkpoint.releasedOnFailure {
            turn.newFileMistakes(look.mistakes).asLines() + look.checkpoint?.let { turn.newPageMistakes(conversationId, it) }.orEmpty()
        }
        turn.lastLook?.let(context.checkpoints::release)
        val isLast = mistakes.isEmpty() && !goesOn
        // Mistakes found are sent back, and the agent's own edits that follow raise neither number `end` compares.
        turn.lastLook = look.checkpoint.takeIf { isLast }
        turn.lastLookRevision = look.revision
        if (!isLast) look.checkpoint?.let(context.checkpoints::release)
        if (turns[conversationId to revision] !== turn) turn.release()
        return mistakes
    }

    private suspend fun AssistantTurn.newFileMistakes(now: List<ProjectMistake>?): List<ProjectMistake> {
        val known = mistakes ?: return emptyList()
        if (now == null) return emptyList()
        val moved = (known - now.toSet()).toMutableList()
        return withContext(context.ioDispatcher) {
            val othersEdits = filesOtherTurnsEdited() + writersSinceBegun().filterValues { OwnWrites.USER in it }.keys
            (now - known.toSet()).filter { it.path !in othersEdits }.filterNot { mistake ->
                val old = moved.firstOrNull { it.reason == mistake.reason && (it.path == mistake.path || isRenamed(it.path, mistake.path)) }
                old != null && moved.remove(old)
            }
        }
    }

    private fun AssistantTurn.isRenamed(oldPath: String, newPath: String) = newPath !in before && !File(context.project.rootDirectory, oldPath).exists()

    private suspend fun AssistantTurn.newPageMistakes(conversationId: String, now: FileCheckpoint): List<String> =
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
        val key = conversationId to revision
        val turn = turns[key]
        var after: FileCheckpoint? = null
        var isKept = false
        try {
            after = lookAtEnd(turn)
            // It may have been forgotten meanwhile, and then nothing would ever release what is kept for it.
            if (turn == null || turns[key] !== turn) return emptyList()
            isKept = true
            keepEnded(turn, conversationId, revision, after)
            return forgetOldest(conversationId)
        } finally {
            if (!isKept) after?.let(context.checkpoints::release)
            // Its files couldn't even be looked at, so there is nothing to undo it to.
            if (turn?.isRunning == true && turns[key] === turn) drop(key)
            runApprovals.onTurnEnded(conversationId, revision, after)
        }
    }

    /**
     * The files as [turn] leaves them: as its last check found them, if nothing changed since.
     */
    private suspend fun lookAtEnd(turn: AssistantTurn?): FileCheckpoint? {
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
     * Forgets the turn at [key], letting go of the contents its checkpoints hold, once its undo is over if it is being
     * undone.
     */
    private fun drop(key: Pair<String, Int>) {
        turns.remove(key)?.takeUnless { it.isBeingUndone }?.release()
    }

    private fun AssistantTurn.release() {
        listOfNotNull(before, after, lastLook).distinct().forEach(context.checkpoints::release)
    }

    private suspend fun keepEnded(turn: AssistantTurn, conversationId: String, revision: Int, after: FileCheckpoint?) {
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
            turn.writersSinceBegun().filterNot { (path, writers) -> turn.isEditedToo(path, writers) }.keys + (turn.filesOtherTurnsEdited() - context.projectPathsOf(turn.editedPaths).toSet())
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
     * changed through Kubriko Creator, or another conversation's agent itself, during it. The agent hears of what was put
     * back as a change of the user's. The turn stays undoable while files changed since are left, for once they are as it
     * left them again: a later turn that changed them too is undone. Nothing is put back while a change to a type can't be
     * written, since once it can, it would be written over what was ([UndoneTurn.isWaitingForWrites]).
     *
     * Once it holds the change lock, it puts every file back even if its caller is cancelled meanwhile.
     *
     * @return Null if there is no such turn to undo: it is undone, being undone, or kept already, still runs, its files
     *   couldn't be kept, or the project is being closed.
     */
    public suspend fun undo(conversationId: String, revision: Int): UndoneTurn? {
        if (inFlight.isClosed) return null
        val key = conversationId to revision
        val turn = turns[key]
        val after = turn?.after ?: return null
        if (turn.isBeingUndone) return null
        turn.isBeingUndone = true
        var hasBegun = false
        return try {
            inFlight.counting {
                changes.withLock {
                    context.awaitWrites { unwritten ->
                        // Generated code follows the definitions put back, which may be what lets it be written again.
                        if (unwritten.reason != CommandProblem.GENERATED_CODE_NOT_WRITTEN) {
                            return@withLock UndoneTurn(leftFileCount = turn.before.changesUntil(after).count { !isGenerated(it) }, isRestUndoable = true, isWaitingForWrites = true)
                        }
                    }
                    withContext(NonCancellable) {
                        hasBegun = true
                        putBack(turn, after, conversationId, revision)
                    }
                }
            }
        } finally {
            turn.isBeingUndone = false
            if (turns[key] !== turn) turn.release()
            if (hasBegun) withContext(NonCancellable) { runApprovals.recheck() }
        }
    }

    /**
     * Puts back what [undo] does of [turn], which is noted even if reading the types again fails.
     */
    private suspend fun putBack(turn: AssistantTurn, after: FileCheckpoint, conversationId: String, revision: Int): UndoneTurn {
        val left = withContext(context.ioDispatcher) {
            context.checkpoints.restore(turn.before, after, excluded = turn.othersFiles, isUsers = { turn.unapproved != null && it !in turn.unapproved })
        }
        val changed = turn.before.changesUntil(after)
        val failure = try {
            context.reloadTypes()
            // Even where no definition was put back, which reading them again wouldn't tell.
            if (changed.any(::isGenerated)) context.blockTypes?.regenerate()
            null
        } catch (throwable: Throwable) {
            throwable
        }
        // The generated code follows its definitions, whatever became of its files.
        val undone = noteUndone(turn, changed, left.filterNot(::isGenerated), conversationId, revision)
        failure?.let { throw it }
        return undone
    }

    /**
     * Notes that the files [turn] [changed] are as before it but those [left], and forgets the turn unless some of these can
     * still be put back.
     */
    private suspend fun noteUndone(turn: AssistantTurn, changed: List<String>, left: List<String>, conversationId: String, revision: Int): UndoneTurn {
        val putBack = changed.filterNot(::isGenerated).toSet() - left.toSet()
        val rest = changed.toSet().intersect(left.toSet()) - turn.othersFiles
        if (rest.isEmpty()) drop(conversationId to revision) else turn.keepOnlyChanged(rest, context.checkpoints)
        if (putBack.isNotEmpty()) {
            val undone = turn.changes.filter { context.isUndone(it.target, putBack, left, isAllUndone = left.isEmpty()) }
            turn.changes -= undone.toSet()
            undone.distinctBy { it.commandName to it.target }.forEach { changeLog.record(it.commandName, it.target, step = ChangeRecord.Step.UNDO) }
            forgetSteps(conversationId, revision, turn.endRevision, putBack.takeIf { left.isNotEmpty() })
        }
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
    private fun AssistantTurn.contentBefore(path: String, after: FileCheckpoint, changed: List<String>): String? {
        context.checkpoints.contentAt(before, path)?.let { return it.decodeToString() }
        val text = context.checkpoints.contentAt(after, path)?.decodeToString() ?: return null
        val removed = changed.filter { PageNaming.nameOf(it) != null && it !in after }.associateWith { context.checkpoints.contentAt(before, it)?.decodeToString().orEmpty() }
        return if (text in removed.values) null else removed.entries.singleOrNull { File(it.key).name == File(path).name }?.value.orEmpty()
    }

    /**
     * The files someone else changed since the turn began: those Kubriko Creator wrote for anyone but the conversation
     * ([OwnWrites.writer], its background work included, so a file is kept when in doubt), and those another
     * conversation's agent said it edits. Generated code isn't among them: it follows its definitions, regenerated once
     * they are put back. Nor are the files Creator only kept in line with the others ([isKeptInLine]). Reads the disk.
     */
    private fun AssistantTurn.filesOthersChanged(conversationId: String): Set<String> =
        writersSinceBegun().filter { (path, writers) -> !isGenerated(path) && (writers - conversationId - listOfNotNull(OwnWrites.CREATOR.takeIf { context.isKeptInLine(path) })).isNotEmpty() }.keys + filesOtherTurnsEdited()

    /**
     * Who wrote each file Kubriko Creator wrote since the turn began, by its path from the project's root.
     */
    private fun AssistantTurn.writersSinceBegun(): Map<String, Set<String>> {
        val root = context.project.rootDirectory.absoluteFile
        return context.scenes.ownWrites.writersSince(before.ownWritesGeneration).mapKeys { (file, _) -> file.relativeTo(root).invariantSeparatorsPath }
    }

    /**
     * Whether the file at [path], which Creator kept in line with the others ([isKeptInLine]), also changed since the turn
     * began in a way no command of the [writers] made: a definition one changed is recorded as that command's.
     */
    private fun AssistantTurn.isEditedToo(path: String, writers: Set<String>): Boolean {
        if (!context.isSyncedBuildFile(path) && !(context.isKeptInLine(path) && writers == setOf(OwnWrites.CREATOR))) return false
        val root = context.project.rootDirectory
        val ownWrites = context.scenes.ownWrites
        return path in ownWrites.foundSince(before, root) || !ownWrites.isAsLastWritten(File(root, path))
    }

    private fun isGenerated(path: String): Boolean = context.blockTypes?.codeLocation?.isGenerated(path) == true

    private fun AssistantTurn.filesOtherTurnsEdited() = editedMeanwhile.flatMapTo(HashSet()) { context.projectPathsOf(it) }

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
        context.awaitWrites {
            // What can't be written yet is checked as memory holds it.
        }
        return try {
            context.projectMistakes()
        } catch (_: IOException) {
            null
        }
    }

    private suspend fun checkpoint(): FileCheckpoint? = changes.withLock { takeCheckpoint() }

    private suspend fun takeCheckpoint(): FileCheckpoint? {
        context.awaitWrites {
            // A turn isn't held up by it, and what is written later counts as changed then, by whoever changed it.
        }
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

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

    private class Turn(val before: FileCheckpoint, var after: FileCheckpoint? = null)

    /**
     * Keeps the files as they are before a turn. If they can't be kept (a full disk), the turn goes on and can't be undone.
     */
    public suspend fun begin(conversationId: String, revision: Int) {
        checkpoint()?.let { turns[conversationId to revision] = Turn(it) }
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
            val others = changeLog.since(revision).filter { it.origin?.conversationId != conversationId }.mapNotNull { it.target }
            withContext(context.ioDispatcher) { context.checkpoints.restore(turn.before, after, excluded = context.filesChangedBy(others, turn.before)) }
                .also { context.reloadTypes() }
        }
        forgetSteps(conversationId, revision)
        turns -= conversationId to revision
        return left.size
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

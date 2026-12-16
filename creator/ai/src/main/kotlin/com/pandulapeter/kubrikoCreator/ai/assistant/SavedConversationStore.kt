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

import com.pandulapeter.kubrikoCreator.foundation.JsonFileStore
import com.pandulapeter.kubrikoCreator.foundation.settingsDirectory
import com.pandulapeter.kubrikoCreator.foundation.valueOrNull
import kotlinx.serialization.builtins.ListSerializer
import java.io.File
import java.io.IOException

/**
 * Keeps the assistant's conversations in [file], the newest [conversationsPerProject] of each of the projects used last
 * ([projectsKept], asked at every save, and at least the one saved), and their messages in [texts], forgotten with them.
 * A project is known by its folder ([folderOf]), whichever path it was opened through. Every call blocks; a missing or
 * unreadable file means none (one that can't be decoded is kept as `conversations.json.bak` by the next save), and
 * conversations that can't be written stay until Kubriko Creator quits.
 */
public class SavedConversationStore(
    file: File,
    private val conversationsPerProject: Int = 20,
    readText: (File) -> String = File::readText,
    internal val texts: ConversationTextStore? = null,
    private val projectsKept: () -> Int = { DEFAULT_PROJECTS_KEPT },
) {
    private val store = JsonFileStore(file, ListSerializer(SavedConversation.serializer()), readText = readText)

    /**
     * The conversations about [project] held by the agent [agentId], newest first.
     */
    @Synchronized
    internal fun of(project: File, agentId: String) = of(project).filter { it.agentId == agentId }

    /**
     * The conversations about [project] held by any agent, newest first.
     */
    @Synchronized
    internal fun of(project: File): List<SavedConversation> {
        val key = keyOf(project)
        return read().filter { it.project == key }.sortedByDescending { it.updatedAt }
    }

    /**
     * What [query] finds in the kept messages of the conversations about [project], every agent's
     * ([ConversationSearch]), at most [limit] matches.
     */
    @Synchronized
    internal fun search(project: File, query: String, agentId: String, limit: Int): List<ConversationMatch> {
        val texts = texts ?: return emptyList()
        return ConversationSearch.search(query, of(project).map { it to texts.read(it.agentId, it.id) }, agentId, limit)
    }

    /**
     * Whether the agent [agentId] holds a conversation about any project, which means it has worked here before.
     */
    @Synchronized
    internal fun hasAny(agentId: String) = read().any { it.agentId == agentId }

    /**
     * Keeps [conversation], replacing the one with its ID (and keeping that one's summary, as an earlier one, when it has
     * none), and [messages] with it, if given, and forgets the oldest of its project beyond the limit, and every other
     * project's beyond the [projectsKept] used last, messages and all. A project is forgotten by when it was used, never
     * because its folder is missing, which may be on a drive that isn't connected.
     */
    @Synchronized
    internal fun save(conversation: SavedConversation, messages: List<KeptMessage>? = null) {
        val project = keyOf(File(conversation.project))
        val isSame = { saved: SavedConversation -> saved.id == conversation.id && saved.agentId == conversation.agentId }
        var dropped = emptyList<SavedConversation>()
        val isSaved = store.update { current ->
            val all = current.orEmpty()
            val earlierSummary = all.firstOrNull(isSame)?.summary
            val saved = conversation.copy(project = project)
                .let { if (it.summary == null && earlierSummary != null) it.copy(summary = earlierSummary, isSummaryEarlier = true) else it }
            val others = all.filterNot(isSame)
            val (ofProject, ofOthers) = (others + saved).partition { it.project == project }
            val kept = ofOthers.ofProjectsUsedLast(projectsKept().coerceAtLeast(1) - 1) + ofProject.sortedByDescending { it.updatedAt }.take(conversationsPerProject)
            dropped = (others + saved) - kept.toSet()
            kept
        }
        if (!isSaved) return
        if (messages != null && dropped.none(isSame)) texts?.write(conversation.agentId, conversation.id, messages)
        dropped.forEach { texts?.delete(it.agentId, it.id) }
    }

    /**
     * The conversations of the [limit] projects among these that were talked about last, in the order they are in.
     */
    private fun List<SavedConversation>.ofProjectsUsedLast(limit: Int): List<SavedConversation> {
        val usedLast = groupBy { it.project }.mapValues { (_, conversations) -> conversations.maxOf { it.updatedAt } }
            .entries.sortedByDescending { it.value }.take(limit).map { it.key }.toSet()
        return filter { it.project in usedLast }
    }

    /**
     * Forgets the conversation [id] about [project] held by the agent [agentId].
     */
    @Synchronized
    internal fun remove(project: File, agentId: String, id: String) {
        val key = keyOf(project)
        store.update { current -> current.orEmpty().filterNot { it.project == key && it.agentId == agentId && it.id == id } }
        texts?.delete(agentId, id)
    }

    private fun read() = store.read().valueOrNull().orEmpty()

    public companion object {
        /**
         * How many projects' conversations are kept unless the user chooses otherwise.
         */
        public const val DEFAULT_PROJECTS_KEPT: Int = 50

        /**
         * The store keeping the conversations in Creator's settings folder, those of the [projectsKept] projects used last.
         */
        public fun default(projectsKept: () -> Int): SavedConversationStore = SavedConversationStore(
            file = File(settingsDirectory(), "conversations.json"),
            texts = ConversationTextStore(File(settingsDirectory(), "conversations")),
            projectsKept = projectsKept,
        )

        /**
         * The one folder [project] is, whether it was opened through a link, a path with `..`, or other capital letters
         * where the system ignores them. Reads the disk.
         */
        internal fun folderOf(project: File): File = try {
            project.canonicalFile
        } catch (_: IOException) {
            project.absoluteFile.normalize()
        }

        private fun keyOf(project: File) = folderOf(project).path
    }
}

/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.commands.CommandTarget

/**
 * Something with a name inside what a row of the sidebar opens, and where it is.
 */
internal data class SidebarFoundItem(
    val name: String,
    val target: CommandTarget,
) {
    /**
     * The key of its row under the one of [parentKey].
     */
    fun rowKey(parentKey: String) = "$parentKey-$target"
}

/**
 * What the sidebar lists only while its filter finds it, under the row it is in.
 *
 * @param inRows The members of the cast, the conversations, and the shared custom Blocks, by the row opening them.
 * @param inTypes The beats of each storyline, by its Manager type's name.
 */
internal data class SidebarFindable(
    val inRows: Map<SidebarFixedRow, List<SidebarFoundItem>> = emptyMap(),
    val inTypes: Map<String, List<SidebarFoundItem>> = emptyMap(),
) {
    /**
     * What of it the sidebar's filter [query] finds ([matchesSidebarFilter]).
     */
    fun matching(query: String) = SidebarFindable(inRows.matching(query), inTypes.matching(query))

    private fun <T> Map<T, List<SidebarFoundItem>>.matching(query: String) =
        mapValues { (_, items) -> items.filter { matchesSidebarFilter(it.name, query) } }.filterValues { it.isNotEmpty() }
}

/**
 * What the sidebar's filter finds in the project of [types] and [vocabulary] besides what the sidebar always lists.
 */
internal fun sidebarFindableOf(types: List<BlockTypeDefinition>, vocabulary: ProjectVocabulary) = SidebarFindable(
    inRows = mapOf(
        SidebarFixedRow.CAST to vocabulary.cast.map { SidebarFoundItem(it.name, CommandTarget.CastMember(it.name)) }.sortedBy { it.name.lowercase() },
        SidebarFixedRow.CONVERSATIONS to vocabulary.conversations.foundIn(Conversations.TYPE_NAME),
        SidebarFixedRow.SHARED_CUSTOM_BLOCKS to vocabulary.projectBlocks.foundIn(ProjectCustomBlocks.TYPE_NAME),
    ),
    inTypes = types.associate { type ->
        type.name to type.events.mapIndexedNotNull { index, event ->
            event.name?.takeIf { event.type == EventType.BEAT }?.let { SidebarFoundItem(it, CommandTarget.BlockType(type.name, eventIndex = index)) }
        }
    }.filterValues { it.isNotEmpty() },
)

/**
 * These Events of the stand-in type [typeName], by name.
 */
private fun List<EventDefinition>.foundIn(typeName: String) = mapIndexedNotNull { index, event ->
    event.name?.let { SidebarFoundItem(it, CommandTarget.BlockType(typeName, eventIndex = index)) }
}.sortedBy { it.name.lowercase() }

/**
 * The [sidebarFindableOf] the project, worked out again only when it changes.
 */
@Composable
internal fun rememberSidebarFindable(types: List<BlockTypeDefinition>, vocabulary: ProjectVocabulary): SidebarFindable = remember(types, vocabulary) { sidebarFindableOf(types, vocabulary) }

/**
 * A row of a tree, or when there is a [found] one, what the sidebar's filter found inside that row's item.
 */
internal class FolderTreeRowOrFound(
    val row: FolderTreeRow,
    val found: SidebarFoundItem? = null,
) {
    val depth get() = if (found == null) row.depth else row.depth + 1

    fun rowKey(groupKey: String) = row.rowKey(groupKey).let { found?.rowKey(it) ?: it }
}

/**
 * These rows, each item followed by what the sidebar's filter found inside it ([foundIn], by the items' names).
 */
internal fun List<FolderTreeRow>.withFound(foundIn: Map<String, List<SidebarFoundItem>>): List<FolderTreeRowOrFound> = flatMap { row ->
    listOf(FolderTreeRowOrFound(row)) + (row as? FolderTreeRow.Item)?.let { foundIn[it.name] }.orEmpty().map { FolderTreeRowOrFound(row, it) }
}

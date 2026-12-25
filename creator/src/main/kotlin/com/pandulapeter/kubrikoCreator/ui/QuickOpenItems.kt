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

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.foundation.NameMatch
import com.pandulapeter.kubrikoCreator.foundation.NameMatching
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.screenplay.Mention
import com.pandulapeter.kubrikoCreator.ui.screenplay.mentionCandidatesOf

/**
 * Something quick open offers: [title] is what it is found by, [detail] where it is when the title alone doesn't say.
 */
internal data class QuickOpenItem(
    val title: String,
    val detail: String?,
    val target: QuickOpenTarget,
)

/**
 * What choosing a [QuickOpenItem] opens.
 */
internal sealed interface QuickOpenTarget {

    /**
     * A type, Scene, page, document, sprite, font, sound, music, Kotlin, or other text file.
     */
    data class File(
        val mention: Mention,
    ) : QuickOpenTarget

    /**
     * A Property, by the type declaring it.
     */
    data class Property(
        val type: String,
        val isOfManagerType: Boolean,
        val name: String,
    ) : QuickOpenTarget

    /**
     * A custom Event, by its name.
     */
    data class CustomEvent(
        val name: String,
    ) : QuickOpenTarget

    /**
     * A member of the cast, by its name.
     */
    data class CastMember(
        val name: String,
    ) : QuickOpenTarget

    /**
     * A conversation, by its index among them.
     */
    data class Conversation(
        val index: Int,
    ) : QuickOpenTarget

    /**
     * A beat of the story, by its storyline and its Event's index there.
     */
    data class Beat(
        val storyline: String,
        val eventIndex: Int,
    ) : QuickOpenTarget

    /**
     * A custom Block, by the type declaring it and its Event's index there.
     */
    data class CustomBlock(
        val type: String,
        val isOfManagerType: Boolean,
        val eventIndex: Int,
    ) : QuickOpenTarget
}

/**
 * A [QuickOpenItem] that matches what is typed, with the letters of its title that matched.
 */
internal data class QuickOpenMatch(
    val item: QuickOpenItem,
    val titleRanges: List<IntRange>,
)

/**
 * Everything quick open offers, in the order the sidebar shows it: the types, the Scenes, the pages, the documents, the
 * files, and then every type's own Properties, then its own custom Blocks or beats, and last the project's custom Events, the
 * members of its cast, and its conversations.
 */
internal fun quickOpenItemsOf(
    blockTypes: List<BlockTypeDefinition>,
    resources: Map<ResourceGroup, List<ProjectResource>>,
    pageNames: List<String>,
    customEvents: List<CustomEventDefinition> = emptyList(),
    cast: List<CastMemberDefinition> = emptyList(),
    conversations: List<EventDefinition> = emptyList(),
): List<QuickOpenItem> = mentionCandidatesOf(blockTypes, resources, pageNames, pagePath = "").map { candidate ->
    QuickOpenItem(candidate.title, candidate.detail, QuickOpenTarget.File(candidate.mention))
} + resources[ResourceGroup.OTHER].orEmpty().filter { isCode(it.relativePath) }.sortedBy { it.relativePath }.map { file ->
    QuickOpenItem(file.name, file.relativePath.substringBeforeLast('/', "").ifEmpty { null }, QuickOpenTarget.File(Mention.of(file.relativePath)))
} + blockTypes.sortedBy { it.name.lowercase() }.flatMap { type ->
    type.properties.map { property ->
        QuickOpenItem(property.name, type.name, QuickOpenTarget.Property(type.name, type is ManagerTypeDefinition, property.name))
    } + type.events.mapIndexedNotNull { index, event ->
        val target = when {
            event.type.isCustomBlock -> QuickOpenTarget.CustomBlock(type.name, type is ManagerTypeDefinition, index)
            event.type == EventType.BEAT -> QuickOpenTarget.Beat(type.name, index)
            else -> null
        }
        event.name?.let { name -> target?.let { QuickOpenItem(name, type.name, it) } }
    }
} + customEvents.sortedBy { it.name.lowercase() }.map { QuickOpenItem(it.name, null, QuickOpenTarget.CustomEvent(it.name)) } +
    cast.sortedBy { it.name.lowercase() }.map { QuickOpenItem(it.name, null, QuickOpenTarget.CastMember(it.name)) } +
    conversations.withIndex().sortedBy { it.value.name.orEmpty().lowercase() }.map { (index, conversation) -> QuickOpenItem(conversation.name.orEmpty(), null, QuickOpenTarget.Conversation(index)) }

/**
 * The [items] matching [query], at most [limit] of them: those whose title matches ([NameMatching]) the closest first,
 * then those only whose detail does, otherwise in their order. A blank query matches the first [limit] items.
 */
internal fun quickOpenMatchesOf(query: String, items: List<QuickOpenItem>, limit: Int = QUICK_OPEN_LIMIT): List<QuickOpenMatch> {
    if (query.isBlank()) return items.take(limit).map { QuickOpenMatch(it, emptyList()) }
    val byTitle = ArrayList<Pair<QuickOpenItem, NameMatch>>()
    val byDetail = ArrayList<Pair<QuickOpenItem, NameMatch>>()
    items.forEach { item ->
        val titleMatch = NameMatching.match(item.title, query)
        when {
            titleMatch != null -> byTitle += item to titleMatch
            else -> item.detail?.let { NameMatching.match(it, query) }?.let { byDetail += item to it }
        }
    }
    byTitle.sortBy { it.second }
    byDetail.sortBy { it.second }
    return byTitle.map { (item, match) -> QuickOpenMatch(item, match.ranges) }.plus(byDetail.map { (item, _) -> QuickOpenMatch(item, emptyList()) }).take(limit)
}

/**
 * How many matches quick open lists at most: enough to scroll through, few enough to read.
 */
internal const val QUICK_OPEN_LIMIT = 50

/**
 * The row of [matches] to light: the one of [litTarget] (where the arrows moved), wherever the list now has it, or the
 * closest match when nothing was chosen or the list no longer has it, so a list changing underneath never lights
 * another item at the same place.
 */
internal fun litIndexOf(matches: List<QuickOpenMatch>, litTarget: QuickOpenTarget?): Int =
    litTarget?.let { target -> matches.indexOfFirst { it.item.target == target }.takeIf { it >= 0 } } ?: 0

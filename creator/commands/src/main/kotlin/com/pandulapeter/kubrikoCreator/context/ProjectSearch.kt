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

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.foundation.TextSnippet
import kotlinx.coroutines.withContext

/**
 * Finds a query in the project's texts, for the Search panel: descriptions, Log Blocks and texts set by Blocks, Kotlin
 * Blocks and Kotlin UI, screen texts, and the pages and documents, where they contain it, ignoring case, line by line.
 */
internal object ProjectSearch {

    /**
     * What [query] finds in [types] and [markdown] (each page's and document's text by its path from the project's
     * root): the types' texts in their order, then the Markdown, at most [limit] of them, with how many there are in all, the ones past the limit only
     * counted, so a short query that finds nearly every line builds no more than it lists.
     */
    fun search(
        query: String,
        types: List<BlockTypeDefinition>,
        markdown: Map<String, String>,
        limit: Int,
    ): SearchResults {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return SearchResults(emptyList(), 0)
        val hits = Hits(limit)
        types.forEach { type -> hits.addTextsOf(type, trimmed) }
        markdown.keys.sorted().forEach { path -> hits.addLines(markdown.getValue(path), trimmed, UsagePlace.Markdown(path), SearchHit.Kind.MARKDOWN, isNumbered = true) }
        return SearchResults(hits.listed, hits.total)
    }

    /**
     * The first [limit] hits found, and how many there are in all.
     */
    private class Hits(
        private val limit: Int,
    ) {
        val listed = ArrayList<SearchHit>()
        var total = 0
            private set

        private val isFull get() = listed.size >= limit

        fun addTextsOf(type: BlockTypeDefinition, query: String) {
            type.description?.let { addLines(it, query, UsagePlace.InModel(RelationPlace.Type(type.name)), SearchHit.Kind.DESCRIPTION) }
            type.events.forEachIndexed { eventIndex, event ->
                event.blocks.forEachIndexed { blockIndex, block ->
                    val place = UsagePlace.InModel(RelationPlace.Type(type.name, eventIndex, blockIndex))
                    when (block) {
                        is BlockDefinition.Log -> addLines(block.message, query, place, SearchHit.Kind.BLOCK_TEXT)
                        is BlockDefinition.SetText -> (block.value as? TextValue.Fixed)?.let { addLines(it.text, query, place, SearchHit.Kind.BLOCK_TEXT) }
                        is BlockDefinition.WithActors -> (block.name as? TextValue.Fixed)?.takeIf { block.which == WhichActors.NAMED }?.let { addLines(it.text, query, place, SearchHit.Kind.BLOCK_TEXT) }
                        is BlockDefinition.Kotlin -> addLines(block.code, query, place, SearchHit.Kind.KOTLIN, isNumbered = true)
                        else -> Unit
                    }
                }
            }
            if (type is ManagerTypeDefinition) {
                type.texts.forEachIndexed { index, text -> addLines(text.text, query, UsagePlace.InModel(RelationPlace.Text(type.name, index)), SearchHit.Kind.SCREEN_TEXT) }
                type.kotlinUi?.let { addLines(it, query, UsagePlace.InModel(RelationPlace.KotlinUi(type.name)), SearchHit.Kind.KOTLIN, isNumbered = true) }
            }
        }

        /**
         * A hit for every line of [text] containing [query] ([TextSnippet]), with the line's number when [isNumbered]
         * (for code and Markdown, whose lines mean something).
         */
        fun addLines(text: String, query: String, place: UsagePlace, kind: SearchHit.Kind, isNumbered: Boolean = false) {
            text.lineSequence().forEachIndexed { index, line ->
                if (isFull) {
                    if (line.contains(query, ignoreCase = true)) total++
                } else {
                    TextSnippet.of(line, query)?.let { snippet ->
                        total++
                        listed += SearchHit(place, kind, snippet.text, snippet.ranges, (index + 1).takeIf { isNumbered })
                    }
                }
            }
        }
    }
}

/**
 * What [query] finds in the open project ([ProjectSearch]), at most [limit] hits.
 * Reads the pages and documents, so it runs off the main thread.
 */
internal suspend fun CommandContext.searchProject(query: String, limit: Int): SearchResults {
    val types = blockTypes?.types?.value.orEmpty()
    return withContext(ioDispatcher) {
        ProjectSearch.search(query, types, screenplayTexts().markdown, limit)
    }
}

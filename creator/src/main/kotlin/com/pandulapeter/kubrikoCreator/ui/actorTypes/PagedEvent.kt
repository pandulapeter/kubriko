/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.RuleList
import com.pandulapeter.kubrikoCreator.actors.scopesOf
import com.pandulapeter.kubrikoCreator.actors.sentences.SentenceWriter
import com.pandulapeter.kubrikoCreator.foundation.Phrase
import com.pandulapeter.kubrikoCreator.ui.components.ListItemKeys

/**
 * What a type's page shows of [event]: its [title], and its Blocks with their [keys], which no other Event's have.
 *
 * @param ruleNumbers For each Block, which rule of its group starts with it, or null.
 */
internal class PagedEvent(
    val event: EventDefinition,
    val keys: List<Long>,
    val title: Phrase,
    val sentences: List<Phrase>,
    val scopes: List<BlockScope>,
    val ruleNumbers: List<Int?>,
    val isRecentlyAdded: (key: Long) -> Boolean,
) {
    val nesting: List<BlockNesting> = BlockNesting.of(event.blocks).first
    val endedSections: List<BlockKind?> = endedSectionsOf(event.blocks, nesting)
}

/**
 * The Events of [definition] as its page shows them, only those that change being worked out again.
 */
@Composable
internal fun rememberPagedEvents(definition: BlockTypeDefinition, scope: BlockScope, eventKeys: List<Long>): List<PagedEvent> {
    val keyName = rememberKeyName()
    val paging = remember(definition.name) { EventPaging() }
    return remember(paging, definition, scope, eventKeys, keyName) { paging.pagedEventsOf(definition, scope, eventKeys, keyName) }
}

/**
 * Keeps what was worked out for each Event of a page, and its Blocks' keys, by the Event's own key.
 */
private class EventPaging {
    private class Kept(val number: Long) {
        val blockKeys = ListItemKeys<BlockDefinition>()
        var made: Made? = null
    }

    private data class Input(val event: EventDefinition, val scope: BlockScope, val ruleNumbers: List<Int?>, val keyName: (KeyChoice) -> String)

    private class Made(val input: Input, val paged: PagedEvent)

    private val kept = HashMap<Long, Kept>()
    private var made = 0L

    fun pagedEventsOf(definition: BlockTypeDefinition, scope: BlockScope, eventKeys: List<Long>, keyName: (KeyChoice) -> String): List<PagedEvent> {
        kept.keys.retainAll(eventKeys.toSet())
        val numbers = ruleNumbersOf(definition, scope)
        return definition.events.mapIndexed { index, event ->
            val kept = kept.getOrPut(eventKeys[index]) { Kept(made++) }
            val input = Input(event, scope, numbers[index], keyName)
            kept.made?.takeIf { it.input == input }?.paged ?: pagedOf(input, kept).also { kept.made = Made(input, it) }
        }
    }

    private fun pagedOf(input: Input, kept: Kept): PagedEvent {
        val event = input.event
        val eventScope = input.scope.forEvent(event)
        val scopes = eventScope.scopesOf(event.blocks)
        val writers = HashMap<BlockScope, SentenceWriter>()
        val first = kept.number * KEYS_PER_EVENT
        return PagedEvent(
            event = event,
            keys = kept.blockKeys.update(event.blocks).map { first + it },
            title = SentenceWriter(eventScope, input.keyName).headingOf(event),
            sentences = event.blocks.mapIndexed { index, block -> writers.getOrPut(scopes[index]) { SentenceWriter(scopes[index], input.keyName) }.sentenceOf(block) },
            scopes = scopes,
            ruleNumbers = input.ruleNumbers,
            isRecentlyAdded = { key -> kept.blockKeys.isRecentlyAdded(key - first) },
        )
    }

    /**
     * For each Block of each Event of [definition], which rule of its group starts with it.
     */
    private fun ruleNumbersOf(definition: BlockTypeDefinition, scope: BlockScope): List<List<Int?>> {
        val numbers = definition.events.map { arrayOfNulls<Int>(it.blocks.size) }
        if (definition is ActorTypeDefinition) {
            RuleList.of(definition, scope.family).forEach { group -> group.rules.forEachIndexed { index, rule -> numbers[rule.eventIndex][rule.blocks.first] = index + 1 } }
        }
        return numbers.map { it.asList() }
    }

    private companion object {
        const val KEYS_PER_EVENT = 1L shl 32
    }
}

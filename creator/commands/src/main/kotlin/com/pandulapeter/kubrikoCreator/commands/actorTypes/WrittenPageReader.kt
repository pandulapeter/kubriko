/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.CustomBlockSignature
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.NoteBlock
import com.pandulapeter.kubrikoCreator.actors.asNewWith
import com.pandulapeter.kubrikoCreator.actors.opensSection
import com.pandulapeter.kubrikoCreator.actors.scopeAfter
import com.pandulapeter.kubrikoCreator.actors.sentences.SentenceReader
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * Reads a page of sentences into the Events and Blocks of [definition], line by line. A line that is the sentence of no Block
 * that can be where it is becomes a note, so what is read can be added as it is ([InsertWritten]).
 *
 * @param scope What the type's Blocks can refer to.
 * @param keyName What a key is called.
 */
public class WrittenPageReader(
    private val definition: BlockTypeDefinition,
    private val scope: BlockScope,
    private val keyName: (KeyChoice) -> String,
) {
    /**
     * Reads [text], whose lines before its first heading go to [gap] of [into], or nowhere without one.
     *
     * @param choices Which of its choices ([WrittenPage.Line.choices]) each line is, the first unless said otherwise.
     */
    public fun read(text: String, into: EventDefinition?, gap: Int, choices: Map<Int, Int> = emptyMap()): WrittenPage {
        val all = linesOf(text)
        val lines = all.filter { it.number < MAXIMUM_LINES }
        val firstEvent = into ?: EventDefinition(EventType.EVERY_FRAME)
        val blocksBefore = into?.blocks.orEmpty().take(gap)
        val sources = WrittenHeadings(scope, scope.forEvent(firstEvent).scopeAfter(blocksBefore), keyName).partsOf(lines)
        val events = sources.mapNotNull { it.event }
        val partReader = PartReader(scope.knowing(events), choices)
        val before = mutableListOf<EventDefinition>()
        val parts = sources.map { source ->
            if (source.event == null && source.heading != null) return@map unreadPart(source)
            val event = source.event ?: return@map partReader.read(source, firstEvent, blocksBefore, problem = null)
            val problem = validateEvent(event, partReader.scope, otherCustomBlockNames = emptyList()) ?: validateOneRoutinePerState(event, definition.events.filterNot { it.type == EventType.ROUTINE } + before, definition.name)
            if (problem == null) before += event
            partReader.read(source, event, emptyList(), problem)
        }
        return WrittenPage(parts, isCut = lines.size < all.size)
    }

    /**
     * The lines of [text] that aren't empty, one more than are read if there are more.
     */
    private fun linesOf(text: String): List<WrittenSourceLine> {
        val lines = text.lineSequence().take(MAXIMUM_LINES + 1).withIndex()
            .map { (number, line) -> WrittenScript.Line(number, line.takeWhile(Char::isWhitespace).sumOf { if (it == '\t') TAB_WIDTH else 1 }, line.trim().replace(LIST_MARKER, "").trim()) }
            .filter { it.text.isNotEmpty() }
            .toList()
            .let { if (definition.name == Conversations.TYPE_NAME) WrittenScript.withCuesJoined(it, scope) else it }
        return lines.mapIndexed { index, line -> WrittenSourceLine(line.number, line.indent, line.text, holdsLines = line.indent < (lines.getOrNull(index + 1)?.indent ?: 0)) }
    }

    /**
     * What is under a heading of nothing the type can have: left out, since it belongs to no other Event either.
     */
    private fun unreadPart(source: WrittenSourcePart) = WrittenPage.Part(
        event = null,
        heading = source.heading,
        problem = Rejection(CommandProblem.WRITTEN_HEADING_UNKNOWN, definition.name),
        lines = source.lines.map { WrittenPage.Line(it.number, it.text, depth = 0, NoteBlock(it.text), isNote = false) },
        blocks = emptyList(),
    )

    /**
     * This scope with what [events] add to the type: the custom Blocks, routines, Timers, beats, and conversations their Blocks may name.
     */
    private fun BlockScope.knowing(events: List<EventDefinition>) = copy(
        customBlocks = customBlocks + events.filter { event -> event.type == EventType.CUSTOM_BLOCK && customBlocks.none { it.name == event.name } }.distinctBy { it.name }
            .map { CustomBlockSignature(owner = typeName, name = it.name.orEmpty(), parameters = it.parameters, description = it.description) },
        routineNames = (routineNames + events.mapNotNull { it.routine }).distinct(),
        timerNames = (timerNames + events.mapNotNull { it.timer }).distinct(),
        managerTypes = events.filter { it.type == EventType.BEAT }.let { beats -> if (beats.isEmpty()) managerTypes else managerTypes.map { if (it.name == typeName) it.copy(events = it.events + beats) else it } },
        conversations = Conversations.partnersOf(events.filter { it.type == EventType.CONVERSATION }) + conversations,
    )

    private inner class PartReader(val scope: BlockScope, private val choices: Map<Int, Int>) {
        private val readers = HashMap<BlockScope, SentenceReader>()

        private fun readerIn(scope: BlockScope) = readers.getOrPut(scope) { SentenceReader(scope, keyName) }

        /**
         * Reads the lines of [source], which come after the Blocks [before] them in [event]. A conversation goes to sections written
         * further down, which are looked for first; where one of them turns out to be none, what goes to it is a note.
         */
        fun read(source: WrittenSourcePart, event: EventDefinition, before: List<BlockDefinition>, problem: Rejection?): WrittenPage.Part {
            if (event.type != EventType.CONVERSATION) return read(source, event, before, problem, sections = emptyList())
            val reader = readerIn(scope.forEvent(event).scopeAfter(before))
            val written = source.lines.flatMap { it.readBy(reader) }.filterIsInstance<ConversationBlock.Section>()
            val there = event.blocks.filterIsInstance<ConversationBlock.Section>()
            val part = read(source, event, before, problem, written + there)
            val found = (part.blocks.filterIsInstance<ConversationBlock.Section>() + there).distinct()
            return if (part.blocks.all { it !is ConversationBlock.GoToSection || it.name.isEmpty() || ConversationBlock.Section(it.name) in found }) part else read(source, event, before, problem, found)
        }

        private fun read(source: WrittenSourcePart, event: EventDefinition, before: List<BlockDefinition>, problem: Rejection?, sections: List<ConversationBlock.Section>): WrittenPage.Part {
            val nesting = WrittenSections(hasEnds = source.lines.any { it.isEnd }, isIndented = source.lines.any { it.holdsLines })
            val eventReader = readerIn(scope.forEvent(event).scopeAfter(before))
            val outline = WrittenOutline.of(source.lines) { line -> line.opensSectionReadBy(eventReader) }
            val blocks = mutableListOf<BlockDefinition>()
            val lines = mutableListOf<WrittenPage.Line>()
            source.lines.forEachIndexed { index, line ->
                repeat(nesting.endedBefore(line)) { blocks += BlockDefinition.End }
                if (line.isEnd) {
                    val ended = nesting.end()
                    repeat(ended.count { it }) { blocks += BlockDefinition.End }
                    if (ended.lastOrNull() == true) {
                        lines += WrittenPage.Line(line.number, line.text, nesting.depth, BlockDefinition.End, isNote = false)
                    }
                    return@forEachIndexed
                }
                val readings = if (nesting.isUnread) emptyList() else readingsOf(line, event, before + blocks, nesting, sections)
                val block = readings.getOrNull(choices[line.number] ?: 0) ?: readings.firstOrNull()
                val isElse = block == BlockDefinition.Else || (nesting.isUnread && nesting.takesElse && line.isElse)
                val depth = if (isElse) nesting.depth - 1 else nesting.depth
                blocks += block ?: NoteBlock(line.text)
                lines += WrittenPage.Line(line.number, line.text, depth, blocks.last(), isNote = block == null, choices = readings.takeIf { it.size > 1 }.orEmpty())
                when {
                    isElse -> nesting.goOnAsElse()
                    block != null && block.opensSection -> nesting.open(line, outline.hasEnd(index), isIf = block is BlockDefinition.If)
                    block != null -> if (outline.hasEnd(index)) nesting.openForItsEnd(line)
                    else -> nesting.openUnread(line, outline.hasEnd(index))
                }
            }
            repeat(nesting.endAll()) { blocks += BlockDefinition.End }
            return WrittenPage.Part(source.event?.asNewWith(blocks), source.heading, problem, lines, blocks)
        }

        /**
         * The Blocks [line] is the sentence of that can be after [blocks] in [event], which has [sections] too.
         */
        private fun readingsOf(line: WrittenSourceLine, event: EventDefinition, blocks: List<BlockDefinition>, nesting: WrittenSections, sections: List<ConversationBlock.Section>): List<BlockDefinition> =
            line.readBy(readerIn(scope.forEvent(event).scopeAfter(blocks))).filter { block ->
                val after = if (block is ConversationBlock.GoToSection) sections else emptyList()
                if (block == BlockDefinition.Else) nesting.takesElse else validateBlocks(event.asNewWith(blocks + block + after), listOf(blocks.size), scope) == null
            }
    }

    public companion object {
        /**
         * How many lines of a text are read.
         */
        public const val MAXIMUM_LINES: Int = 500
        private const val TAB_WIDTH = 4

        /**
         * What a list or a heading starts its lines with in Markdown and plain text.
         */
        private val LIST_MARKER = Regex("^(?:#+|[-*•–]|[0-9]+[.)])\\s+")
    }
}

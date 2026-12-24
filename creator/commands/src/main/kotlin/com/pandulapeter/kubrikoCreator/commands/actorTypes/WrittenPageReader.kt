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
            .map { (number, line) -> Triple(number, line.takeWhile(Char::isWhitespace).sumOf { if (it == '\t') TAB_WIDTH else 1 }, line.trim().replace(LIST_MARKER, "").trim()) }
            .filter { (_, _, line) -> line.isNotEmpty() }
            .toList()
        return lines.mapIndexed { index, (number, indent, line) -> WrittenSourceLine(number, indent, line, holdsLines = indent < (lines.getOrNull(index + 1)?.second ?: 0)) }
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
     * This scope with what [events] add to the type: the custom Blocks, routines, and Timers their Blocks may name.
     */
    private fun BlockScope.knowing(events: List<EventDefinition>) = copy(
        customBlocks = customBlocks + events.filter { event -> event.type == EventType.CUSTOM_BLOCK && customBlocks.none { it.name == event.name } }.distinctBy { it.name }
            .map { CustomBlockSignature(owner = typeName, name = it.name.orEmpty(), parameters = it.parameters, description = it.description) },
        routineNames = (routineNames + events.mapNotNull { it.routine }).distinct(),
        timerNames = (timerNames + events.mapNotNull { it.timer }).distinct(),
    )

    private inner class PartReader(val scope: BlockScope, private val choices: Map<Int, Int>) {
        private val readers = HashMap<BlockScope, SentenceReader>()

        private fun readerIn(scope: BlockScope) = readers.getOrPut(scope) { SentenceReader(scope, keyName) }

        /**
         * Reads the lines of [source], which come after the Blocks [before] them in [event].
         */
        fun read(source: WrittenSourcePart, event: EventDefinition, before: List<BlockDefinition>, problem: Rejection?): WrittenPage.Part {
            val sections = WrittenSections(hasEnds = source.lines.any { it.isEnd }, isIndented = source.lines.any { it.holdsLines })
            val eventReader = readerIn(scope.forEvent(event).scopeAfter(before))
            val outline = WrittenOutline.of(source.lines) { line -> line.opensSectionReadBy(eventReader) }
            val blocks = mutableListOf<BlockDefinition>()
            val lines = mutableListOf<WrittenPage.Line>()
            source.lines.forEachIndexed { index, line ->
                repeat(sections.endedBefore(line)) { blocks += BlockDefinition.End }
                if (line.isEnd) {
                    val ended = sections.end()
                    repeat(ended.count { it }) { blocks += BlockDefinition.End }
                    if (ended.lastOrNull() == true) {
                        lines += WrittenPage.Line(line.number, line.text, sections.depth, BlockDefinition.End, isNote = false)
                    }
                    return@forEachIndexed
                }
                val readings = if (sections.isUnread) emptyList() else readingsOf(line, event, before + blocks, sections)
                val block = readings.getOrNull(choices[line.number] ?: 0) ?: readings.firstOrNull()
                val isElse = block == BlockDefinition.Else || (sections.isUnread && sections.takesElse && line.isElse)
                val depth = if (isElse) sections.depth - 1 else sections.depth
                blocks += block ?: NoteBlock(line.text)
                lines += WrittenPage.Line(line.number, line.text, depth, blocks.last(), isNote = block == null, choices = readings.takeIf { it.size > 1 }.orEmpty())
                when {
                    isElse -> sections.goOnAsElse()
                    block != null && block.opensSection -> sections.open(line, outline.hasEnd(index), isIf = block is BlockDefinition.If)
                    block != null -> if (outline.hasEnd(index)) sections.openForItsEnd(line)
                    else -> sections.openUnread(line, outline.hasEnd(index))
                }
            }
            repeat(sections.endAll()) { blocks += BlockDefinition.End }
            return WrittenPage.Part(source.event?.asNewWith(blocks), source.heading, problem, lines, blocks)
        }

        /**
         * The Blocks [line] is the sentence of that can be after [blocks] in [event].
         */
        private fun readingsOf(line: WrittenSourceLine, event: EventDefinition, blocks: List<BlockDefinition>, sections: WrittenSections): List<BlockDefinition> =
            line.readBy(readerIn(scope.forEvent(event).scopeAfter(blocks))).filter { block ->
                if (block == BlockDefinition.Else) sections.takesElse else validateBlocks(event.asNewWith(blocks + block), listOf(blocks.size), scope) == null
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

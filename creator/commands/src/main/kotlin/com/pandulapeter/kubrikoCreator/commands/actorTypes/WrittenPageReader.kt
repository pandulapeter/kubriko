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
import com.pandulapeter.kubrikoCreator.actors.sentences.BlockPhrase
import com.pandulapeter.kubrikoCreator.actors.sentences.EventPhrase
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
    private class SourceLine(val number: Int, val indent: Int, val text: String)

    /**
     * The lines under [heading], which is that of [event], or of nothing the type can have.
     */
    private class SourcePart(val event: EventDefinition?, val heading: String?, val lines: MutableList<SourceLine> = mutableListOf())

    /**
     * Reads [text], whose lines before its first heading go to [gap] of [into], or nowhere without one.
     *
     * @param choices Which of its choices ([WrittenPage.Line.choices]) each line is, the first unless said otherwise.
     */
    public fun read(text: String, into: EventDefinition?, gap: Int, choices: Map<Int, Int> = emptyMap()): WrittenPage {
        val all = text.lineSequence().take(MAXIMUM_LINES + 1).mapIndexedNotNull(::sourceLineOf).toList()
        val lines = all.filter { it.number < MAXIMUM_LINES }
        val sources = partsOf(lines, into)
        val events = sources.mapNotNull { it.event }
        val partReader = PartReader(scope.knowing(events), choices)
        val before = mutableListOf<EventDefinition>()
        val parts = sources.map { source ->
            if (source.event == null && source.heading != null) return@map unreadPart(source)
            val event = source.event ?: return@map partReader.read(source, into ?: EventDefinition(EventType.EVERY_FRAME), into?.blocks.orEmpty().take(gap), problem = null)
            val problem = validateEvent(event, partReader.scope, otherCustomBlockNames = emptyList()) ?: validateOneRoutinePerState(event, definition.events.filterNot { it.type == EventType.ROUTINE } + before, definition.name)
            if (problem == null) before += event
            partReader.read(source, event, emptyList(), problem)
        }
        return WrittenPage(parts, isCut = lines.size < all.size)
    }

    private fun sourceLineOf(number: Int, line: String): SourceLine? {
        val indent = line.takeWhile(Char::isWhitespace).sumOf { if (it == '\t') TAB_WIDTH else 1 }
        val text = line.trim().replace(LIST_MARKER, "").trim()
        return if (text.isEmpty()) null else SourceLine(number, indent, text)
    }

    /**
     * What is under a heading of nothing the type can have: left out, since it belongs to no other Event either.
     */
    private fun unreadPart(source: SourcePart) = WrittenPage.Part(
        event = null,
        heading = source.heading,
        problem = Rejection(CommandProblem.WRITTEN_HEADING_UNKNOWN, definition.name),
        lines = source.lines.map { WrittenPage.Line(it.number, it.text, depth = 0, NoteBlock(it.text), isNote = false) },
        blocks = emptyList(),
    )

    private fun partsOf(lines: List<SourceLine>, into: EventDefinition?): List<SourcePart> {
        val reader = SentenceReader(scope, keyName)
        val leastIndent = lines.minOfOrNull { it.indent } ?: 0
        // Only what isn't indented can be a heading, as nothing on a page holds an Event.
        val headings = lines.map { line -> if (line.indent == leastIndent) reader.readHeading(line.text.trimEnd(':')) else null }
        val holdsLines = lines.indices.map { lines[it].indent < (lines.getOrNull(it + 1)?.indent ?: 0) }
        val areHeadingsIndented = headings.indices.any { headings[it] != null && holdsLines[it] }
        val parts = mutableListOf<SourcePart>()
        lines.forEachIndexed { index, line ->
            val event = headings[index]
            val isUnread = event == null && line.indent == leastIndent && line.text.looksLikeHeading(holdsLines[index], areHeadingsIndented) &&
                SentenceReader(scope.forEvent(parts.lastOrNull()?.event ?: into ?: EventDefinition(EventType.EVERY_FRAME)), keyName).readLine(line.text).isEmpty()
            when {
                event != null || isUnread -> parts += SourcePart(event, line.text)
                parts.isEmpty() -> parts += SourcePart(event = null, heading = null, lines = mutableListOf(line))
                else -> parts.last().lines += line
            }
        }
        return parts
    }

    /**
     * Whether what can't be read as a heading was meant as one: it starts as the headings about something that happens do, or it
     * [holdsLines], as the page's own headings do ([areHeadingsIndented]) or starting as one.
     */
    private fun String.looksLikeHeading(holdsLines: Boolean, areHeadingsIndented: Boolean): Boolean = firstWord.let { word ->
        word in HAPPENING_STARTS || (holdsLines && (word in HEADING_STARTS || (areHeadingsIndented && word !in SECTION_STARTS)))
    }

    /**
     * What [line] can be, with or without the colon it ends in.
     */
    private fun SentenceReader.readLine(line: String): List<BlockDefinition> = read(line).ifEmpty { if (line.endsWith(':')) read(line.trimEnd(':')) else emptyList() }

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

        /**
         * Reads the lines of [source], which come after the Blocks [before] them in [event].
         */
        fun read(source: SourcePart, event: EventDefinition, before: List<BlockDefinition>, problem: Rejection?): WrittenPage.Part {
            val sections = Sections(hasEnds = source.lines.any { it.text.isEnd })
            val blocks = mutableListOf<BlockDefinition>()
            val lines = mutableListOf<WrittenPage.Line>()
            source.lines.forEachIndexed { index, line ->
                repeat(sections.endedBefore(line.indent, isElse = line.text.isElse, isEnd = line.text.isEnd)) { blocks += BlockDefinition.End }
                if (line.text.isEnd) {
                    if (sections.end()) {
                        blocks += BlockDefinition.End
                        lines += WrittenPage.Line(line.number, line.text, sections.depth, BlockDefinition.End, isNote = false)
                    }
                    return@forEachIndexed
                }
                val readings = if (sections.isUnread) emptyList() else readingsOf(line.text, event, before + blocks, sections)
                val block = readings.getOrNull(choices[line.number] ?: 0) ?: readings.firstOrNull()
                val isElse = block == BlockDefinition.Else || (sections.isUnread && sections.takesElse && line.text.isElse)
                val depth = if (isElse) sections.depth - 1 else sections.depth
                blocks += block ?: NoteBlock(line.text)
                lines += WrittenPage.Line(line.number, line.text, depth, blocks.last(), isNote = block == null, choices = readings.takeIf { it.size > 1 }.orEmpty())
                val holdsLines = line.indent < (source.lines.getOrNull(index + 1)?.indent ?: 0)
                when {
                    isElse -> sections.goOnAsElse()
                    block != null -> if (block.opensSection) sections.open(line.indent, isIf = block is BlockDefinition.If)
                    else -> sections.openUnread(line.indent, line.text.firstWord, holdsLines)
                }
            }
            repeat(sections.endAll()) { blocks += BlockDefinition.End }
            return WrittenPage.Part(source.event?.asNewWith(blocks), source.heading, problem, lines, blocks)
        }

        /**
         * The Blocks [text] is the sentence of that can be after [blocks] in [event].
         */
        private fun readingsOf(text: String, event: EventDefinition, blocks: List<BlockDefinition>, sections: Sections): List<BlockDefinition> {
            val lineScope = scope.forEvent(event).scopeAfter(blocks)
            return readers.getOrPut(lineScope) { SentenceReader(lineScope, keyName) }.readLine(text).filter { block ->
                if (block == BlockDefinition.Else) sections.takesElse else validateBlocks(event.asNewWith(blocks + block), listOf(blocks.size), scope) == null
            }
        }
    }

    /**
     * The sections open where a line is. Without any end written ([hasEnds]), a line no further in than the one that opened a section
     * ends it. One opened by a line that is no Block ([isUnread]) holds only notes, since what is in it would run whatever that line
     * said.
     */
    private class Sections(private val hasEnds: Boolean) {
        /**
         * @param isIndented Whether only the lines being further in tell that they are in it.
         */
        private class Section(val indent: Int, var takesElse: Boolean, val isUnread: Boolean = false, val isIndented: Boolean = false)

        private val open = ArrayDeque<Section>()
        val depth get() = open.size
        val takesElse get() = open.lastOrNull()?.takesElse == true
        val isUnread get() = open.lastOrNull()?.isUnread == true

        /**
         * Ends the sections a line at [indent] is no longer in, returning how many of them Blocks opened. An else goes on with the one
         * it is as far in as, and an end ends that one itself.
         */
        fun endedBefore(indent: Int, isElse: Boolean, isEnd: Boolean): Int {
            var ended = 0
            while (true) {
                val last = open.lastOrNull() ?: break
                val isKept = indent > last.indent || (indent == last.indent && ((isElse && last.takesElse) || (hasEnds && isEnd)))
                if (isKept || (hasEnds && !last.isIndented)) break
                if (end()) ended++
            }
            return ended
        }

        fun open(indent: Int, isIf: Boolean) {
            open.addLast(Section(indent, takesElse = isIf))
        }

        /**
         * Opens a section for a line that is no Block, starting with [firstWord], if it [holdsLines] or starts as one that would.
         */
        fun openUnread(indent: Int, firstWord: String, holdsLines: Boolean) {
            val isWritten = hasEnds && firstWord in SECTION_STARTS
            if (holdsLines || isWritten) open.addLast(Section(indent, takesElse = firstWord == IF, isUnread = true, isIndented = !isWritten))
        }

        fun goOnAsElse() {
            open.last().takesElse = false
        }

        /**
         * Ends the last section, returning whether a Block opened it.
         */
        fun end(): Boolean = open.removeLastOrNull()?.isUnread == false

        fun endAll(): Int = open.count { !it.isUnread }.also { open.clear() }
    }

    private val String.isEnd get() = trimEnd('.').equals(END, ignoreCase = true)
    private val String.isElse get() = trimEnd('.', ':').lowercase() in ELSES
    private val String.firstWord get() = wordStarting(this)

    public companion object {
        /**
         * How many lines of a text are read.
         */
        public const val MAXIMUM_LINES: Int = 500
        private const val TAB_WIDTH = 4
        private val END = BlockPhrase.END.english
        private val ELSES = setOf(BlockPhrase.ELSE.english.lowercase(), "else")
        private val IF = wordStarting(BlockPhrase.IF.english)

        /**
         * What the sentences of the Blocks opening a section start with.
         */
        private val SECTION_STARTS = listOf(BlockPhrase.IF, BlockPhrase.WHEN, BlockPhrase.REPEAT, BlockPhrase.WITH_EVERY).mapTo(HashSet()) { wordStarting(it.english) }
        private val HEADING_STARTS = (EventPhrase.entries - EventPhrase.WHILE_IN_STATE).mapTo(HashSet()) { wordStarting(it.english) }

        /**
         * What the headings about something that happens start with, which hardly anything else on a page does.
         */
        private val HAPPENING_STARTS = listOf(EventPhrase.GAME_STARTED, EventPhrase.KEY_HELD).mapTo(HashSet()) { wordStarting(it.english) }

        private fun wordStarting(text: String) = text.substringBefore(' ').trimEnd(':', ',').lowercase()

        /**
         * What a list or a heading starts its lines with in Markdown and plain text.
         */
        private val LIST_MARKER = Regex("^(?:#+|[-*•–]|[0-9]+[.)])\\s+")
    }
}

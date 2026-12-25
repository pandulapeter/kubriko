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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.ConversationNaming
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.CustomBlockSignature
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.NoteBlock
import com.pandulapeter.kubrikoCreator.actors.asNewWith
import com.pandulapeter.kubrikoCreator.actors.opensSection
import com.pandulapeter.kubrikoCreator.actors.scopeAfter
import com.pandulapeter.kubrikoCreator.actors.sentences.ScriptSpeakers
import com.pandulapeter.kubrikoCreator.actors.sentences.SentenceReader
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.conversations.validateFitting

/**
 * Reads a page of sentences into the Events and Blocks of [definition], line by line. A line that is the sentence of no Block
 * that can be where it is becomes a note, so what is read can be added as it is ([InsertWritten]).
 *
 * @param scope What the type's Blocks can refer to.
 * @param keyName What a key is called.
 * @param newCast The members of the cast that are added with what is read, who speak in it as those there are do.
 */
public class WrittenPageReader(
    private val definition: BlockTypeDefinition,
    scope: BlockScope,
    private val keyName: (KeyChoice) -> String,
    private val newCast: List<CastMemberDefinition> = emptyList(),
) {
    private val projectScope = scope
    private val scope = if (newCast.isEmpty()) scope else scope.copy(family = scope.family?.withCast(newCast))

    /**
     * Whether it is a conversation, or several, that are read, which scripts written elsewhere are pasted into.
     */
    private val isScript = definition.name == Conversations.TYPE_NAME

    /**
     * Reads [text], whose lines before its first heading go to [gap] of [into], or without one, into a conversation of their own
     * where that is what is read, and nowhere elsewhere.
     *
     * @param choices Which of its choices ([WrittenPage.Line.choices]) each line is, the first unless said otherwise.
     */
    public fun read(text: String, into: EventDefinition?, gap: Int, choices: Map<Int, Int> = emptyMap()): WrittenPage {
        val firstEvent = into ?: EventDefinition(if (isScript) EventType.CONVERSATION else EventType.EVERY_FRAME)
        val lines = linesOf(text, firstEvent)
        val blocksBefore = into?.blocks.orEmpty().take(gap)
        val sources = WrittenHeadings(scope, scope.forEvent(firstEvent).scopeAfter(blocksBefore), keyName).partsOf(lines)
            .let { if (isScript && into == null) it.withFirstConversation() else it }
        val events = sources.mapNotNull { it.event }
        val partReader = PartReader(scope.knowing(events), choices)
        val before = mutableListOf<EventDefinition>()
        val parts = sources.map { source ->
            if (source.event == null && source.heading != null) return@map unreadPart(source)
            val event = source.event ?: return@map partReader.read(source, firstEvent, blocksBefore, problem = null)
            val problem = validateFitting(definition.name, listOf(event.type)) ?: validateEvent(event, partReader.scope, otherCustomBlockNames = emptyList()) ?: validateOneRoutinePerState(event, definition.events.filterNot { it.type == EventType.ROUTINE } + before, definition.name)
            if (problem == null) before += event
            partReader.read(source, event, emptyList(), problem)
        }
        return WrittenPage(parts, isCut = text.lineSequence().drop(MAXIMUM_LINES).any(String::isNotBlank), speakers = if (isScript) speakersIn(parts) else emptyList(), newCast)
    }

    private fun ActorTypeFamily.withCast(added: List<CastMemberDefinition>) = ActorTypeFamily(projectScope.actorTypeNames.mapNotNull { definitionOf(it) }, cast.values + added)

    /**
     * These parts with what is before the first heading as a conversation too, called what no other here is.
     */
    private fun List<WrittenSourcePart>.withFirstConversation() = map { part ->
        if (part.event != null || part.heading != null) return@map part
        val name = ConversationNaming.freeName(ConversationNaming.DEFAULT_NAME, (definition.events + mapNotNull { it.event }).mapNotNull { it.name })
        WrittenSourcePart(EventDefinition(EventType.CONVERSATION, name = name), heading = null, part.lines)
    }

    /**
     * Who speaks in the lines of [parts] that would be somebody's if the project's cast had them.
     */
    private fun speakersIn(parts: List<WrittenPage.Part>): List<String> = parts.filter { it.problem == null }.flatMap { it.lines }
        .filter { it.isNote || it.block is ConversationBlock.Say }
        .mapNotNull { line -> ScriptSpeakers.unknownCueIn(line.text, projectScope)?.takeIf { it.said.isNotEmpty() }?.speaker }
        .distinctBy { it.lowercase() }

    /**
     * The lines of [text] that aren't empty, as far as they are read, those before a heading being in [firstEvent].
     */
    private fun linesOf(text: String, firstEvent: EventDefinition): List<WrittenSourceLine> {
        val lines = text.lineSequence().take(MAXIMUM_LINES).withIndex()
            .map { (number, line) -> lineOf(number, line) }
            .filter { it.text.isNotEmpty() }
            .toList()
            .let { if (isScript) withCuesJoined(it, firstEvent) else it }
        return lines.mapIndexed { index, line -> WrittenSourceLine(line.number, line.indent, line.text, holdsLines = line.indent < (lines.getOrNull(index + 1)?.indent ?: 0)) }
    }

    private fun lineOf(number: Int, written: String): WrittenScript.Line {
        val text = written.trim()
        val marker = LIST_MARKER.find(text)?.value.orEmpty()
        return WrittenScript.Line(
            number = number,
            indent = written.takeWhile(Char::isWhitespace).sumOf { if (it == '\t') TAB_WIDTH else 1 },
            text = text.drop(marker.length),
            listNumber = marker.trim().takeIf { it.firstOrNull()?.isDigit() == true }.orEmpty(),
        )
    }

    private fun withCuesJoined(lines: List<WrittenScript.Line>, firstEvent: EventDefinition): List<WrittenScript.Line> {
        val reader = SentenceReader(scope.forEvent(firstEvent), keyName)
        return WrittenScript(scope) { isBlock(it, reader, firstEvent) }.withCuesJoined(lines)
    }

    /**
     * Whether a line under a cue is the sentence of a Block that can be in the conversation [event], or a heading, rather than something
     * said. A Block of a word or two isn't, unless it is one only conversations have, since such a word is as likely said.
     */
    private fun isBlock(text: String, reader: SentenceReader, event: EventDefinition): Boolean {
        val line = WrittenSourceLine(number = 0, indent = 0, text, holdsLines = false)
        if (line.isEnd || line.isElse || text.startsWith('>') || reader.readHeading(text.trimEnd(':'))?.type == EventType.CONVERSATION) return true
        return line.readBy(reader).any { block ->
            block !is ConversationBlock.Say &&
                (block is ConversationBlock || block.opensSection || (text.split(' ').size >= FEWEST_WORDS_OF_COMMAND && validateBlocks(event.asNewWith(listOf(block)), listOf(0), scope) == null))
        }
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
            .map { CustomBlockSignature(owner = typeName, name = it.name.orEmpty(), parameters = it.parameters, description = it.description, otherActorType = it.otherActorType) },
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
         * further down, which are looked for first; where one of them turns out to be none, what goes to it is a note. A section
         * called as one of those [event] has already gets a name of its own, by which what is read with it goes to it.
         */
        fun read(source: WrittenSourcePart, event: EventDefinition, before: List<BlockDefinition>, problem: Rejection?): WrittenPage.Part {
            if (event.type != EventType.CONVERSATION) return read(source, event, before, problem, WrittenSectionNames.NONE)
            val reader = readerIn(scope.forEvent(event).scopeAfter(before))
            val written = source.lines.flatMap { it.readBy(reader) }.filterIsInstance<ConversationBlock.Section>()
            val names = WrittenSectionNames.of(written.map { it.name }, there = Conversations.sectionsOf(event.blocks))
            val part = read(source, event, before, problem, names)
            val found = names.keeping(Conversations.sectionsOf(part.blocks))
            return if (part.blocks.all { it !is ConversationBlock.GoToSection || it.name.isEmpty() || it.name in found.all }) part else read(source, event, before, problem, found)
        }

        private fun read(source: WrittenSourcePart, event: EventDefinition, before: List<BlockDefinition>, problem: Rejection?, sections: WrittenSectionNames): WrittenPage.Part {
            val nesting = WrittenSections(hasEnds = source.lines.any { it.isEnd }, isIndented = source.lines.any { it.holdsLines }, isScript)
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
                lines += WrittenPage.Line(line.number, sections.textOf(line.text, blocks.last()), depth, blocks.last(), isNote = block == null, choices = readings.takeIf { it.size > 1 }.orEmpty())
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
        private fun readingsOf(line: WrittenSourceLine, event: EventDefinition, blocks: List<BlockDefinition>, nesting: WrittenSections, sections: WrittenSectionNames): List<BlockDefinition> =
            line.readBy(readerIn(scope.forEvent(event).scopeAfter(blocks))).map(sections::renamed).filter { block ->
                val after = if (block is ConversationBlock.GoToSection) sections.all.map { ConversationBlock.Section(it) } else emptyList()
                if (block == BlockDefinition.Else) nesting.takesElse else validateBlocks(event.asNewWith(blocks + block + after), listOf(blocks.size), scope) == null
            }
    }

    public companion object {
        /**
         * How many lines of a text are read.
         */
        public const val MAXIMUM_LINES: Int = 500
        private const val TAB_WIDTH = 4
        private const val FEWEST_WORDS_OF_COMMAND = 3

        /**
         * What a list or a heading starts its lines with in Markdown and plain text, no list being so long that a year is a number of it.
         */
        private val LIST_MARKER = Regex("^(?:#+|[-*•–]|[0-9]{1,3}[.)])\\s+")
    }
}

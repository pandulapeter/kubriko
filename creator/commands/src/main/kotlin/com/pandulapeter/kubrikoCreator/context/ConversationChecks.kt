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
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.NoteBlock

/**
 * Finds what is likely wrong with the conversations: one nothing starts, a speaker who is never there, a question with one choice,
 * lines nothing reaches, and a Block going to a section that isn't there.
 */
internal object ConversationChecks {

    /**
     * @param kotlin The Kotlin of the project, which may start one by its name.
     * @param isPresent Whether the member of the cast called so is ever in the game.
     */
    fun of(types: List<BlockTypeDefinition>, relations: ProjectRelations, kotlin: List<String>, isPresent: (member: String) -> Boolean): List<HealthFinding> {
        val conversations = types.firstOrNull { it.name == Conversations.TYPE_NAME }?.events.orEmpty()
        if (conversations.isEmpty()) return emptyList()
        val started = relations.all.filter { it.kind == RelationKind.STARTS_CONVERSATION }.mapNotNullTo(HashSet()) { (it.subject as? RelationSubject.Conversation)?.name }
        return conversations.flatMapIndexed { index, conversation ->
            val name = conversation.name.orEmpty()
            val subject = RelationSubject.Conversation(name)
            val place = RelationPlace.Type(Conversations.TYPE_NAME, index)
            buildList {
                if (name !in started && kotlin.none { "\"$name\"" in it }) add(HealthFinding(HealthFinding.Kind.CONVERSATION_NEVER_STARTED, subject, place = place))
                Conversations.speakersOf(conversation.blocks).filter { it in relations.family.cast && !isPresent(it) }.forEach { add(HealthFinding(HealthFinding.Kind.SPEAKER_NEVER_THERE, subject, it, place = place)) }
                singleChoicesOf(conversation).forEach { add(findingAt(HealthFinding.Kind.SINGLE_CHOICE, subject, index, it)) }
                unreachedOf(conversation).forEach { add(findingAt(HealthFinding.Kind.UNREACHED_LINE, subject, index, it)) }
                missingSectionsOf(conversation).forEach { (block, section) -> add(findingAt(HealthFinding.Kind.SECTION_MISSING, subject, index, block).copy(usage = section)) }
            }
        }
    }

    private fun findingAt(kind: HealthFinding.Kind, subject: RelationSubject, eventIndex: Int, blockIndex: Int) =
        RelationPlace.Type(Conversations.TYPE_NAME, eventIndex, blockIndex).let { HealthFinding(kind, subject, detail = it.toString(), place = it) }

    /**
     * The indexes of the Blocks of [conversation] going to a section it doesn't have, with what they call it.
     */
    private fun missingSectionsOf(conversation: EventDefinition): List<Pair<Int, String>> {
        val sections = Conversations.sectionsOf(conversation.blocks)
        return conversation.blocks.mapIndexedNotNull { index, block -> (block as? ConversationBlock.GoToSection)?.name?.takeIf { it.isNotEmpty() && it !in sections }?.let { index to it } }
    }

    /**
     * The choices of [conversation] with no other beside them, notes aside. One only offered under a condition is a question
     * of its own, which holds none when the condition isn't so.
     */
    private fun singleChoicesOf(conversation: EventDefinition): List<Int> {
        val blocks = conversation.blocks
        val nesting = BlockNesting.of(blocks).first
        return blocks.indices.filter { index ->
            blocks[index] is ConversationBlock.Choice && neighborBefore(blocks, nesting, index)?.let { opensQuestionPart(blocks[it]) } != true &&
                neighborAfter(blocks, index)?.let { opensQuestionPart(blocks[it]) } != true && !isInConditionalPart(blocks, nesting, index)
        }
    }

    private fun opensQuestionPart(block: BlockDefinition) = block is ConversationBlock.Choice || block is BlockDefinition.If

    private fun isInConditionalPart(blocks: List<BlockDefinition>, nesting: List<BlockNesting>, index: Int): Boolean {
        val depth = nesting[index].depth
        return depth > 0 && blocks[(index downTo 0).first { nesting[it].role == BlockNesting.Role.OPENS && nesting[it].depth == depth - 1 }] is BlockDefinition.If
    }

    /**
     * The Block opening the section that ends right before [index], notes aside.
     */
    private fun neighborBefore(blocks: List<BlockDefinition>, nesting: List<BlockNesting>, index: Int): Int? {
        val before = (index - 1 downTo 0).firstOrNull { blocks[it] !is NoteBlock } ?: return null
        if (nesting[before].role != BlockNesting.Role.CLOSES) return null
        return (before downTo 0).firstOrNull { nesting[it].role == BlockNesting.Role.OPENS && nesting[it].depth == nesting[before].depth }
    }

    private fun neighborAfter(blocks: List<BlockDefinition>, index: Int): Int? {
        val end = BlockNesting.endOf(blocks, index) ?: return null
        return (end + 1..blocks.lastIndex).firstOrNull { blocks[it] !is NoteBlock }
    }

    private fun leavesConversation(block: BlockDefinition) = when (block) {
        ConversationBlock.EndConversation -> true
        is ConversationBlock.GoToSection -> block.name.isNotEmpty()
        is ConversationBlock.StartConversation -> block.conversation.isNotEmpty()
        else -> false
    }

    /**
     * The first of the Blocks of [conversation] in each place nothing reaches: those after one ending the conversation, or going to a
     * section, up to the next section or the end of what they are in.
     */
    private fun unreachedOf(conversation: EventDefinition): List<Int> {
        val blocks = conversation.blocks
        val nesting = BlockNesting.of(blocks).first
        return blocks.indices.filter { leavesConversation(blocks[it]) }.mapNotNull { index ->
            (index + 1..blocks.lastIndex).firstOrNull { blocks[it] !is NoteBlock }?.takeIf { next ->
                nesting[next].role != BlockNesting.Role.CLOSES && nesting[next].role != BlockNesting.Role.ELSE && blocks[next] !is ConversationBlock.Section
            }
        }
    }
}

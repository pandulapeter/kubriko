/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.NoteBlock

/**
 * A Block of a routine, or a section of them, or a question of a conversation, by the indices of its Blocks, for [RoutineCode].
 */
internal sealed interface RoutineNode {
    val first: Int
    val last: Int

    data class Plain(val index: Int) : RoutineNode {
        override val first get() = index
        override val last get() = index
    }

    data class Section(val opening: Int, val body: List<RoutineNode>, val elseBody: List<RoutineNode>?, override val last: Int) : RoutineNode {
        override val first get() = opening
    }

    /**
     * The neighboring choices of a conversation, which the player is asked at once.
     *
     * @param nodes The [ConversationBlock.Choice] sections, the if sections with nothing but some in them, and the notes among them.
     */
    data class Question(val nodes: List<RoutineNode>) : RoutineNode {
        override val first get() = nodes.first().first
        override val last get() = nodes.last().last
    }

    fun isNote(blocks: List<BlockDefinition>) = this is Plain && blocks[index] is NoteBlock

    companion object {

        /**
         * The Blocks and sections [blocks] are made of, none of them a question yet ([withQuestions]).
         */
        fun of(blocks: List<BlockDefinition>): List<RoutineNode> {
            val (nesting, _) = BlockNesting.of(blocks)
            var index = 0
            fun parseLevel(): List<RoutineNode> = buildList {
                while (index < blocks.size) {
                    when (nesting[index].role) {
                        BlockNesting.Role.CLOSES, BlockNesting.Role.ELSE -> return@buildList
                        BlockNesting.Role.OPENS -> {
                            val opening = index++
                            val body = parseLevel()
                            val elseBody = if (index < blocks.size && nesting[index].role == BlockNesting.Role.ELSE) {
                                index++
                                parseLevel()
                            } else {
                                null
                            }
                            val last = if (index < blocks.size && nesting[index].role == BlockNesting.Role.CLOSES) index++ else blocks.lastIndex
                            add(Section(opening, body, elseBody, last))
                        }
                        BlockNesting.Role.PLAIN, BlockNesting.Role.STRAY -> add(Plain(index++))
                    }
                }
            }
            return parseLevel()
        }

        /**
         * [nodes], some of [blocks], with each run of neighboring choices as one question. Notes between them don't part them.
         */
        fun withQuestions(nodes: List<RoutineNode>, blocks: List<BlockDefinition>): List<RoutineNode> = buildList {
            var index = 0
            while (index < nodes.size) {
                var end = index
                var next = index
                while (next < nodes.size && (offersOnly(nodes[next], blocks) || (next > index && nodes[next].isNote(blocks)))) {
                    if (offersOnly(nodes[next++], blocks)) end = next
                }
                add(if (end > index) Question(nodes.subList(index, end).toList()) else nodes[end++])
                index = end
            }
        }

        /**
         * Whether [node] only offers choices: it is one, or an if section holding nothing but some.
         */
        private fun offersOnly(node: RoutineNode, blocks: List<BlockDefinition>): Boolean = node is Section && when (blocks[node.opening]) {
            is ConversationBlock.Choice -> true
            is BlockDefinition.If -> (node.body + node.elseBody.orEmpty()).let { inside -> inside.all { it.isNote(blocks) || offersOnly(it, blocks) } && inside.any { offersOnly(it, blocks) } }
            else -> false
        }
    }
}

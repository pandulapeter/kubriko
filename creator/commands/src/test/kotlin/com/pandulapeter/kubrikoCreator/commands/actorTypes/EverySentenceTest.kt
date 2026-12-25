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

import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EveryBlockProject
import com.pandulapeter.kubrikoCreator.actors.scopesOf
import com.pandulapeter.kubrikoCreator.actors.sentences.SentenceReader
import com.pandulapeter.kubrikoCreator.actors.sentences.SentenceWriter
import com.pandulapeter.kubrikoCreator.foundation.english
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.util.IdentityHashMap
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Reads the sentence of every Block of every type of [EveryBlockProject] that the commands take where it is.
 */
class EverySentenceTest {
    @get:Rule
    val directory = TemporaryFolder()

    @Test
    fun everyBlockThatCanBeWhereItIsIsReadFromItsSentence() {
        val project = EveryBlockProject.create(directory.root).load().toModel()
        val misread = sortedSetOf<String>()
        val alike = sortedSetOf<String>()
        var count = 0
        project.typesWithStandIns.forEach { type ->
            val scope = project.scopeOf(type, sceneNames = null, audioFiles = null)
            val seen = HashSet<Any>()
            type.events.forEach { event ->
                val sentences = IdentityHashMap<BlockScope, Pair<SentenceWriter, SentenceReader>>()
                val blockScopes = scope.forEvent(event).scopesOf(event.blocks)
                validateEachBlock(event, scope).forEachIndexed { index, problem ->
                    val block = event.blocks[index]
                    val blockScope = blockScopes[index]
                    if (problem != null || !seen.add(Triple(block, blockScope.otherActor, blockScope.properties))) return@forEachIndexed
                    val (writer, reader) = sentences.getOrPut(blockScope) { SentenceWriter(blockScope) to SentenceReader(blockScope) }
                    val sentence = writer.sentenceOf(block).english
                    val read = reader.read(sentence)
                    count++
                    if (read.isEmpty() || read.any { writer.sentenceOf(it).english != sentence }) misread += "$sentence\n    is $block\n    read as $read"
                    if (block !in read) alike += sentence
                }
            }
        }
        assertEquals(emptyList(), misread.toList(), misread.joinToString("\n"))
        assertEquals(SAID_ALIKE, alike.toList(), alike.joinToString("\n"))
        assertEquals(true, count > 500, "$count sentences were read")
    }

    private companion object {
        /**
         * What two Blocks that do the same say, so that the other one is read: one relative to an Actor there is none of, a choice
         * of a kind not made yet, and all or any of no conditions.
         */
        val SAID_ALIKE = listOf(
            "Add Elder at x 0, y 0",
            "Add an Actor of EveryBlock at x the right edge + 50, y a random number from the top edge + 10 to the bottom edge - 10",
            "If nothing is checked",
            "Move towards the nearest Actor of … at a speed of 200",
        )
    }
}

/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.sentences

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.KeyChoice

/**
 * Reads the Blocks of a type from the sentences [SentenceWriter] says for them. It is made once for many lines, since what it
 * reads is worked out from everything the Blocks can refer to.
 *
 * @param scope What the Blocks can refer to where the line is.
 * @param keyName What a key is called, besides its Compose name.
 */
public class SentenceReader(
    scope: BlockScope,
    keyName: (KeyChoice) -> String = KeyChoice::composeKeyName,
) {
    private val values = ValueForms(scope, keyName)
    private val block by lazy { BlockForms(scope, values, ConditionForms(scope, values)).block }
    private val heading by lazy { EventForms(scope, values).heading }

    /**
     * The Blocks [line] is the whole sentence of: none if it names something that isn't there, and several if it may be of
     * more than one.
     */
    public fun read(line: String): List<BlockDefinition> = readingsOf(line, isTyped = false, block).let { readings -> readings.filter { it.cost == readings.first().cost }.map { it.value } }

    /**
     * The Event, without its Blocks, [line] is the whole heading of, or null if it is none's.
     */
    public fun readHeading(line: String): EventDefinition? = readingsOf(line, isTyped = false, heading).firstOrNull()?.value

    /**
     * The Blocks [line], typed so far, may become, the nearest first: with what it says in place, and what it doesn't as a
     * new Block has it.
     */
    public fun matching(line: String): List<BlockDefinition> = readingsOf(line, isTyped = true, block).map { it.value }

    private fun <T> readingsOf(line: String, isTyped: Boolean, rule: SentenceRule<T>): List<Reading<T>> {
        val read = if (isTyped) SentenceLine(line.trimStart(), isTyped = true) else SentenceLine(line.trim().removeSuffix("."), isTyped = false, wholeText = line.trim())
        if (read.tokens.isEmpty()) return emptyList()
        return read.read(rule, 0).filter { read.isAtEnd(it.end) }.sortedBy { it.cost }.distinctBy { it.value }
    }
}

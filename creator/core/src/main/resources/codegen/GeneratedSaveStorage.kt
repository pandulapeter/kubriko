/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.generated

import com.pandulapeter.kubriko.logger.Logger
import com.pandulapeter.kubriko.persistence.PersistenceManager
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Where the saved game is kept: one text cut into parts, since a value the storage keeps may only be so long on some platforms. There
 * are two sets of them written in turn, so that the last saved game stays whole until the next one is.
 */
@OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)
class GeneratedSaveStorage(persistenceManager: PersistenceManager) {

    /**
     * Which of [parts] were read, a bit for each.
     */
    private val readParts = kotlin.concurrent.atomics.AtomicInt(0)
    private val parts: List<MutableStateFlow<String>> = List(SETS * PART_COUNT) { index ->
        // The storage writes every value back once it was read, which is the only sign of one it doesn't hold.
        persistenceManager.generic(
            key = "$KEY$index",
            defaultValue = "",
            serializer = { text -> text.also { onPartRead(index) } },
            deserializer = { it },
        )
    }

    /**
     * The set holding the last saved game that is whole.
     */
    private var newestSet = SETS - 1
    private var lastStamp = 0L

    /**
     * Whether the storage was read, which it only is once a viewport shows the game. Nothing may be written before.
     */
    val isRead: Boolean get() = readParts.load() == (1 shl SETS * PART_COUNT) - 1

    private fun onPartRead(index: Int) {
        while (true) {
            val current = readParts.load()
            if (readParts.compareAndSet(current, current or (1 shl index))) return
        }
    }

    /**
     * The newest saved game that is whole, or null if there is none.
     */
    fun read(): GeneratedSavedValues? {
        lastStamp = parts.maxOf { stampOf(it.value) }
        val saves = List(SETS) { readSet(it) }
        val set = saves.indices.filter { saves[it] != null }.maxByOrNull { stampOf(parts[it * PART_COUNT].value) } ?: return null
        newestSet = set
        return saves[set]
    }

    private fun readSet(set: Int): GeneratedSavedValues? {
        val ofSet = parts.subList(set * PART_COUNT, (set + 1) * PART_COUNT).map { it.value }
        val first = ofSet.first().split(' ', limit = 3)
        val count = first.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..PART_COUNT } ?: return null
        val pieces = ofSet.take(count).map { it.split(' ', limit = 3) }
        if (pieces.any { it.size < 3 || it[0] != first[0] }) return null
        return GeneratedSavedValues.of(pieces.joinToString("") { it[2] })
    }

    /**
     * Writes [values] over the older of the two saved games, or returns false if they are too much. Each part begins with what tells
     * the parts of one saved game from those of another, since the storage writes them one by one.
     */
    fun write(values: GeneratedSavedValues): Boolean {
        val pieces = piecesOf(values.toText())
        if (pieces.size > PART_COUNT) {
            Logger.log(message = "The game keeps too much to be saved.", source = "GeneratedSavedGame")
            println("[GeneratedSavedGame] The game keeps too much to be saved.")
            return false
        }
        newestSet = (newestSet + 1) % SETS
        lastStamp++
        pieces.forEachIndexed { index, piece -> parts[newestSet * PART_COUNT + index].value = "$lastStamp ${pieces.size} $piece" }
        return true
    }

    /**
     * [text] cut into parts, none within a character of two halves, which not every platform would store.
     */
    private fun piecesOf(text: String): List<String> = buildList {
        var start = 0
        do {
            var end = minOf(start + PART_LENGTH, text.length)
            if (end < text.length && text[end - 1].isHighSurrogate()) end--
            add(text.substring(start, end))
            start = end
        } while (start < text.length)
    }

    private fun stampOf(part: String): Long = part.substringBefore(' ').toLongOrNull() ?: 0L

    private companion object {
        const val KEY = "generated.save."
        const val SETS = 2
        const val PART_COUNT = 8
        const val PART_LENGTH = 8_000
    }
}

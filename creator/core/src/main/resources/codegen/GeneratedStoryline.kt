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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Where the story of the beats numbered from 0 to [count] is. A Composable reading it follows it.
 *
 * @param journalOf What the player's journal says of a beat, by its number, asked for once it starts, or null for nothing.
 */
class GeneratedStoryline(private val count: Int, private val journalOf: (Int) -> GeneratedLine?) {

    /**
     * The number of the beat the story is at: [BEFORE] until the game's first frame, and [OVER] once it is over.
     */
    var beat by mutableIntStateOf(BEFORE)
        private set

    /**
     * What the player's journal says: the beats reached that have something to say, in the order the story reached them, a beat
     * reached again only in its last place.
     */
    var journal by mutableStateOf(emptyList<GeneratedLine>())
        private set
    val isOver: Boolean get() = beat == OVER
    private val journalBeats = mutableListOf<Int>()
    private val reached = BooleanArray(count)
    private val finished = BooleanArray(count)

    /**
     * How often a beat started or ended, which whatever reads [reached] and [finished] follows.
     */
    private var changes by mutableIntStateOf(0)
    private var following = UNCHOSEN

    fun isAt(number: Int): Boolean = beat == number

    fun hasReached(number: Int): Boolean = changes > 0 && reached[number]

    fun hasFinished(number: Int): Boolean = changes > 0 && finished[number]

    /**
     * Has [_goOn] go on with [number], or end the story with [OVER], rather than with the beat after this one.
     */
    fun _follow(number: Int) {
        following = number
    }

    /**
     * Ends the beat the story is at, if any, and starts the one that follows it.
     */
    fun _goOn() {
        if (isOver) return
        if (beat >= 0) finished[beat] = true
        val next = if (following == UNCHOSEN) beat + 1 else following
        following = UNCHOSEN
        beat = if (next in 0 until count) next else OVER
        if (beat >= 0) {
            reached[beat] = true
            journalOf(beat)?.let { line ->
                val index = journalBeats.indexOf(beat)
                if (index >= 0) journalBeats.removeAt(index)
                journalBeats += beat
                journal = (if (index >= 0) journal.filterIndexed { position, _ -> position != index } else journal) + line
            }
        }
        changes++
    }

    companion object {
        const val BEFORE = -1
        const val OVER = -2
        private const val UNCHOSEN = -3
    }
}

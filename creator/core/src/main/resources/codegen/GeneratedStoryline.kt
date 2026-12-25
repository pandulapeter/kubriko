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

    /**
     * The beats reached, in the order the story reached them last, those in [journal] that have something to say among them.
     */
    private val reachedInOrder = mutableListOf<Int>()
    private val journalBeats = mutableListOf<Int>()
    private val reached = BooleanArray(count)
    private val finished = BooleanArray(count)

    /**
     * How often a beat started or ended, which whatever reads [reached] and [finished] follows.
     */
    private var changes by mutableIntStateOf(0)
    private var following = UNCHOSEN

    /**
     * Whether the story waits, as it does while a saved game's Scene is loaded: no beat's Blocks run.
     */
    private var isHeld = false
    private var isStartingOver = false

    /**
     * Told that a beat is over, once the story is at the one that follows it, before any of that one's Blocks run.
     */
    var _onBeatOver: (() -> Unit)? = null

    /**
     * The beat whose Blocks run on this frame.
     */
    val _playing: Int get() = if (isHeld) BEFORE else beat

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
     * Whether the Blocks of [beat] start on this frame: those of the one that follows once the last one's have all run
     * ([isBeatOver]), or those of the same one from the first after the story was held.
     */
    fun _startsBeat(isBeatOver: Boolean): Boolean {
        if (isHeld) return false
        if (isStartingOver) {
            isStartingOver = false
            return true
        }
        if (!isBeatOver || isOver) return false
        goOn()
        return true
    }

    /**
     * Ends the beat the story is at, if any, and starts the one that follows it.
     */
    private fun goOn() {
        val isBeatOver = beat >= 0
        if (isBeatOver) finished[beat] = true
        val next = if (following == UNCHOSEN) beat + 1 else following
        following = UNCHOSEN
        beat = if (next in 0 until count) next else OVER
        if (beat >= 0) reach(beat)
        changes++
        if (isBeatOver) _onBeatOver?.invoke()
    }

    /**
     * Has a story that hasn't started start at [number], as if every beat before it were over.
     */
    fun _startAt(number: Int) {
        for (earlier in 0 until number) {
            reach(earlier)
            finished[earlier] = true
        }
        following = number
        changes++
    }

    private fun reach(number: Int) {
        reached[number] = true
        reachedInOrder.remove(number)
        reachedInOrder += number
        journalOf(number)?.let { line ->
            val index = journalBeats.indexOf(number)
            if (index >= 0) journalBeats.removeAt(index)
            journalBeats += number
            journal = (if (index >= 0) journal.filterIndexed { position, _ -> position != index } else journal) + line
        }
    }

    /**
     * Has the story wait until [_release], which starts the beat it is at then from its first Block.
     */
    fun _hold() {
        isHeld = true
    }

    fun _release() {
        isHeld = false
        isStartingOver = beat >= 0
    }

    /**
     * Where the story is, for [_restore], each beat called as [names] has it at its number.
     */
    fun _saved(names: List<String>): String = listOf(
        if (beat >= 0) names[beat] else if (isOver) ENDED else "",
        reachedInOrder.joinToString(",") { names[it] },
        names.indices.filter { finished[it] }.joinToString(",") { names[it] },
    ).joinToString("|")

    /**
     * Puts the story where [saved] says it was, or before its first beat if that is empty. A beat [names] no longer has is left
     * out; the story that was at one goes on with the one after the last it finished, and is over only once it finished them all.
     */
    fun _restore(saved: String, names: List<String>) {
        val parts = saved.split("|")
        fun numbersIn(part: Int) = parts.getOrNull(part).orEmpty().split(",").map(names::indexOf).filter { it >= 0 }
        reached.fill(false)
        finished.fill(false)
        reachedInOrder.clear()
        journalBeats.clear()
        journal = emptyList()
        following = UNCHOSEN
        numbersIn(1).forEach(::reach)
        numbersIn(2).forEach { finished[it] = true }
        val name = parts.first()
        beat = when {
            name == ENDED -> OVER
            name in names -> names.indexOf(name)
            else -> BEFORE
        }
        if (name.isNotEmpty() && beat == BEFORE) following = afterLastFinished()
        changes++
    }

    private fun afterLastFinished(): Int {
        val next = (reachedInOrder.lastOrNull { finished[it] } ?: BEFORE) + 1
        if (next < count) return next
        val unfinished = finished.indexOf(false)
        return if (unfinished >= 0) unfinished else OVER
    }

    companion object {
        const val BEFORE = -1
        const val OVER = -2
        private const val UNCHOSEN = -3

        /**
         * What [_saved] says of a story that is over, which no beat can be called.
         */
        private const val ENDED = "-"
    }
}

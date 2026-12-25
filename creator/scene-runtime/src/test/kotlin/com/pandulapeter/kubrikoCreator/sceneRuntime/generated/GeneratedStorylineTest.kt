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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Runs what keeps where a story is, as `codegen/GeneratedStoryline.kt` among core's resources has it.
 */
class GeneratedStorylineTest {
    private var told = 0
    private val storyline = GeneratedStoryline(3) { beat -> if (beat == 1) null else GeneratedLine("$beat, ${told++}") }

    private fun GeneratedStoryline.next() = _startsBeat(isBeatOver = true)

    private fun journal() = storyline.journal.map { it.text }

    @Test
    fun itGoesFromEachBeatToTheNextAndThenIsOver() {
        assertTrue((0 until 3).none { storyline.isAt(it) || storyline.hasReached(it) || storyline.hasFinished(it) })
        storyline.next()
        assertTrue(storyline.isAt(0) && storyline.hasReached(0) && !storyline.hasFinished(0))
        storyline.next()
        assertTrue(storyline.isAt(1) && storyline.hasFinished(0) && !storyline.hasReached(2))
        repeat(2) { storyline.next() }
        assertTrue(storyline.isOver && storyline.hasFinished(2))
        assertEquals(listOf("0, 0", "2, 1"), journal())
        storyline.next()
        assertTrue(storyline.isOver)
    }

    @Test
    fun itGoesOnWithTheChosenBeatOnceAndTheJournalTellsItLast() {
        repeat(3) { storyline.next() }
        storyline._follow(0)
        storyline.next()
        assertTrue(storyline.isAt(0) && storyline.hasFinished(2))
        assertEquals(listOf("2, 1", "0, 2"), journal())
        storyline.next()
        assertTrue(storyline.isAt(1), "It chose once.")
        storyline._follow(GeneratedStoryline.OVER)
        storyline.next()
        assertTrue(storyline.isOver)
        assertEquals(3, told)
    }

    @Test
    fun itStartsAtAnyBeatAsIfThoseBeforeItWereOver() {
        storyline._startAt(2)
        assertTrue(!storyline.isAt(2) && storyline.hasFinished(0) && storyline.hasFinished(1) && !storyline.hasReached(2))
        storyline.next()
        assertTrue(storyline.isAt(2) && !storyline.hasFinished(2))
        assertEquals(listOf("0, 0", "2, 1"), journal())
        storyline.next()
        assertTrue(storyline.isOver)
    }

    @Test
    fun aStoryWithoutBeatsIsOverAtOnce() {
        val empty = GeneratedStoryline(0) { null }
        assertFalse(empty.isOver)
        empty.next()
        assertTrue(empty.isOver)
    }

    @Test
    fun itGoesOnFromWhereItWasSaved() {
        repeat(2) { storyline.next() }
        val saved = storyline._saved(names)
        val another = GeneratedStoryline(3) { GeneratedLine("$it") }
        another._hold()
        another._restore(saved, names)
        assertEquals(GeneratedStoryline.BEFORE, another._playing)
        assertFalse(another._startsBeat(isBeatOver = true))
        another._release()
        assertTrue(another._startsBeat(isBeatOver = false), "It starts the beat it was at over.")
        assertFalse(another._startsBeat(isBeatOver = false))
        assertTrue(another.isAt(1) && another.hasFinished(0) && !another.hasFinished(1))
        assertEquals(listOf("0", "1"), another.journal.map { it.text })
        assertEquals(saved, another._saved(names))
    }

    @Test
    fun aStoryWhoseBeatIsNoLongerThereGoesOnAfterTheLastItFinished() {
        repeat(2) { storyline.next() }
        val another = GeneratedStoryline(3) { null }
        another._restore(storyline._saved(names), listOf("New", "First", "Third"))
        another.next()
        assertTrue(another.isAt(2) && another.hasFinished(1) && !another.hasReached(0))
    }

    @Test
    fun aStoryThatWentBackGoesOnAfterTheBeatItFinishedLast() {
        repeat(3) { storyline.next() }
        storyline._follow(0)
        storyline.next()
        storyline._follow(2)
        storyline.next()
        val restored = GeneratedStoryline(3) { null }
        restored._restore(storyline._saved(names), listOf("First", "Second", "New"))
        restored.next()
        assertTrue(restored.isAt(1), "First was finished after Second.")
    }

    @Test
    fun aStoryWhoseLastBeatIsGoneIsOnlyOverOnceItFinishedAll() {
        val restored = GeneratedStoryline(3) { null }
        restored._restore("Gone|Third,Gone|Third", names)
        restored.next()
        assertTrue(restored.isAt(0) && !restored.isOver)
        restored._restore("Gone|First,Second,Third,Gone|First,Second,Third", names)
        restored.next()
        assertTrue(restored.isOver)
    }

    @Test
    fun aSavedStoryThatIsOverStaysSoAndAnEmptyOneStartsOver() {
        repeat(4) { storyline.next() }
        val saved = storyline._saved(names)
        storyline._restore("", names)
        assertTrue(!storyline.isOver && !storyline.hasReached(0) && storyline.journal.isEmpty())
        storyline.next()
        assertTrue(storyline.isAt(0))
        storyline._restore(saved, names)
        assertTrue(storyline.isOver && storyline.hasFinished(2))
    }

    private companion object {
        val names = listOf("First", "Second", "Third")
    }
}

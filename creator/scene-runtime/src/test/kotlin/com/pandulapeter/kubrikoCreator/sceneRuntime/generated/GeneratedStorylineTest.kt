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

    private fun journal() = storyline.journal.map { it.text }

    @Test
    fun itGoesFromEachBeatToTheNextAndThenIsOver() {
        assertTrue((0 until 3).none { storyline.isAt(it) || storyline.hasReached(it) || storyline.hasFinished(it) })
        storyline._goOn()
        assertTrue(storyline.isAt(0) && storyline.hasReached(0) && !storyline.hasFinished(0))
        storyline._goOn()
        assertTrue(storyline.isAt(1) && storyline.hasFinished(0) && !storyline.hasReached(2))
        repeat(2) { storyline._goOn() }
        assertTrue(storyline.isOver && storyline.hasFinished(2))
        assertEquals(listOf("0, 0", "2, 1"), journal())
        storyline._goOn()
        assertTrue(storyline.isOver)
    }

    @Test
    fun itGoesOnWithTheChosenBeatOnceAndTheJournalTellsItLast() {
        repeat(3) { storyline._goOn() }
        storyline._follow(0)
        storyline._goOn()
        assertTrue(storyline.isAt(0) && storyline.hasFinished(2))
        assertEquals(listOf("2, 1", "0, 2"), journal())
        storyline._goOn()
        assertTrue(storyline.isAt(1), "It chose once.")
        storyline._follow(GeneratedStoryline.OVER)
        storyline._goOn()
        assertTrue(storyline.isOver)
        assertEquals(3, told)
    }

    @Test
    fun aStoryWithoutBeatsIsOverAtOnce() {
        val empty = GeneratedStoryline(0) { null }
        assertFalse(empty.isOver)
        empty._goOn()
        assertTrue(empty.isOver)
    }
}

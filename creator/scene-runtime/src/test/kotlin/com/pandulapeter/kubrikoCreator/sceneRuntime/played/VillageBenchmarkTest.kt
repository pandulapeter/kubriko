/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.played

import com.example.village.generated.Guard
import com.example.village.generated.Player
import com.example.village.generated.SceneMarker
import com.example.village.generated.Sheep
import com.example.village.generated.Villager
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.manager.ViewportManager
import org.junit.Assume.assumeTrue
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Holds the Village at the size of a busy game, 500 characters with states, rules, and routines, to allocating nothing on
 * every run, and with `KUBRIKO_CREATOR_BENCHMARK=true` to what a frame of it may take (`benchmark/CLAUDE.md`).
 */
class VillageBenchmarkTest {

    @Test
    fun noFrameOfACrowdAllocates() = villageGameTest(timeoutInMilliseconds = TIMEOUT_IN_MILLISECONDS) {
        placeCrowd()
        // Guards make way for each other past the Scene's edges, and an Actor coming into view or leaving it allocates.
        manager<ViewportManager>().setScaleFactor(0.5f)
        // Each of the 500 keeps its way in a list of its own, which grows with the longest way it ever had.
        advanceFrames(FRAMES_UNTIL_WAYS_GREW)
        assertNoFrameAllocates()
    }

    @Test
    fun aCrowdKeepsToItsTime() = assertFrameTime("500 characters sensing one Actor", CROWD_BUDGET_IN_MILLISECONDS) { placeCrowd() }

    @Test
    fun aCrushKeepsToItsTime() = assertFrameTime("500 characters, 350 of them pushing to four places", CRUSH_BUDGET_IN_MILLISECONDS) { placeCharacters() }

    @Test
    fun aCrowdSensingACrowdKeepsToItsTime() = assertFrameTime("500 characters, 300 of them sensing 200 Actors", CROWDS_BUDGET_IN_MILLISECONDS) {
        placeCrowd()
        placeAll(200) { x, y -> place(Player.metadata, x, y) }
    }

    @Test
    fun aCrowdMostlyAsleepTakesFarLess() = assertFrameTime("500 characters, most of them asleep", ASLEEP_BUDGET_IN_MILLISECONDS) {
        placeCrowd()
        manager<ViewportManager>().setScaleFactor(5f)
    }

    /**
     * Times the frames of the Village with what [prepare] adds, once the JIT compiled them, and fails if the median of a few
     * rounds, which a busy computer doesn't move much, is over [budgetInMilliseconds].
     */
    private fun assertFrameTime(description: String, budgetInMilliseconds: Double, prepare: GameTest.() -> Unit) {
        assumeTrue(System.getenv("KUBRIKO_CREATOR_BENCHMARK") == "true")
        villageGameTest(timeoutInMilliseconds = TIMEOUT_IN_MILLISECONDS) {
            prepare()
            advanceFrames(WARM_UP_FRAMES)
            val milliseconds = List(ROUNDS) {
                val start = System.nanoTime()
                advanceFrames(FRAMES)
                (System.nanoTime() - start) / 1e6 / FRAMES
            }.sorted()[ROUNDS / 2]
            println("BENCHMARK %-80s a frame %8.3f ms".format(description, milliseconds))
            assertTrue(milliseconds <= budgetInMilliseconds, "$description: a frame takes $milliseconds ms.")
        }
    }

    /**
     * The characters, with places to work at and to guard all over the Scene.
     */
    private fun GameTest.placeCrowd() {
        listOf("field", "well", "northGate", "southGate").forEachIndexed { index, name ->
            placeAll(100) { x, y -> place(SceneMarker.metadata, x + index * 14f, y + index * 25f).actorName = name }
        }
        placeCharacters()
    }

    private fun GameTest.placeCharacters() {
        placeAll(200) { x, y -> place(Villager.metadata, x, y).workplace = if (x < 0f) "field" else "well" }
        placeAll(150) { x, y -> place(Guard.metadata, x, y) }
        placeAll(150) { x, y -> place(Sheep.metadata, x, y) }
    }

    /**
     * Calls [place] for [count] places spread evenly over the Scene.
     */
    private inline fun placeAll(count: Int, place: (x: Float, y: Float) -> Unit) = repeat(count) { index ->
        place((index % COLUMNS) * 1_400f / COLUMNS - 700f, (index / COLUMNS) * 800f / (count / COLUMNS) - 400f)
    }

    private companion object {
        const val COLUMNS = 25
        const val WARM_UP_FRAMES = 3_000
        const val FRAMES_UNTIL_WAYS_GREW = 6_000
        const val FRAMES = 1_000
        const val ROUNDS = 5

        /**
         * Long enough for thousands of frames on a slow computer, and for ones many times over their budget to be timed, which is when
         * their time matters.
         */
        const val TIMEOUT_IN_MILLISECONDS = 120_000L

        const val CROWD_BUDGET_IN_MILLISECONDS = 2.5
        const val ASLEEP_BUDGET_IN_MILLISECONDS = 0.6
        const val CRUSH_BUDGET_IN_MILLISECONDS = 4.0
        const val CROWDS_BUDGET_IN_MILLISECONDS = 3.0
    }
}

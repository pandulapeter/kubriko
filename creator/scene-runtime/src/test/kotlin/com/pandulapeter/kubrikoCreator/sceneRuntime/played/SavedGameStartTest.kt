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

import com.example.playable.generated.Chronicle
import com.example.playable.generated.Fable
import com.example.playable.generated.GeneratedProgress
import com.example.playable.generated.GeneratedScenes
import com.example.playable.generated.KubrikoWiring
import com.example.playable.generated.Ledger
import com.example.playable.generated.Prompter
import com.example.playable.generated.Scribe
import com.example.playable.generated.Wanderer
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubrikoCreator.sceneRuntime.played.GameStorage.show
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Plays how a game of `SavingTypes` starts, with and without what an earlier run saved: what waits for the storage, and what its first
 * Blocks, its first beats, and playing it from a beat or a Scene make of the saved game.
 */
class SavedGameStartTest {

    @BeforeTest
    @AfterTest
    fun forgetWhatWasSaved() = GameStorage.clear()

    @Test
    fun aGameGoesOnWithItsSavedGameOrStartsANewOneWithoutOne() {
        playedAgain(plan = GO_ON) {
            show {
                arriveIn(SHRINE)
                assertEquals(3f, ledger.coins)
                assertFalse(manager<GeneratedProgress>().isThere)
            }
        }
        saveInAnEarlierRun(coins = 100f)
        playedAgain(plan = GO_ON) {
            show {
                arriveIn(SHRINE)
                assertEquals(100f, ledger.coins)
                assertEquals("long".repeat(5_000), ledger.motto)
                assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Opening))
            }
        }
    }

    @Test
    fun aGameGoesOnWithItsSavedGameWhateverItsFirstSceneIs() {
        saveInAnEarlierRun(coins = 100f)
        playedAgain(plan = GO_ON, firstScene = ROAD) {
            advanceFrames(3)
            assertFalse(manager<GeneratedProgress>().isOpen)
            assertFalse(chronicle.storyline.hasReached(Chronicle.Beats.Opening), "Nothing happens before the storage is read.")
            assertEquals(null, manager<GeneratedScenes>().shownScene)
            show {
                arriveIn(SHRINE)
                assertEquals(100f, ledger.coins)
            }
        }
    }

    @Test
    fun aGameNoViewportShowsStartsWithoutItsStorage() {
        saveInAnEarlierRun(coins = 100f)
        playedAgain(plan = GO_ON, firstScene = ROAD) {
            arriveIn(SHRINE)
            assertEquals(3f, ledger.coins)
            assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Opening))
        }
        playedAgain(plan = NOTHING, firstScene = ROAD) {
            arriveIn(ROAD)
            assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Opening))
        }
    }

    @Test
    fun aGameAskedForOnEveryFrameStillArrives() {
        saveInAnEarlierRun(coins = 100f)
        playedAgain(plan = GO_ON_EVERY_FRAME, firstScene = ROAD) {
            show {
                advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { ledger.coins == 100f && manager<GeneratedScenes>().shownScene == SHRINE }
                manager<Prompter>().plan = NOTHING
                settle()
                assertEquals(SHRINE to 100f, manager<GeneratedScenes>().shownScene to ledger.coins)
            }
        }
    }

    @Test
    fun noBeatSavesOverAGameThePlayerDidNotTakeUp() {
        saveInAnEarlierRun(coins = 100f)
        listOf(NOTHING, NEW_GAME).forEach { plan ->
            playedAgain(plan, firstScene = SHRINE, prepare = { it.of<Fable>().told = 1f }) {
                show {
                    arriveIn(SHRINE)
                    if (plan == NOTHING) assertTrue(manager<Fable>().storyline.isAt(Fable.Beats.Tale), "It was over at once.")
                    toListening()
                }
            }
        }
        playedAgain(plan = GO_ON) {
            show {
                arriveIn(SHRINE)
                assertEquals(100f, ledger.coins)
                ledger.coins = 101f
                toListening()
            }
        }
        playedAgain(plan = GO_ON) {
            show {
                arriveIn(SHRINE)
                assertEquals(101f, ledger.coins, "Loaded, it is this run's.")
                assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Listening))
            }
        }
    }

    @Test
    fun whatThePlayerSavedBeforeTheStorageWasReadIsKeptAndWhatABeatDidIsNot() {
        saveInAnEarlierRun(coins = 100f)
        playableGameTest {
            goToScene(SHRINE)
            ledger.coins = 50f
            toListening()
            assertTrue(manager<GeneratedProgress>().isThere)
            show {
                advanceFrames(2)
                load()
                assertEquals(100f, ledger.coins)
            }
        }
        playableGameTest {
            goToScene(SHRINE)
            ledger.coins = 50f
            order(1)
            show { advanceFrames(2) }
        }
        playedAgain(plan = GO_ON) {
            show {
                arriveIn(SHRINE)
                assertEquals(50f, ledger.coins)
            }
        }
    }

    @Test
    fun aNewGameComesBeforeALoadAndALoadBeforeASave() = playableGameTest {
        goToScene(SHRINE)
        ledger.coins = 7f
        order(1)
        ledger.coins = 1f
        val progress = manager<GeneratedProgress>()
        elsewhere {
            progress.save()
            progress.load()
        }
        assertEquals(7f, ledger.coins)
        elsewhere {
            progress.load()
            progress.startNewGame(SHRINE)
        }
        assertEquals(3f, ledger.coins)
        load()
        assertEquals(7f, ledger.coins)
    }

    @Test
    fun aGamePlayedFromABeatOrASceneStaysThereAndWritesNothing() {
        saveInAnEarlierRun(coins = 100f)
        listOf(GO_ON, NEW_GAME).forEach { plan ->
            listOf("Crossroads" to null, null to ROAD).forEach { (beat, scene) ->
                KubrikoWiring.firstBeatOverride = beat
                KubrikoWiring.firstSceneOverride = scene
                try {
                    playedAgain(plan, firstScene = if (beat == null) SHRINE else ROAD) {
                        show {
                            arriveIn(ROAD)
                            assertEquals(0f, ledger.coins)
                            assertTrue(chronicle.storyline.isAt(if (beat == null) Chronicle.Beats.Opening else Chronicle.Beats.Crossroads))
                            ledger.coins = 55f
                            order(1)
                            ledger.coins = 1f
                            load()
                            assertEquals(ROAD to 55f, manager<GeneratedScenes>().shownScene to ledger.coins, "While it runs, it saves and loads like any.")
                        }
                    }
                } finally {
                    KubrikoWiring.firstBeatOverride = null
                    KubrikoWiring.firstSceneOverride = null
                }
            }
        }
        playedAgain(plan = GO_ON) {
            show {
                arriveIn(SHRINE)
                assertEquals(100f, ledger.coins)
            }
        }
    }

    @Test
    fun aSavedGameWhoseSceneIsGoneGoesOnInTheFirstOneAndKeepsTheCast() {
        saveInAnEarlierRun(coins = 100f) { palmer.miles = 9f }
        GameStorage.change { it.replace(SHRINE, "Deleted") }
        playedAgain(plan = GO_ON, firstScene = ROAD) {
            show {
                arriveIn(ROAD)
                assertEquals(100f, ledger.coins)
                order(1)
            }
        }
        playedAgain(plan = GO_ON, firstScene = ROAD) {
            show {
                arriveIn(ROAD)
                assertEquals(100f, ledger.coins)
                goToScene(SHRINE)
                settle()
                assertEquals(9f, palmer.miles, "Saved again without them, they are still as they were.")
            }
        }
    }

    /**
     * Saves a game in [SHRINE] with [coins], more than one part of the storage holds, as an earlier run of the game.
     */
    private fun saveInAnEarlierRun(coins: Float, change: GameTest.() -> Unit = {}) = playableGameTest {
        show {
            goToScene(SHRINE)
            ledger.coins = coins
            ledger.motto = "long".repeat(5_000)
            change()
            order(1)
        }
    }

    /**
     * Plays the game as a viewport would, once [block] shows it, with the Prompter doing [plan] as it starts.
     */
    private fun playedAgain(plan: Float, firstScene: String? = null, prepare: (List<Manager>) -> Unit = {}, block: GameTest.() -> Unit) = playableGameTest(
        firstScene = firstScene,
        isStorageAwaited = true,
        prepare = { managers ->
            managers.of<Prompter>().plan = plan
            prepare(managers)
        },
        block = block,
    )

    private inline fun <reified T : Manager> List<Manager>.of(): T = filterIsInstance<T>().single()

    private val GameTest.ledger get() = manager<Ledger>()
    private val GameTest.chronicle get() = manager<Chronicle>()
    private val GameTest.palmer get() = actors<Wanderer>().single { it.castMember == "Palmer" }

    /**
     * Has the Scribe save (1) or load (2).
     */
    private fun GameTest.order(number: Int) {
        actor<Scribe>().order = number.toFloat()
        advanceFrames(3)
    }

    private fun GameTest.load() = elsewhere { order(2) }

    /**
     * Waits for the Scene [change] goes to.
     */
    private fun GameTest.elsewhere(change: () -> Unit) {
        val changes = manager<GeneratedScenes>().sceneChanges
        change()
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { manager<GeneratedScenes>().sceneChanges > changes }
        settle()
    }

    private fun GameTest.arriveIn(scene: String) {
        awaitScene(scene)
        settle()
        assertEquals(scene, manager<GeneratedScenes>().shownScene)
    }

    private fun GameTest.settle() {
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { manager<GeneratedScenes>().isSceneSettled }
        advanceFrames(3)
    }

    private fun GameTest.toListening() {
        chronicle.ready = 1f
        advanceFrames(4)
        assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Listening))
    }

    private companion object {
        const val SHRINE = "Shrine"
        const val ROAD = "Road"

        /**
         * What `SavingTypes.usher` does for each.
         */
        const val NOTHING = 0f
        const val GO_ON = 1f
        const val NEW_GAME = 2f
        const val GO_ON_EVERY_FRAME = 3f
    }
}

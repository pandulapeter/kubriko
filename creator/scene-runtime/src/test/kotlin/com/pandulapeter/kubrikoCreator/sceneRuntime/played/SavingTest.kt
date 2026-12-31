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

import androidx.compose.ui.graphics.Color
import com.example.playable.generated.Chronicle
import com.example.playable.generated.GeneratedActorTypes
import com.example.playable.generated.GeneratedCast
import com.example.playable.generated.GeneratedProgress
import com.example.playable.generated.GeneratedScenes
import com.example.playable.generated.KubrikoWiring
import com.example.playable.generated.Ledger
import com.example.playable.generated.Scribe
import com.example.playable.generated.Wanderer
import com.example.playable.generated.Weather
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.helpers.TickSource
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Plays the saving of `SavingTypes` in a game no viewport shows, which never opens its storage, so what it saved is there while it
 * runs. [SavedGameStartTest] plays what is there from an earlier run.
 */
class SavingTest {

    @Test
    fun loadingPutsBackEverythingASavedGameKeeps() = playableGameTest {
        goToScene(SHRINE)
        assertEquals(0f, scribe.isSaved)
        toListening()
        ledger.coins = 7f
        ledger.motto = "One, \"two\"|three\n=four\\"
        ledger.isOpen = false
        ledger.ink = Color(0xFF336699)
        ledger.marks = listOf(0.5f)
        ledger.names = listOf("", "a,b", "c")
        manager<Weather>().rain = 2f
        palmer.miles = 9f
        palmer.body.position = SceneOffset(50f.sceneUnit, 60f.sceneUnit)
        other.miles = 8f
        order(1)
        assertEquals(1f, scribe.isSaved)
        val journal = chronicle.storyline.journal
        ledger.coins = 0f
        ledger.motto = ""
        ledger.isOpen = true
        ledger.ink = Color.Red
        ledger.marks = emptyList()
        ledger.names = emptyList()
        manager<Weather>().rain = 3f
        palmer.miles = 0f
        chronicle.opened = 40f
        val before = palmer
        load()
        assertNotSame(before, palmer)
        assertEquals(listOf<Any>(7f, "One, \"two\"|three\n=four\\", false, Color(0xFF336699), listOf(0.5f), listOf("", "a,b", "c")), with(ledger) { listOf(coins, motto, isOpen, ink, marks, names) })
        assertEquals(3f, manager<Weather>().rain, "It isn't saved.")
        assertEquals(listOf(9f, 50f, 60f), listOf(palmer.miles, palmer.body.position.x.raw, palmer.body.position.y.raw))
        assertEquals(1f, other.miles, "Only the cast is kept, the rest of the Scene is as it is placed.")
        assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Listening) && chronicle.storyline.hasFinished(Chronicle.Beats.Opening))
        assertEquals(journal.map { it.text }, chronicle.storyline.journal.map { it.text })
        assertEquals(1f, chronicle.opened)
    }

    @Test
    fun aLoadedGameStartsItsBeatOver() = playableGameTest {
        goToScene(SHRINE)
        order(1)
        advanceFrames(5)
        assertEquals(1f, chronicle.opened)
        load()
        advanceFrames(3)
        assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Opening))
        assertEquals(2f, chronicle.opened, "Its first Block had run when the game was saved, and runs again.")
    }

    @Test
    fun aLoadedGameGoesToItsSceneAndHasTheCastThatWasThere() = playableGameTest {
        goToScene(ROAD)
        order(4)
        palmer.miles = 12f
        order(1)
        goToScene(SHRINE)
        order(5)
        assertTrue(GeneratedCast.of(kubriko).isGone(PALMER))
        load()
        assertEquals(ROAD, manager<GeneratedScenes>().shownScene)
        assertEquals(12f, palmer.miles, "No Scene places it there.")
        assertFalse(GeneratedCast.of(kubriko).isGone(PALMER))
        order(5)
        order(1)
        goToScene(SHRINE)
        assertEquals(1, actors<Wanderer>().size)
        load()
        goToScene(SHRINE)
        assertTrue(GeneratedCast.of(kubriko).isGone(PALMER))
        assertEquals(1, actors<Wanderer>().size)
    }

    @Test
    fun aLoadedGameHasItsOwnValuesRatherThanThoseItsSceneGives() = playableGameTest {
        goToScene(ROAD)
        assertEquals(0f, ledger.coins)
        ledger.coins = 7f
        order(1)
        goToScene(SHRINE)
        ledger.coins = 1f
        load()
        assertEquals(ROAD to 7f, manager<GeneratedScenes>().shownScene to ledger.coins)
        goToScene(SHRINE)
        goToScene(ROAD)
        assertEquals(0f, ledger.coins, "Gone to again, it gives what it did.")
    }

    @Test
    fun theSceneAGameIsLoadedInChangesNothingOfIt() = playableGameTest {
        goToScene(SHRINE)
        ledger.coins = 7f
        order(1)
        ledger.coins = 1f
        val spendthrift = Spendthrift()
        add(spendthrift)
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { spendthrift.isGone }
        settle()
        assertEquals(SHRINE to 7f, manager<GeneratedScenes>().shownScene to ledger.coins)
    }

    /**
     * Loads the game, and from then on spends the coins, goes to [ROAD], and asks for a save for as long as Kubriko still ticks it. Each
     * of its frames is long, so that Kubriko adds the next Scene's Actors on its own thread in the middle of one.
     */
    private class Spendthrift : Dynamic {
        override val isAlwaysActive = true
        private lateinit var kubriko: Kubriko
        private var isLoading = false

        @Volatile
        var isGone = false
            private set

        override fun onAdded(kubriko: Kubriko) {
            this.kubriko = kubriko
        }

        override fun update(deltaTimeInMilliseconds: Int) {
            val progress = kubriko.get<GeneratedProgress>()
            if (!isLoading) {
                isLoading = true
                progress.load()
                return
            }
            val end = System.nanoTime() + FRAME_IN_NANOSECONDS
            while (System.nanoTime() < end) {
                kubriko.get<Ledger>().coins = 2f
                kubriko.get<GeneratedScenes>().goTo(ROAD)
                progress.save()
            }
        }

        override fun onRemoved() {
            isGone = true
        }
    }

    @Test
    fun aNewGameStartsWithWhatEverythingIsAtFirst() = playableGameTest {
        goToScene(SHRINE)
        toListening()
        ledger.coins = 9f
        ledger.names = emptyList()
        order(5)
        order(1)
        startNewGame()
        assertEquals(3f to listOf("Ann, Bo"), ledger.coins to ledger.names)
        assertEquals(5f, palmer.miles)
        assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Opening) && !chronicle.storyline.hasFinished(Chronicle.Beats.Opening))
        assertEquals(1f to 0f, chronicle.opened to chronicle.ready)
        assertEquals(1, chronicle.storyline.journal.size)
        assertEquals(1f, scribe.isSaved, "The saved game is still there.")
        load()
        assertEquals(9f, ledger.coins)
        assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Listening))
    }

    @Test
    fun aBeatThatIsOverSavesTheGameAndAFrameWithoutOneAllocatesNothing() = playableGameTest {
        goToScene(SHRINE)
        advanceFrames(3)
        assertEquals(0f, scribe.isSaved)
        ledger.coins = 6f
        toListening()
        assertEquals(1f, scribe.isSaved)
        ledger.coins = 1f
        assertNoFrameAllocates()
        load()
        assertEquals(6f, ledger.coins)
        assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Listening), "The one that follows is what it was saved at.")
    }

    /**
     * A display may show two frames within a millisecond, which take no time then.
     */
    @Test
    fun aMemberComingInFramesThatTakeNoTimeIsGivenWhatItHadOnceItStarted() {
        val managers = KubrikoWiring.createManagers()
        managers.filterIsInstance<GeneratedProgress>().single().startWithoutStorage()
        val ticks = TickSource.manual()
        val kubriko = Kubriko.newInstance(EditableMetadata.newSerializationManagerInstance(*GeneratedActorTypes.metadata.toTypedArray()), *managers.toTypedArray(), tickSource = ticks)
        try {
            ticks.start()
            val actorManager = kubriko.get<ActorManager>()
            val scribe = unplaced(Scribe.metadata)
            fun wanderers() = actorManager.allActors.value.filterIsInstance<Wanderer>()
            fun play(order: Float, isReady: () -> Boolean = { true }) {
                scribe.order = order
                ticks.tick(16)
                val giveUp = TimeSource.Monotonic.markNow() + 5.seconds
                while (!isReady()) {
                    assertTrue(giveUp.hasNotPassedNow(), "Order $order did nothing.")
                    Thread.sleep(1)
                }
            }
            actorManager.add(scribe)
            play(0f) { scribe in actorManager.allActors.value }
            play(0f)
            play(4f) { wanderers().size == 1 }
            repeat(3) { play(0f) }
            wanderers().single().luck = 7f
            play(1f)
            play(0f)
            play(5f) { wanderers().isEmpty() }
            play(2f)
            repeat(3) { play(0f) }
            play(4f) { wanderers().size == 1 }
            repeat(3) { ticks.tick(0) }
            repeat(3) { play(0f) }
            assertEquals(7f, wanderers().single().luck)
        } finally {
            kubriko.dispose()
        }
    }

    private val GameTest.ledger get() = manager<Ledger>()
    private val GameTest.chronicle get() = manager<Chronicle>()
    private val GameTest.scribe get() = actor<Scribe>()
    private val GameTest.palmer get() = actors<Wanderer>().single { it.castMember == PALMER }
    private val GameTest.other get() = actors<Wanderer>().single { it.castMember.isEmpty() }

    /**
     * Has the Scribe do what its Blocks do for [number], and what that added or removed happen.
     */
    private fun GameTest.order(number: Int) {
        scribe.order = number.toFloat()
        advanceFrames(3)
    }

    private fun GameTest.load() = goingElsewhere(2)

    private fun GameTest.startNewGame() = goingElsewhere(3)

    /**
     * Has the Scribe do what takes the game to another Scene for [number], and waits until that is settled.
     */
    private fun GameTest.goingElsewhere(number: Int) {
        val changes = manager<GeneratedScenes>().sceneChanges
        order(number)
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { manager<GeneratedScenes>().sceneChanges > changes }
        settle()
    }

    private fun GameTest.settle() {
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { manager<GeneratedScenes>().isSceneSettled }
        advanceFrames(3)
    }

    private fun GameTest.toListening() {
        advanceFrames(2)
        chronicle.ready = 1f
        advanceFrames(4)
        assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Listening))
    }

    private companion object {
        const val SHRINE = "Shrine"
        const val ROAD = "Road"
        const val PALMER = "Palmer"
        const val FRAME_IN_NANOSECONDS = 20_000_000L
    }
}

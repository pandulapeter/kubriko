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

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composer
import androidx.compose.runtime.currentComposer
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import com.example.playable.generated.Chronicle
import com.example.playable.generated.GeneratedCast
import com.example.playable.generated.GeneratedProgress
import com.example.playable.generated.GeneratedScenes
import com.example.playable.generated.Ledger
import com.example.playable.generated.Scribe
import com.example.playable.generated.Wanderer
import com.example.playable.generated.Weather
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.persistence.PersistenceManager
import com.pandulapeter.kubriko.types.SceneOffset
import java.lang.reflect.Method
import java.util.prefs.Preferences
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

/**
 * Plays the saving of `SavingTypes`. A game no viewport shows never opens its storage, so what it saved is there while it runs; those
 * showing it ([show]) open one these tests keep in memory ([InMemoryPreferencesFactory]).
 */
class SavingTest {

    @BeforeTest
    @AfterTest
    fun forgetWhatWasSaved() {
        assertIs<InMemoryPreferences>(storage, "The tests may never write into the user's own preferences.")
        storage.clear()
    }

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
        val changes = manager<GeneratedScenes>().sceneChanges
        order(2)
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) {
            val isThere = manager<GeneratedScenes>().sceneChanges > changes
            if (!isThere) ledger.coins = 2f
            isThere
        }
        settle()
        assertEquals(SHRINE to 7f, manager<GeneratedScenes>().shownScene to ledger.coins)
    }

    @Test
    fun aNewGameStartsWithWhatEverythingIsAtFirst() = playableGameTest {
        goToScene(SHRINE)
        toListening()
        ledger.coins = 9f
        ledger.names = emptyList()
        order(5)
        order(1)
        order(3)
        settle()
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

    @Test
    fun aGameLoadsWhatAnEarlierRunSaved() {
        playableGameTest {
            show {
                goToScene(SHRINE)
                ledger.motto = "long".repeat(5_000)
                order(1)
                advanceFrames(3)
            }
        }
        playableGameTest {
            goToScene(ROAD)
            assertEquals(0f, scribe.isSaved)
            order(2)
            show {
                advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { manager<GeneratedScenes>().shownScene == SHRINE }
                settle()
                assertEquals("long".repeat(5_000), ledger.motto, "Asked for before the storage was read, it waited.")
                assertEquals(1f, scribe.isSaved)
            }
        }
    }

    @Test
    fun aBeatNeverSavesOverAnEarlierRunsGameThePlayerDidNotTakeUp() {
        playableGameTest {
            show {
                goToScene(SHRINE)
                ledger.coins = 100f
                order(1)
                advanceFrames(3)
            }
        }
        playableGameTest {
            goToScene(SHRINE)
            toListening()
            show {
                advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { ledgerSaysSaved() }
                load()
                assertEquals(100f, ledger.coins)
                ledger.coins = 101f
                toListening()
                ledger.coins = 0f
                load()
                assertEquals(101f, ledger.coins, "Loaded, it is this run's.")
            }
        }
    }

    /**
     * Whether what the storage held was read: the game an earlier run saved has the coins no beat of this one saved.
     */
    private fun GameTest.ledgerSaysSaved(): Boolean {
        val text = manager<PersistenceManager>().generic("generated.save.0", "", { it }, { it }).value
        return "100" in text && manager<GeneratedProgress>().isThere
    }

    /**
     * Shows what the storage's Manager composes while [block] plays, which is what opens the storage.
     */
    private fun GameTest.show(block: () -> Unit) {
        val scene = ImageComposeScene(width = 10, height = 10, density = Density(1f)) { Composed(manager<PersistenceManager>()) }
        try {
            scene.render()
            block()
        } finally {
            scene.close()
        }
    }

    /**
     * What [manager] composes in a viewport, without one: a game whose viewport is gone would count as not being focused.
     */
    @Composable
    private fun Composed(manager: Manager) {
        COMPOSABLE.invoke(manager, WindowInsets(0, 0, 0, 0), currentComposer, 0)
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

    private fun GameTest.load() {
        val changes = manager<GeneratedScenes>().sceneChanges
        order(2)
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
        val COMPOSABLE: Method = Manager::class.java.getDeclaredMethod("Composable", WindowInsets::class.java, Composer::class.java, Int::class.java).apply { isAccessible = true }
        const val SHRINE = "Shrine"
        const val ROAD = "Road"
        const val PALMER = "Palmer"
        val storage: Preferences get() = Preferences.userRoot().node("com.example.playable")
    }
}

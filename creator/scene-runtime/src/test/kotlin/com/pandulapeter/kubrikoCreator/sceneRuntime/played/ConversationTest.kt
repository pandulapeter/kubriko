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

import com.example.playable.generated.GeneratedConversations
import com.example.playable.generated.GeneratedScenes
import com.example.playable.generated.KubrikoWiring
import com.example.playable.generated.Stenographer
import com.example.playable.generated.Talker
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.manager.StateManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Plays the conversations of `ConversationTypes`: what is said and chosen, how one ends, and what the types learn of it.
 */
class ConversationTest {

    @Test
    fun linesAreSaidOneAfterTheOtherUntilTheConversationIsOver() = playableGameTest {
        goToScene(HAMLET)
        val talker = place(Talker.metadata)
        advanceFrames(2)
        assertEquals("", dialogue.conversation)
        talker.order = 1f
        advanceFrames(2)
        assertEquals("Greeting", dialogue.conversation)
        assertEquals(1f to 0f, talker.started to talker.ended)
        assertEquals(1f to 1f, stenographer.isAnyHeld to stenographer.isGreetingHeld)
        assertSaid("The forge is hot.", by = null)
        goOn()
        assertSaid("What do you want?", by = "The old farrier")
        sayAll()
        assertEquals(listOf("Work"), dialogue.choices.map { it.text })
        assertSaid("What do you want?", by = "The old farrier")
        dialogue.choose(0)
        advanceFrames(2)
        assertEquals(1f, stenographer.work)
        assertTrue(dialogue.choices.isEmpty())
        assertSaid("Work, please.", by = "You")
        goOn()
        assertSaid("You did 1.", by = "Talker")
        advanceBy(milliseconds = 2_500)
        assertEquals("", dialogue.conversation)
        assertNull(dialogue.line)
        assertEquals(1f to 1f, talker.started to talker.ended)
        assertEquals(listOf(0f, 0f, 0f), listOf(stenographer.isAnyHeld, stenographer.isGreetingHeld, stenographer.isInterrupted))
    }

    @Test
    fun aLineIsSaidLetterByLetterAndGoingOnSaysTheRestOfItFirst() = playableGameTest {
        order(1)
        val first = dialogue.saidPart
        assertTrue(first < 1f)
        advanceFrames(3)
        assertTrue(dialogue.saidPart > first)
        dialogue.advance()
        advanceFrames(1)
        assertEquals(1f, dialogue.saidPart)
        assertSaid("Farewell 1", by = "You")
        dialogue.advance()
        advanceFrames(2)
        assertSaid("Farewell 2", by = "You")
    }

    @Test
    fun aQuestionOffersWhatItsConditionsAllowAndTheHighlightedChoiceIsTaken() = playableGameTest {
        goToScene(HAMLET)
        val talker = place(Talker.metadata)
        stenographer.mayLeave = 1f
        talker.order = 1f
        advanceFrames(2)
        goOn()
        sayAll()
        assertEquals(listOf("Work", "Nothing"), dialogue.choices.map { it.text })
        dialogue.choose(7)
        advanceFrames(2)
        assertEquals(2, dialogue.choices.size, "There is no eighth choice.")
        stenographer.order = 4f
        advanceFrames(2)
        assertEquals(1, dialogue.highlightedChoice)
        stenographer.order = 4f
        advanceFrames(2)
        assertEquals(0, dialogue.highlightedChoice, "It goes round.")
        dialogue.highlight(-1)
        advanceFrames(1)
        assertEquals(1, dialogue.highlightedChoice)
        order(3)
        assertEquals("", dialogue.conversation, "Nothing ends the conversation.")
        assertEquals(0f, stenographer.work)
        assertEquals(0f, stenographer.isInterrupted, "It ended itself.")
        assertEquals(1f, talker.ended)
    }

    @Test
    fun whatIsSaidInPassingIsShownForAWhileWithoutAConversation() = playableGameTest {
        goToScene(HAMLET)
        val talker = place(Talker.metadata)
        advanceFrames(2)
        talker.order = 4f
        advanceFrames(2)
        assertEquals("", dialogue.conversation)
        assertEquals(listOf(talker to "Hm 0"), dialogue.remarks.map { it.actor to it.line.text })
        advanceBy(300)
        talker.started = 1f
        talker.order = 4f
        advanceFrames(2)
        assertEquals(listOf("Hm 1"), dialogue.remarks.map { it.line.text }, "It takes the place of what was said before.")
        advanceBy(300)
        assertEquals(1, dialogue.remarks.size)
        advanceBy(300)
        assertEquals(emptyList(), dialogue.remarks)
    }

    @Test
    fun aQuestionWithNothingToChooseGoesOnWithThePlayer() = playableGameTest {
        order(5)
        assertSaid("Hm.", by = "You")
        sayAll()
        advanceFrames(30)
        assertSaid("Hm.", by = "You")
        assertEquals(0f, stenographer.rounds)
        dialogue.advance()
        advanceFrames(2)
        assertEquals("", dialogue.conversation)
        assertEquals(1f, stenographer.rounds)
    }

    @Test
    fun whatIsBeingSaidIsToldToCreator() = playableGameTest {
        goToScene(HAMLET)
        val talker = place(Talker.metadata)
        fun told() = KubrikoWiring.describeGame(kubriko).orEmpty().filterKeys { it.startsWith("conversation") }
        assertEquals(emptyMap(), told())
        talker.order = 1f
        advanceFrames(2)
        assertEquals(mapOf("conversation" to "Greeting", "conversation/line" to "The forge is hot."), told())
        goOn()
        sayAll()
        assertEquals(
            mapOf("conversation" to "Greeting", "conversation/speaker" to "The old farrier", "conversation/line" to "What do you want?", "conversation/choice/0" to "Work"),
            told(),
        )
    }

    @Test
    fun aQuestionInARepeatIsAskedEachTime() = playableGameTest {
        order(6)
        assertEquals(listOf("Right", "Wrong"), dialogue.choices.map { it.text })
        dialogue.choose(0)
        advanceFrames(4)
        assertEquals(1f, stenographer.rounds)
        assertEquals(listOf("Right", "Wrong"), dialogue.choices.map { it.text })
        dialogue.choose(1)
        advanceFrames(4)
        assertEquals("", dialogue.conversation)
        assertEquals(1f, stenographer.rounds)
    }

    @Test
    fun sectionsAreGoneBackToAndAnotherConversationFollows() = playableGameTest {
        order(1)
        assertSaid("Farewell 1", by = "You")
        goOn()
        assertSaid("Farewell 2", by = "You")
        goOn()
        assertEquals("Epilogue", dialogue.conversation)
        assertNull(dialogue.line, "It waits first.")
        advanceBy(milliseconds = 600)
        assertSaid("The end.", by = null)
        goOn()
        assertEquals("", dialogue.conversation)
        assertFalse(dialogue.wasInterrupted)
    }

    @Test
    fun onlyOneConversationIsHeldAtATimeAndARoutineWaitsForItsTurn() = playableGameTest {
        goToScene(HAMLET)
        val talker = place(Talker.metadata)
        order(1)
        talker.order = 1f
        advanceFrames(2)
        assertEquals("Farewell", dialogue.conversation, "A Block that only starts one does nothing meanwhile.")
        assertEquals(0f, talker.started)
        talker.order = 2f
        advanceFrames(5)
        assertEquals("Farewell", dialogue.conversation)
        order(2)
        advanceFrames(3)
        assertEquals("Greeting", dialogue.conversation)
        assertEquals(0f, talker.waited)
        order(2)
        advanceFrames(3)
        assertEquals("", dialogue.conversation)
        assertEquals(1f, talker.waited)
        assertEquals(1f, talker.started)
    }

    @Test
    fun aConversationIsCutShortWithItsActorItsSceneAndByABlock() = playableGameTest {
        goToScene(HAMLET)
        val talker = place(Talker.metadata)
        talker.order = 1f
        advanceFrames(2)
        talker.order = 3f
        advanceFrames(5)
        assertEquals("", dialogue.conversation, "Its Actor is gone.")
        assertEquals(1f, stenographer.isInterrupted)
        order(1)
        assertEquals("Farewell", dialogue.conversation)
        manager<GeneratedScenes>().goTo(PORT)
        awaitScene(PORT)
        advanceFrames(2)
        assertEquals("", dialogue.conversation, "Its Scene is gone.")
        assertTrue(dialogue.wasInterrupted)
        order(1)
        assertEquals("Farewell", dialogue.conversation)
        order(2)
        assertEquals("", dialogue.conversation, "A Block ended it.")
        assertTrue(dialogue.wasInterrupted)
    }

    @Test
    fun anActorAddedWithTheNextSceneStartsAConversationInPlaceOfTheLastScenes() = playableGameTest {
        goToScene(HAMLET)
        order(1)
        assertEquals("Farewell", dialogue.conversation)
        goToScene(QUAY)
        advanceFrames(2)
        assertEquals("Arrival", dialogue.conversation)
        assertSaid("Welcome!", by = "Harbor Master")
        assertTrue(dialogue.wasInterrupted)
        goOn()
        assertEquals("" to false, dialogue.conversation to dialogue.wasInterrupted)
    }

    @Test
    fun aPausedGameHoldsItsConversation() = playableGameTest {
        order(1)
        sayAll()
        manager<StateManager>().updateIsRunning(false)
        dialogue.advance()
        advanceFrames(10)
        assertSaid("Farewell 1", by = "You")
        manager<StateManager>().updateIsRunning(true)
        advanceFrames(3)
        assertSaid("Farewell 2", by = "You")
    }

    @Test
    fun aLineBeingShownAllocatesNothing() = playableGameTest {
        order(5)
        sayAll()
        assertNoFrameAllocates()
    }

    private val GameTest.dialogue get() = manager<GeneratedConversations>()
    private val GameTest.stenographer get() = manager<Stenographer>()

    private fun GameTest.order(number: Int) {
        stenographer.order = number.toFloat()
        advanceFrames(2)
    }

    private fun GameTest.assertSaid(text: String, by: String?) = assertEquals(text to by, dialogue.line?.text to dialogue.line?.speaker?.name)

    /**
     * Says the rest of the line at once, and plays on to where it is shown whole, with its choices if it has any.
     */
    private fun GameTest.sayAll() {
        dialogue.advance()
        advanceFrames(3)
    }

    /**
     * Goes on from the line to what is after it.
     */
    private fun GameTest.goOn() {
        sayAll()
        dialogue.advance()
        advanceFrames(3)
    }

    private companion object {
        const val HAMLET = "Hamlet"
        const val PORT = "Port"
        const val QUAY = "Quay"
    }
}

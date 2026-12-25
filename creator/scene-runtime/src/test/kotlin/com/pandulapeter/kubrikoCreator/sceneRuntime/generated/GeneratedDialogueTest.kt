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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.traits.Positionable
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Runs what a generated game plays its conversations with, as `codegen/GeneratedDialogue.kt` among core's resources has it, with
 * steps written as a conversation's code has them.
 */
class GeneratedDialogueTest {

    /**
     * Says one line in "Short", and in "Chained" goes on with "Short", and "Endless" goes on until it is cut short. "Question" is one
     * asked after a line, whose [answer] it keeps.
     */
    private class Conversations(isInSceneEditor: Boolean = false) : GeneratedDialogue(isInSceneEditor) {
        public override var sceneNumber = 0
        val log = mutableListOf<String>()
        var answer = 0
            private set

        override fun _log(message: String) {
            log += message
        }

        override fun play(conversation: String, deltaTimeInMilliseconds: Int) {
            when (conversation) {
                "Short" -> if (_routineStep == 0) {
                    _say(GeneratedLine("Hello there", _other("Villager")), seconds = 0.5f)
                    _routineStep = 1
                } else if (_isSaid()) {
                    _routineStep = -1
                }
                "Chained" -> {
                    _goOnWith("Short", _partner)
                    _routineStep = -1
                }
                "Endless" -> Unit
                "Question" -> when (_routineStep) {
                    0 -> {
                        _say(GeneratedLine("Well?"), isBeforeChoices = true)
                        _routineStep = 1
                    }
                    1 -> if (_isSaid()) {
                        _addChoice(1, GeneratedLine("Yes"))
                        _addChoice(2, GeneratedLine("No"))
                        _offer()
                        _routineStep = 2
                        awaitAnswer()
                    }
                    else -> awaitAnswer()
                }
                else -> _routineStep = -1
            }
        }

        private fun awaitAnswer() {
            val chosen = _chosen()
            if (chosen == -1) return
            answer = chosen
            _routineStep = -1
        }

        override fun castOf(conversation: String): List<String> = if (conversation == "Short") listOf("Smith") else emptyList()

        override fun speakerOf(member: String): GeneratedLineSpeaker? = if (member == "Smith") GeneratedLineSpeaker("The old smith", "smith") else null
    }

    private class Talker(override val castMember: String = "") : GeneratedSpeaker, GeneratedCastMember {
        var started = 0
        var ended = 0

        override fun _onConversationStarted() {
            started++
        }

        override fun _onConversationEnded() {
            ended++
        }
    }

    private fun playing(isInSceneEditor: Boolean = false, action: ManualKubriko.(Conversations) -> Unit) = Conversations(isInSceneEditor).let { conversations ->
        newManualKubriko(GeneratedCast(), conversations).use { it.action(conversations) }
    }

    private fun ManualKubriko.adding(vararg actors: Actor) {
        actorManager.add(*actors)
        actorManager.awaitProcessed()
    }

    @Test
    fun everyoneInAConversationIsToldOfItOnce() = playing { conversations ->
        val smith = Talker("Smith")
        val passerby = Talker()
        val bystander = Talker()
        adding(smith, passerby, bystander)
        val number = conversations.start("Short", smith)
        assertTrue(conversations.isPlaying && conversations.isHeld("Short"))
        tick()
        assertEquals("The old smith" to "smith", conversations.line?.speaker?.let { it.name to it.portrait })
        tick(count = 200)
        assertTrue(conversations.isOver(number))
        assertEquals(listOf("The conversation Short started.", "The conversation Short ended."), conversations.log)
        assertEquals(1 to 1, smith.started to smith.ended, "Smith is both the partner and one of the cast.")
        conversations.start("Short", passerby)
        tick()
        assertEquals("Villager", conversations.line?.speaker?.name)
        tick(count = 200)
        assertEquals(listOf(2 to 2, 1 to 1, 0 to 0), listOf(smith, passerby, bystander).map { it.started to it.ended })
    }

    @Test
    fun onlyOneOfManyThreadsStartsAConversation() = playing { conversations ->
        val started = AtomicInteger()
        val ready = CountDownLatch(1)
        val threads = List(8) {
            thread {
                ready.await()
                repeat(200) { if (conversations.start("Short") >= 0) started.incrementAndGet() }
            }
        }
        ready.countDown()
        threads.forEach { it.join() }
        assertEquals(1, started.get())
    }

    @Test
    fun aConversationGoingOnWithAnotherIsOverOnceItIsAndLeavesNoGapForAThird() = playing { conversations ->
        val chained = conversations.start("Chained")
        tick()
        assertTrue(conversations.isOver(chained))
        assertTrue(conversations.isHeld("Short"))
        assertEquals(-1, conversations.start("Other"))
        tick()
        assertEquals("Short", conversations.conversation)
    }

    @Test
    fun anActorAddedAMomentAfterItStartedAConversationIsHeardOutAndOneRemovedCutsItShort() = playing { conversations ->
        val talker = Talker()
        conversations.start("Short", talker)
        tick(count = 2)
        assertEquals("Short", conversations.conversation, "It isn't in the game's list yet.")
        adding(talker)
        tick(count = 2)
        assertEquals("Short", conversations.conversation)
        actorManager.remove(talker)
        actorManager.awaitProcessed()
        tick()
        assertEquals("", conversations.conversation)
        assertTrue(conversations.wasInterrupted)
        assertEquals(0, talker.ended, "It is gone, so nothing tells it.")
    }

    @Test
    fun aSceneChangeEndsAConversationAndOneStartedAfterItPlays() = playing { conversations ->
        conversations.start("Short")
        tick()
        conversations.sceneNumber++
        tick()
        assertTrue(conversations.wasInterrupted)
        assertNull(conversations.line)
        conversations.start("Short")
        tick()
        assertEquals("Short", conversations.conversation)
        tick(count = 200)
        assertFalse(conversations.wasInterrupted)
    }

    @Test
    fun oneStartedInTheNextSceneFollowsTheLastScenesWhichIsCutShort() = playing { conversations ->
        val old = conversations.start("Endless")
        tick()
        conversations.end()
        conversations.sceneNumber++
        val new = conversations.start("Short")
        assertTrue(new > old)
        assertTrue(conversations.isHeld("Short"))
        assertEquals(-1, conversations.start("Endless"), "One of this Scene waits already.")
        tick(count = 2)
        assertTrue(conversations.isOver(old) && !conversations.isOver(new))
        assertEquals("Short" to true, conversations.conversation to conversations.wasInterrupted)
        tick(count = 200)
        assertTrue(conversations.isOver(new) && !conversations.wasInterrupted)
        assertEquals(
            listOf("The conversation Endless started.", "The conversation Endless was cut short.", "The conversation Short started.", "The conversation Short ended."),
            conversations.log,
        )
    }

    @Test
    fun oneStartedRightBeforeASceneChangeNeverBegins() = playing { conversations ->
        val talker = Talker()
        adding(talker)
        val dropped = conversations.start("Short", talker)
        conversations.sceneNumber++
        tick()
        assertEquals("" to null, conversations.conversation to conversations.line)
        assertTrue(conversations.isOver(dropped) && conversations.wasInterrupted && !conversations.isPlaying)
        assertEquals(0 to 0, talker.started to talker.ended)
        assertEquals(listOf("The conversation Short was cut short."), conversations.log)
        val replaced = conversations.start("Endless")
        conversations.sceneNumber++
        val next = conversations.start("Short")
        tick()
        assertTrue(conversations.isOver(replaced) && !conversations.isOver(next))
        assertEquals("Short", conversations.conversation)
    }

    @Test
    fun oneWhoseActorIsRemovedBeforeItBeginsNeverDoes() = playing { conversations ->
        val talker = Talker()
        adding(talker)
        val number = conversations.start("Short", talker)
        actorManager.remove(talker)
        actorManager.awaitProcessed()
        tick()
        assertEquals("" to true, conversations.conversation to conversations.isOver(number))
        assertEquals(0, talker.started)
    }

    @Test
    fun oneStartedBeforeTheGameIsReadyIsHeldOnceItIs() {
        val conversations = Conversations()
        assertTrue(conversations.start("Short") >= 0)
        newManualKubriko(GeneratedCast(), conversations).use { game ->
            game.tick()
            assertEquals("Short", conversations.conversation)
        }
    }

    @Test
    fun aChoiceMadeBeforeTheChoicesAreShownAnswersNothing() = playing { conversations ->
        conversations.lettersPerSecond = 0f
        conversations.start("Question")
        tick()
        assertTrue(conversations.choices.isEmpty())
        conversations.choose(0)
        tick()
        assertEquals(listOf("Yes", "No"), conversations.choices.map { it.text })
        assertEquals(0, conversations.answer)
        conversations.choose(1)
        tick()
        assertEquals(2, conversations.answer)
    }

    @Test
    fun endingAConversationThatIsntHeldEndsNoLaterOne() = playing { conversations ->
        conversations.end()
        conversations.advance()
        conversations.start("Short")
        tick(count = 2)
        assertEquals("Short", conversations.conversation)
        assertTrue(conversations.saidPart < 1f, "Going on before it started says nothing of it.")
    }

    @Test
    fun whatAnActorSaysInPassingGoesWithIt() = playing { conversations ->
        val sign = Sign()
        conversations.sayAloud(sign, GeneratedLine("Welcome"), seconds = 10f)
        tick(count = 2)
        assertEquals(1, conversations.remarks.size, "It isn't in the game's list yet.")
        adding(sign)
        tick()
        conversations.sayAloud(sign, GeneratedLine(""), seconds = 10f)
        tick()
        assertEquals(emptyList(), conversations.remarks, "Saying nothing ends what was said.")
        conversations.sayAloud(sign, GeneratedLine("Goodbye"), seconds = 10f)
        tick()
        assertEquals(listOf("Goodbye"), conversations.remarks.map { it.line.text })
        actorManager.remove(sign)
        actorManager.awaitProcessed()
        tick()
        assertEquals(emptyList(), conversations.remarks)
    }

    @Test
    fun aRemarkIsAboveTheMiddleOfItsActorWhereverTheCameraIs() = playing { conversations ->
        val sign = Sign()
        adding(sign)
        conversations.sayAloud(sign, GeneratedLine("Welcome"), seconds = 10f)
        tick()
        val viewport = kubriko.get<ViewportManager>().apply { setHeadlessSize(Size(800f, 600f)) }
        assertEquals(Offset(500f, 350f), conversations.topOf(conversations.remarks.single()))
        viewport.setCameraPosition(SceneOffset(100f.sceneUnit, 0f.sceneUnit))
        assertEquals(Offset(400f, 350f), conversations.topOf(conversations.remarks.single()))
    }

    /**
     * 100 across, with its middle at 100, 100.
     */
    private class Sign : Positionable {
        override val body = BoxBody(initialPosition = SceneOffset(100f.sceneUnit, 100f.sceneUnit), initialSize = SceneSize(100f.sceneUnit, 100f.sceneUnit))
    }

    @Test
    fun aGameSayingLinesAtOnceSaysThemWhole() = playing { conversations ->
        conversations.lettersPerSecond = 0f
        conversations.start("Short")
        tick()
        assertEquals(1f, conversations.saidPart)
        tick(count = 40)
        assertEquals("", conversations.conversation, "It stays for its half second alone.")
    }

    @Test
    fun theSceneEditorHoldsNoConversation() = playing(isInSceneEditor = true) { conversations ->
        assertEquals(-1, conversations.start("Short"))
        tick(count = 2)
        assertEquals("" to false, conversations.conversation to conversations.isPlaying)
    }

    @Test
    fun anActorRemovedBeforeItWasInTheGameSaysNothingForLong() = playing { conversations ->
        conversations.sayAloud(Sign(), GeneratedLine("Welcome"), seconds = 10f)
        val number = conversations.start("Endless", Talker())
        tick(count = 5)
        assertEquals(1, conversations.remarks.size)
        assertFalse(conversations.isOver(number))
        tick(count = 60)
        assertEquals(emptyList(), conversations.remarks)
        assertTrue(conversations.isOver(number))
        assertEquals(listOf("The conversation Endless started.", "The conversation Endless was cut short."), conversations.log)
        assertTrue(conversations.wasInterrupted)
    }
}

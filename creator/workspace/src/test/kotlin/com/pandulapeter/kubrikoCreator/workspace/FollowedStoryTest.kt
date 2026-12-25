/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubriko.creatorSession.protocol.SessionCommand
import com.pandulapeter.kubriko.creatorSession.protocol.SessionMessage
import com.pandulapeter.kubriko.creatorSession.protocol.SessionMode
import com.pandulapeter.kubriko.creatorSession.protocol.SessionProtocol
import com.pandulapeter.kubrikoCreator.actors.GameStart
import com.pandulapeter.kubrikoCreator.actors.StoryReading
import com.pandulapeter.kubrikoCreator.session.GameLaunch
import com.pandulapeter.kubrikoCreator.session.GameLaunchPreparation
import com.pandulapeter.kubrikoCreator.testing.FakeSessionChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class FollowedStoryTest {
    private val launch = GameLaunch(File("/java"), "M", File("/game"), emptyList(), listOf(File("/game/classes")))
    private var values: Map<String, String> = mapOf("beat/Village" to "GetBread")
    private val channel = FakeSessionChannel().apply { answer = { if (it is SessionCommand.ReadGame) SessionMessage.GameRead(it.id, values) else SessionMessage.CommandDone(it.id) } }
    private val askedCount get() = channel.sent.count { it is SessionCommand.ReadGame }
    private lateinit var sessions: SessionController

    private fun TestScope.workspaceScope() = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler))

    private fun TestScope.follow(): FollowedStory {
        val scope = workspaceScope()
        sessions = SessionController(channel, ConsoleLog(), scope, FakeProjectBuilds(), runGame = { _, _ -> awaitCancellation() })
        return FollowedStory(sessions, scope)
    }

    private fun play(protocolVersion: Int = SessionProtocol.VERSION) {
        sessions.play(start = GameStart()) { GameLaunchPreparation.Ready(launch) }
        channel.receive(SessionMessage.Hello(protocolVersion, SessionMode.PLAY))
    }

    private fun at(beat: String) = StoryReading(listOf(StoryReading.Storyline("Village", beat = beat)))

    @Test
    fun theGameIsAskedAsLongAsItPlaysAndSomebodyFollows() = runTest {
        val story = follow()
        play()
        advanceTimeBy(5_000)
        assertEquals(0, askedCount, "Nobody follows it.")
        val following = workspaceScope().launch { story.reading.collect {} }
        assertEquals(at("GetBread"), story.reading.value)
        values = mapOf("beat/Village" to "FeedTheDucks")
        advanceTimeBy(101)
        assertEquals(at("FeedTheDucks"), story.reading.value)
        assertEquals(2, askedCount)
        following.cancel()
        advanceTimeBy(5_000)
        assertEquals(2, askedCount)
        workspaceScope().launch { story.reading.collect {} }
        sessions.stop()
        assertNull(story.reading.value)
        val askedWhilePlaying = askedCount
        advanceTimeBy(5_000)
        assertEquals(askedWhilePlaying, askedCount)
    }

    @Test
    fun aGameWithoutAStoryOrTooOldToTellIsAskedLessOften() = runTest {
        val story = follow()
        workspaceScope().launch { story.reading.collect {} }
        values = emptyMap()
        play()
        advanceTimeBy(3_500)
        assertNull(story.reading.value)
        assertEquals(4, askedCount)
        play(protocolVersion = 4)
        val asked = askedCount
        advanceTimeBy(3_000)
        assertEquals(asked, askedCount)
    }

    @Test
    fun aGameTooBusyToAnswerIsStillWhereItWas() = runTest {
        val story = follow()
        workspaceScope().launch { story.reading.collect {} }
        play()
        channel.answer = { null }
        val asked = askedCount
        // Past the time a request waits for its answer.
        advanceTimeBy(2_500)
        assertTrue(askedCount >= asked + 2, "The first one wasn't answered.")
        assertEquals(at("GetBread"), story.reading.value)
        channel.answer = { SessionMessage.CommandFailed(it.id, "No instances.") }
        advanceTimeBy(3_000)
        assertNull(story.reading.value)
    }

    @Test
    fun aRequestThatFailsIsFollowedByAnother() = runTest {
        val story = follow()
        workspaceScope().launch { story.reading.collect {} }
        val telling = channel.answer
        channel.answer = { if (it is SessionCommand.ReadGame) error("The connection broke.") else telling(it) }
        play()
        advanceTimeBy(3_000)
        assertNull(story.reading.value)
        channel.answer = telling
        advanceTimeBy(1_001)
        assertEquals(at("GetBread"), story.reading.value)
    }
}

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
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.session.GameLaunch
import com.pandulapeter.kubrikoCreator.session.GameLaunchPreparation
import com.pandulapeter.kubrikoCreator.template.TemplateUpgrade
import com.pandulapeter.kubrikoCreator.testing.FakeSessionChannel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class ShownStatesTest {
    private val channel = FakeSessionChannel()
    private val console = ConsoleLog()
    private val launch = GameLaunch(File("/java"), "M", File("/game"), emptyList(), listOf(File("/game/classes")))
    private val told get() = channel.sent.filterIsInstance<SessionCommand.ShowStates>().map { it.isShown }
    private val frontCount get() = channel.sent.count { it is SessionCommand.BringToFront }
    private val warnings get() = console.lines.value.entries.count { it == ConsoleEntry.Status(WorkspaceStatus.STATES_NEED_UPGRADE) }
    private var projectUpgrade: TemplateUpgrade = TemplateUpgrade.UpToDate
    private lateinit var sessions: SessionController

    private fun TestScope.createStates(): ShownStates {
        val scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler))
        sessions = SessionController(channel, console, scope, FakeProjectBuilds(), runGame = { _, _ -> awaitCancellation() })
        return ShownStates(sessions, console, { projectUpgrade }, scope)
    }

    private fun play(protocolVersion: Int = SessionProtocol.VERSION) {
        sessions.play(start = GameStart()) { GameLaunchPreparation.Ready(launch) }
        channel.receive(SessionMessage.Hello(protocolVersion, SessionMode.PLAY))
    }

    @Test
    fun everyGameIsToldAsItComesUpAndOneThatPlaysAsTheChoiceChanges() = runTest {
        val states = createStates()
        states.show(true)
        assertEquals(emptyList(), told)
        play()
        assertEquals(listOf(true), told)
        states.show(false)
        assertEquals(listOf(true, false), told)
        states.show(true)
        play()
        assertEquals(listOf(true, false, true, true), told)
        assertEquals(0, warnings)
    }

    @Test
    fun onlyAGameThatPlaysAsTheChoiceChangesComesToTheFrontToShowIt() = runTest {
        val states = createStates()
        states.show(true)
        play()
        assertEquals(0, frontCount)
        states.show(false)
        assertEquals(1, frontCount)
        channel.answer = { SessionMessage.CommandFailed(it.id, "No instances.") }
        states.show(true)
        assertEquals(1, frontCount)
    }

    @Test
    fun aGameThatPlaysAgainSinceItsReplacementFailedIsToldWhatChangedMeanwhile() = runTest {
        val states = createStates()
        states.show(true)
        play()
        repeat(2) { attempt ->
            val build = CompletableDeferred<Boolean>()
            sessions.play(start = GameStart(), compile = { build.await() }) { GameLaunchPreparation.Ready(launch) }
            if (attempt == 0) states.show(false)
            assertEquals(attempt + 1, told.size)
            build.complete(false)
            assertEquals(SessionState.Running(SessionMode.PLAY), sessions.state.value)
            assertEquals(listOf(true, false), told)
        }
        assertEquals(0, frontCount)
    }

    @Test
    fun aGameThatIsToShowNothingIsToldNothing() = runTest {
        createStates()
        play()
        assertEquals(emptyList(), told)
    }

    @Test
    fun aGameTooOldToShowThemIsSaidToNeedAnUpgrade() = runTest {
        createStates().show(true)
        play(protocolVersion = 4)
        assertEquals(emptyList(), told)
        assertEquals(1, warnings)
    }

    @Test
    fun aGameThatRefusesOrWhoseFilesAreOlderIsSaidToNeedAnUpgradeOnlyWhenItIsToShowThem() = runTest {
        val states = createStates()
        channel.answer = { SessionMessage.CommandFailed(it.id, "No instances.") }
        states.show(true)
        play()
        assertEquals(1, warnings)
        states.show(false)
        assertEquals(1, warnings)
        channel.answer = { SessionMessage.CommandDone(it.id) }
        projectUpgrade = TemplateUpgrade.Needed(changes = emptyList(), byHand = emptyList())
        states.show(true)
        assertEquals(2, warnings)
    }
}

/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.creatorSession.implementation

import com.pandulapeter.kubriko.creatorSession.protocol.KeyHold
import com.pandulapeter.kubriko.creatorSession.protocol.SessionCommand
import com.pandulapeter.kubriko.creatorSession.protocol.SessionMessage
import java.awt.AWTEvent
import java.awt.Component
import java.awt.Toolkit
import java.awt.event.AWTEventListener
import java.awt.event.KeyEvent
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlayCommandHandlerTest {
    private val received = mutableListOf<String>()
    private val sleeps = mutableListOf<Long>()
    private val listener = AWTEventListener { event ->
        if (event is KeyEvent) received += "${if (event.id == KeyEvent.KEY_PRESSED) "press" else "release"} ${KeyEvent.getKeyText(event.keyCode)}"
    }
    private val handler = PlayCommandHandler(send = {}, findWindow = { null }, sleep = { sleeps += it; received += "wait $it" })

    init {
        Toolkit.getDefaultToolkit().addAWTEventListener(listener, AWTEvent.KEY_EVENT_MASK)
    }

    @AfterTest
    fun tearDown() = Toolkit.getDefaultToolkit().removeAWTEventListener(listener)

    @Test
    fun keysAreNamedAsInKeyEvent() {
        assertEquals(KeyEvent.VK_LEFT, PlayCommandHandler.keyCodeOf("LEFT"))
        assertEquals(KeyEvent.VK_SPACE, PlayCommandHandler.keyCodeOf("space"))
        assertEquals(KeyEvent.VK_A, PlayCommandHandler.keyCodeOf("A"))
        assertNull(PlayCommandHandler.keyCodeOf("NOPE"))
    }

    @Test
    fun pressedKeysReachKubrikosKeyboardInputHeldTogetherAndReleasedInReverse() {
        handler.pressKeys(object : Component() {}, listOf(KeyEvent.VK_LEFT, KeyEvent.VK_SPACE), 250)
        assertEquals(
            listOf("press ${KeyEvent.getKeyText(KeyEvent.VK_LEFT)}", "press ${KeyEvent.getKeyText(KeyEvent.VK_SPACE)}", "wait 250", "release ${KeyEvent.getKeyText(KeyEvent.VK_SPACE)}", "release ${KeyEvent.getKeyText(KeyEvent.VK_LEFT)}"),
            received,
        )
    }

    @Test
    fun aFocusedWindowIsNotWaitedFor() {
        assertTrue(handler.awaitFocus { true })
        assertEquals(emptyList(), sleeps)
    }

    @Test
    fun focusThatArrivesLaterIsWaitedForAndGivenTimeToReachKubriko() {
        var checks = 0
        assertTrue(handler.awaitFocus { ++checks > 3 })
        assertEquals(listOf(20L, 20L, 20L, 100L), sleeps)
    }

    @Test
    fun focusThatNeverArrivesIsReportedAfterTwoSeconds() {
        assertFalse(handler.awaitFocus { false })
        assertEquals(2000L, sleeps.sum())
    }

    @Test
    fun whatAppearsLaterIsWaitedForUntilATimeout() {
        var checks = 0
        assertEquals("window", handler.poll(5000) { "window".takeIf { ++checks == 3 } })
        assertEquals(listOf(20L, 20L, 20L), sleeps)
        sleeps.clear()
        assertNull(handler.poll(100) { null })
        assertEquals(100L, sleeps.sum())
    }

    @Test
    fun commandsThatCantBeCarriedOutSayWhy() {
        assertEquals(SessionMessage.CommandFailed(1, "There's no key called NOPE."), handler.carryOut(SessionCommand.PressKeys(1, listOf("LEFT", "NOPE"), 100)))
        assertEquals(emptyList(), sleeps)
        assertEquals(SessionMessage.CommandFailed(2, "The game has no window yet."), handler.carryOut(SessionCommand.PressKeys(2, listOf("LEFT"), 100)))
        assertEquals(5000L, sleeps.sum())
        assertEquals(SessionMessage.CommandFailed(3, "The game has no window yet."), handler.carryOut(SessionCommand.CaptureScreen(3, 800)))
        assertEquals(SessionMessage.CommandFailed(4, "The game has no window yet."), handler.carryOut(SessionCommand.BringToFront(4)))
    }

    @Test
    fun drawnActorsAreWaitedForAndGivenTimeToReachTheScreen() {
        var checks = 0
        val handler = PlayCommandHandler(send = {}, findWindow = { null }, sleep = { sleeps += it }, hasActorsInView = { ++checks == 3 })
        assertEquals(SessionMessage.CommandDone(1), handler.carryOut(SessionCommand.AwaitActorsDrawn(1, 5000)))
        assertEquals(listOf(20L, 20L, 100L), sleeps)
    }

    @Test
    fun actorsThatAreNeverDrawnAreReportedAfterTheTimeout() {
        val handler = PlayCommandHandler(send = {}, findWindow = { null }, sleep = { sleeps += it }, hasActorsInView = { false })
        assertEquals(SessionMessage.CommandFailed(1, "The game drew no Actors within 200 ms."), handler.carryOut(SessionCommand.AwaitActorsDrawn(1, 200)))
        assertEquals(200L, sleeps.sum())
    }

    @Test
    fun anUnexpectedFailureIsAnsweredWithItsReason() {
        val handler = PlayCommandHandler(send = {}, findWindow = { null }, sleep = { sleeps += it }, hasActorsInView = { throw IllegalStateException("boom") })
        assertEquals(SessionMessage.CommandFailed(1, "boom"), handler.carryOut(SessionCommand.AwaitActorsDrawn(1, 5000)))
    }

    @Test
    fun anErrorIsAnsweredToo() {
        val handler = PlayCommandHandler(send = {}, findWindow = { null }, sleep = { sleeps += it }, hasActorsInView = { throw NoClassDefFoundError("com/example/Missing") })
        assertEquals(
            SessionMessage.CommandFailed(1, "java.lang.NoClassDefFoundError: com/example/Missing"),
            handler.carryOut(SessionCommand.AwaitActorsDrawn(1, 5000)),
        )
    }

    @Test
    fun gamesThatDontReportTheirInstancesAreNotWaitedFor() {
        val handler = PlayCommandHandler(send = {}, findWindow = { null }, sleep = { sleeps += it }, hasActorsInView = { null })
        assertEquals(
            SessionMessage.CommandFailed(1, "The game's CreatorEntryPoint doesn't report its Kubriko instances."),
            handler.carryOut(SessionCommand.AwaitActorsDrawn(1, 5000)),
        )
        assertEquals(emptyList(), sleeps)
    }

    @Test
    fun stepsAreCheckedBeforeAnyKeyIsPressed() {
        val steps = SessionCommand.PressKeySteps(1, listOf(KeyHold(listOf("LEFT"), 100), KeyHold(listOf("JUMP"), 100)))
        assertEquals(SessionMessage.CommandFailed(1, "There's no key called JUMP."), handler.carryOut(steps))
        assertTrue(received.isEmpty())
    }

    @Test
    fun gamesThatDontReportTheirInstancesCantCaptureTheirActors() {
        val handler = PlayCommandHandler(send = {}, findWindow = { error("not looked for") }, locateActors = { _, _ -> error("not asked") }, entryPointReportsInstances = { false })
        assertEquals(
            SessionMessage.CommandFailed(1, "The game's CreatorEntryPoint doesn't report its Kubriko instances."),
            handler.carryOut(SessionCommand.CaptureActors(1, 1280, listOf("Ship"))),
        )
    }

    @Test
    fun actorsAreCapturedOnlyOnceTheGameHasAWindow() {
        val handler = PlayCommandHandler(send = {}, findWindow = { null }, sleep = { sleeps += it }, locateActors = { _, _ -> error("not asked") }, entryPointReportsInstances = { true })
        assertEquals(SessionMessage.CommandFailed(1, "The game has no window yet."), handler.carryOut(SessionCommand.CaptureActors(1, 1280, listOf("Ship"))))
    }
}

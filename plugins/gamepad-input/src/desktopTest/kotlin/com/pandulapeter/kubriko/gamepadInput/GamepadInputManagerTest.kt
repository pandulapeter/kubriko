/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gamepadInput

import androidx.compose.runtime.Composable
import com.pandulapeter.kubriko.gamepadInput.implementation.GamepadEventHandler
import com.pandulapeter.kubriko.gamepadInput.implementation.RawGamepadState
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Runnable
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import javax.swing.SwingUtilities
import kotlin.concurrent.thread
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GamepadInputManagerTest {

    @Test
    fun stickInsideTheDeadZoneReadsZero() = withGamepads { kubriko, manager, handler, _ ->
        handler.connect(0).apply {
            leftStickX = 0.1f
            leftStickY = -0.1f
        }
        kubriko.tick()

        assertEquals(0f, manager.gamepads[0].leftStickX)
        assertEquals(0f, manager.gamepads[0].leftStickY)
    }

    @Test
    fun fullyDeflectedStickReadsOne() = withGamepads { kubriko, manager, handler, _ ->
        handler.connect(0).apply {
            leftStickX = -1f
            rightStickY = 1f
        }
        kubriko.tick()

        assertEquals(-1f, manager.gamepads[0].leftStickX, TOLERANCE)
        assertEquals(1f, manager.gamepads[0].rightStickY, TOLERANCE)
        assertEquals(1f, manager.gamepads[0].leftStickMagnitude, TOLERANCE)
    }

    @Test
    fun stickJustOutsideTheDeadZoneStartsNearZero() = withGamepads { kubriko, manager, handler, _ ->
        handler.connect(0).leftStickX = DEAD_ZONE + 0.01f
        kubriko.tick()

        assertTrue(manager.gamepads[0].leftStickX in 0.001f..0.05f, "${manager.gamepads[0].leftStickX}")
    }

    @Test
    fun rescaledStickKeepsItsDirection() = withGamepads { kubriko, manager, handler, _ ->
        handler.connect(0).apply {
            rightStickX = 0.3f
            rightStickY = -0.4f
        }
        kubriko.tick()

        val gamepad = manager.gamepads[0]
        assertEquals(0.3f / -0.4f, gamepad.rightStickX / gamepad.rightStickY, TOLERANCE)
        assertTrue(gamepad.rightStickMagnitude in 0f..0.5f)
    }

    @Test
    fun stickMagnitudeNeverExceedsOne() = withGamepads { kubriko, manager, handler, _ ->
        handler.connect(0).apply {
            leftStickX = 1f
            leftStickY = 1f
        }
        kubriko.tick()

        assertEquals(1f, manager.gamepads[0].leftStickMagnitude, TOLERANCE)
    }

    @Test
    fun triggerAboveTheThresholdPressesItsButton() = withGamepads { kubriko, manager, handler, actor ->
        val gamepad = handler.connect(0)
        kubriko.tick()
        actor.events.clear()

        gamepad.leftTrigger = TRIGGER_THRESHOLD + 0.1f
        kubriko.tick()
        assertTrue(manager.isButtonPressed(0, GamepadButton.LEFT_TRIGGER))

        gamepad.leftTrigger = TRIGGER_THRESHOLD
        kubriko.tick()
        assertFalse(manager.isButtonPressed(0, GamepadButton.LEFT_TRIGGER))

        assertEquals(listOf("pressed 0 LEFT_TRIGGER", "released 0 LEFT_TRIGGER"), actor.events)
    }

    @Test
    fun buttonChangesAreReportedOnceEach() = withGamepads { kubriko, _, handler, actor ->
        val gamepad = handler.connect(0)
        kubriko.tick()
        actor.events.clear()

        gamepad.setButton(GamepadButton.SOUTH, true)
        kubriko.tick(count = 2)
        gamepad.setButton(GamepadButton.EAST, true)
        kubriko.tick(count = 2)
        gamepad.setButton(GamepadButton.SOUTH, false)
        kubriko.tick(count = 2)

        assertEquals(listOf("pressed 0 SOUTH", "pressed 0 EAST", "released 0 SOUTH"), actor.events)
    }

    @Test
    fun aTapBetweenTwoSlowTicksIsReportedThoughThePlatformOnlyTellsWhatIsHeld() = withGamepads { kubriko, _, handler, actor ->
        val gamepad = handler.connect(0)
        val isHeld = AtomicBoolean(false)
        val pollsWhileHeld = AtomicInteger()
        handler.onPoll = {
            gamepad.setButton(GamepadButton.SOUTH, isHeld.get())
            if (isHeld.get()) pollsWhileHeld.incrementAndGet()
        }
        SwingUtilities.invokeAndWait { kubriko.tick(deltaTimeInMilliseconds = 200) }
        actor.events.clear()

        isHeld.set(true)
        awaitCondition { pollsWhileHeld.get() > 0 }
        isHeld.set(false)
        kubriko.tick(deltaTimeInMilliseconds = 200)
        assertEquals(listOf("pressed 0 SOUTH"), actor.events)

        kubriko.tick(deltaTimeInMilliseconds = 200)
        assertEquals(listOf("pressed 0 SOUTH", "released 0 SOUTH"), actor.events)
    }

    @Test
    fun aButtonTappedBetweenTheTicksOfAnotherThreadIsReported() = withGamepads { kubriko, _, handler, actor ->
        val pad = PolledButton(handler)
        kubriko.tick()
        actor.events.clear()

        pad.tap()
        kubriko.tick(count = 2)

        assertEquals(listOf("pressed 0 SOUTH", "released 0 SOUTH"), actor.events)
    }

    @Test
    fun aButtonTappedDuringALongTickIsReportedOnTheNextOne() = withGamepads { kubriko, _, handler, actor ->
        val pad = PolledButton(handler)
        kubriko.tick()
        actor.events.clear()

        actor.onNextState = pad::tap
        SwingUtilities.invokeAndWait {
            kubriko.tick()
            assertEquals(emptyList(), actor.events)
            kubriko.tick(count = 2)
        }

        assertEquals(listOf("pressed 0 SOUTH", "released 0 SOUTH"), actor.events)
    }

    /** As Android's window events do in a game with a tick source of its own. */
    @Test
    fun everyTapIsReportedOnceWhileTheMainThreadWritesAndAnotherOneTicks() = withGamepads { kubriko, _, handler, actor ->
        val gamepad = handler.connect(0)
        kubriko.tick()
        actor.events.clear()
        val tapCount = 20_000
        val reportedPresses = AtomicInteger()
        actor.onPressed = { reportedPresses.incrementAndGet() }
        val finishedTicks = AtomicInteger()
        val failure = AtomicReference<String>()
        val writer = thread(isDaemon = true) {
            repeat(tapCount) { tap ->
                gamepad.setButton(GamepadButton.SOUTH, true)
                gamepad.setButton(GamepadButton.SOUTH, false)
                // The second tick to finish from here on began after the tap.
                val ticksBefore = finishedTicks.get()
                while (reportedPresses.get() <= tap && finishedTicks.get() < ticksBefore + 2) Thread.onSpinWait()
                val reportedCount = reportedPresses.get()
                if (reportedCount != tap + 1) {
                    val outcome = if (reportedCount > tap) "told more than once" else "lost"
                    val ticks = finishedTicks.get() - ticksBefore
                    failure.set("A tap was $outcome: $reportedCount reported of ${tap + 1}, with $ticks ticks since the last one.")
                    return@thread
                }
            }
        }

        while (writer.isAlive) {
            kubriko.tick()
            finishedTicks.incrementAndGet()
        }
        kubriko.tick(count = 2)

        assertNull(failure.get())
        assertEquals(tapCount, reportedPresses.get())
    }

    @Test
    fun buttonsTappedWhileTheGameIsUnfocusedAreNotReportedOnceItIsBack() = withGamepads { kubriko, manager, handler, actor ->
        val gamepad = handler.connect(0)
        val virtualGamepad = manager.connectVirtualGamepad(1)
        kubriko.tick()
        actor.events.clear()

        kubriko.setFocused(false)
        gamepad.setButton(GamepadButton.SOUTH, true)
        gamepad.setButton(GamepadButton.SOUTH, false)
        virtualGamepad.press(GamepadButton.LEFT_TRIGGER)
        virtualGamepad.release(GamepadButton.LEFT_TRIGGER)
        kubriko.setFocused(true)
        kubriko.tick(count = 2)

        assertEquals(emptyList(), actor.events)
    }

    /** As on iOS, whose gamepads are only polled on the main thread, for a game that ticks on another one. */
    @Test
    fun aButtonLetGoOfWhileUnfocusedIsNotReportedBeforeTheFirstPollOnceTheFocusIsBack() = withGamepads { kubriko, _, handler, actor ->
        val requestedPolls = LinkedBlockingQueue<Runnable>()
        handler.isPollableHere = false
        handler.pollingDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) = requestedPolls.put(block)
        }
        val gamepad = handler.connect(0)
        handler.onPoll = { gamepad.setButton(GamepadButton.SOUTH, true) }
        kubriko.tick()
        requestedPolls.take().run()
        kubriko.tick()
        assertEquals(listOf("connected 0", "pressed 0 SOUTH"), actor.events)

        kubriko.setFocused(false)
        repeat(3) { SwingUtilities.invokeAndWait {} }
        kubriko.tick()
        handler.onPoll = { gamepad.setButton(GamepadButton.SOUTH, false) }
        kubriko.setFocused(true)
        kubriko.tick(count = 2)

        assertEquals(listOf("connected 0", "pressed 0 SOUTH", "released 0 SOUTH"), actor.events)
    }

    /** As with the viewport's tick source, which doesn't tick while the game is unfocused, and a poll that a tick doesn't wait for. */
    @Test
    fun aButtonHeldThroughAFocusLossIsOnlyReportedOnceItIsLetGoOf() = withGamepads { kubriko, manager, handler, actor ->
        val requestedPolls = LinkedBlockingQueue<Runnable>()
        handler.isPollableHere = false
        handler.pollingDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) = requestedPolls.put(block)
        }
        val gamepad = handler.connect(0)
        handler.onPoll = { gamepad.setButton(GamepadButton.SOUTH, true) }
        kubriko.tick()
        requestedPolls.take().run()
        kubriko.tick()
        val pollCount = handler.pollCount.get()

        kubriko.setFocused(false)
        repeat(3) { SwingUtilities.invokeAndWait {} }
        kubriko.setFocused(true)
        kubriko.tick(count = 2)
        // One requested before the loss may be cancelled.
        while (handler.pollCount.get() == pollCount) requestedPolls.take().run()
        kubriko.tick(count = 2)
        assertTrue(manager.isButtonPressed(0, GamepadButton.SOUTH))
        assertEquals(listOf("connected 0", "pressed 0 SOUTH"), actor.events)

        gamepad.setButton(GamepadButton.SOUTH, false)
        kubriko.tick()
        assertEquals(listOf("connected 0", "pressed 0 SOUTH", "released 0 SOUTH"), actor.events)
    }

    /** The loss of the focus reaches the polls later than the thread they run on, which is as good as always in one of the rounds. */
    @Test
    fun aPollRequestedBeforeTheFocusIsLostDoesNotRunAfterIt() = withGamepads { kubriko, _, handler, _ ->
        val stateManager = kubriko.kubriko.get<StateManager>()
        val requested = LinkedBlockingQueue<Unit>()
        val finished = LinkedBlockingQueue<Unit>()
        val isHeldBack = AtomicBoolean()
        val unfocusedPollCount = AtomicInteger()
        handler.isPollableHere = false
        handler.pollingDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                if (isHeldBack.compareAndSet(true, false)) {
                    requested.put(Unit)
                    while (stateManager.isFocused.value) Thread.onSpinWait()
                    block.run()
                    finished.put(Unit)
                } else {
                    block.run()
                }
            }
        }
        handler.onPoll = { if (!stateManager.isFocused.value) unfocusedPollCount.incrementAndGet() }
        handler.connect(0)
        kubriko.tick()

        repeat(30) {
            isHeldBack.set(true)
            requested.take()
            kubriko.setFocused(false)
            finished.take()
            kubriko.setFocused(true)
        }

        assertEquals(0, unfocusedPollCount.get())
    }

    @Test
    fun connectionChangesAreReportedAndCounted() = withGamepads { kubriko, manager, handler, actor ->
        handler.connect(0)
        handler.connect(2)
        kubriko.tick(count = 2)
        assertEquals(2, manager.connectedGamepadCount.value)

        handler.gamepads[0].reset()
        kubriko.tick(count = 2)
        assertEquals(1, manager.connectedGamepadCount.value)

        assertEquals(listOf("connected 0", "connected 2", "disconnected 0"), actor.events)
    }

    @Test
    fun disconnectingAPadReleasesItsHeldButtons() = withGamepads { kubriko, manager, handler, actor ->
        handler.connect(0).setButton(GamepadButton.SOUTH, true)
        kubriko.tick()
        actor.events.clear()

        handler.gamepads[0].reset()
        kubriko.tick()

        assertFalse(manager.isButtonPressed(0, GamepadButton.SOUTH))
        assertEquals(listOf("released 0 SOUTH", "disconnected 0"), actor.events)
    }

    /** The composition replaces a handler, on the main thread, whichever one the game ticks on. */
    @Test
    fun aReplacedHandlersPadIsReportedDisconnectedByTheNextTick() = withGamepads { kubriko, manager, handler, actor ->
        handler.connect(0).setButton(GamepadButton.SOUTH, true)
        kubriko.tick()
        actor.events.clear()

        manager.replaceHandler()

        assertEquals(emptyList(), actor.events)
        kubriko.tick(count = 2)
        assertEquals(listOf("released 0 SOUTH", "disconnected 0"), actor.events)
        assertEquals(0, manager.connectedGamepadCount.value)
    }

    @Test
    fun disconnectedPadReadsNeutralValues() = withGamepads { kubriko, manager, handler, _ ->
        handler.connect(0).apply {
            name = "Pad"
            leftStickX = 1f
            rightTrigger = 1f
            setButton(GamepadButton.NORTH, true)
        }
        kubriko.tick()

        handler.gamepads[0].reset()
        kubriko.tick()

        val gamepad = manager.gamepads[0]
        assertFalse(gamepad.isConnected)
        assertNull(gamepad.name)
        assertEquals(0f, gamepad.leftStickX)
        assertEquals(0f, gamepad.rightTrigger)
        assertFalse(gamepad.isPressed(GamepadButton.NORTH))
    }

    @Test
    fun stateIsHandedOverOnlyForConnectedPads() = withGamepads { kubriko, _, handler, actor ->
        handler.connect(1)
        kubriko.tick()
        actor.handledSlots.clear()

        kubriko.tick(count = 2)

        assertEquals(listOf(1, 1), actor.handledSlots)
    }

    @Test
    fun slotsOutsideTheRangeReportNoPressedButtons() = withGamepads { kubriko, manager, handler, _ ->
        handler.connect(0).setButton(GamepadButton.SOUTH, true)
        kubriko.tick()

        assertTrue(manager.isButtonPressed(0, GamepadButton.SOUTH))
        assertFalse(manager.isButtonPressed(-1, GamepadButton.SOUTH))
        assertFalse(manager.isButtonPressed(GamepadInputManager.MAX_GAMEPAD_COUNT, GamepadButton.SOUTH))
    }

    private fun withGamepads(block: (ManualKubriko, GamepadInputManagerImpl, FakeGamepadEventHandler, RecordingActor) -> Unit) {
        val handler = FakeGamepadEventHandler()
        val manager = GamepadInputManagerImpl(
            deadZone = DEAD_ZONE,
            triggerThreshold = TRIGGER_THRESHOLD,
            isLoggingEnabled = false,
            instanceNameForLogging = null,
            initialGamepadEventHandler = handler,
        )
        val kubriko = newManualKubriko(
            ActorManager.newInstance(shouldComposeLayers = false),
            manager,
        )
        try {
            val actor = RecordingActor()
            kubriko.actorManager.add(actor)
            handler.connect(PROBE_SLOT)
            kubriko.tickUntil { actor.hasReceivedState }
            handler.gamepads[PROBE_SLOT].reset()
            kubriko.tick()
            actor.events.clear()
            block(kubriko, manager, handler, actor)
        } finally {
            kubriko.dispose()
        }
    }

    private class FakeGamepadEventHandler : GamepadEventHandler {
        lateinit var gamepads: Array<RawGamepadState>

        @Volatile
        override var pollingDispatcher: CoroutineDispatcher = Dispatchers.Default

        @Volatile
        override var isPollableHere = true

        fun connect(index: Int) = gamepads[index].also { it.isConnected = true }

        @Composable
        override fun isValid() = true

        override fun startListening(gamepads: Array<RawGamepadState>) {
            this.gamepads = gamepads
        }

        override fun stopListening() = Unit

        /** What the platform has to say on every poll. */
        @Volatile
        var onPoll: () -> Unit = {}

        val pollCount = AtomicInteger()

        override fun poll() {
            onPoll()
            gamepads.forEach { it.isOutdated = false }
            pollCount.incrementAndGet()
        }
    }

    /** A button of the gamepad in the first slot that a platform only tells of when polled. */
    private class PolledButton(handler: FakeGamepadEventHandler) {
        private val isHeld = AtomicBoolean()
        private val pollsWhileHeld = AtomicInteger()

        init {
            val gamepad = handler.connect(0)
            handler.onPoll = {
                val isPressed = isHeld.get()
                gamepad.setButton(GamepadButton.SOUTH, isPressed)
                if (isPressed) pollsWhileHeld.incrementAndGet()
            }
        }

        /** Holds the button until it was polled. */
        fun tap() {
            isHeld.set(true)
            awaitCondition { pollsWhileHeld.get() > 0 }
            isHeld.set(false)
        }
    }

    private class RecordingActor : GamepadInputAware {
        var hasReceivedState = false
        var onNextState: () -> Unit = {}
        var onPressed: () -> Unit = {}
        val events = mutableListOf<String>()
        val handledSlots = mutableListOf<Int>()

        override fun handleGamepadState(gamepad: GamepadState) {
            hasReceivedState = true
            handledSlots.add(gamepad.index)
            onNextState.also { onNextState = {} }()
        }

        override fun onGamepadButtonPressed(gamepad: GamepadState, button: GamepadButton) {
            events.add("pressed ${gamepad.index} $button")
            onPressed()
        }

        override fun onGamepadButtonReleased(gamepad: GamepadState, button: GamepadButton) {
            events.add("released ${gamepad.index} $button")
        }

        override fun onGamepadConnected(gamepad: GamepadState) {
            events.add("connected ${gamepad.index}")
        }

        override fun onGamepadDisconnected(gamepad: GamepadState) {
            events.add("disconnected ${gamepad.index}")
        }
    }

    private companion object {
        const val DEAD_ZONE = 0.2f
        const val TRIGGER_THRESHOLD = 0.5f
        const val PROBE_SLOT = 3
        const val TOLERANCE = 0.0001f
    }
}

/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.pointerInput

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerId
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlinx.collections.immutable.PersistentMap
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.LockSupport
import javax.swing.SwingUtilities
import kotlin.concurrent.thread
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The pointers are pressed, moved, and released on a thread of their own, as they are on the main thread of a game that
 * ticks on another one.
 */
class PointerThreadingTest {

    @Test
    fun everyTappedPointerIsReportedByATickWithItsButton() = withPointers { kubriko, manager, actor ->
        val button = PointerButton.Secondary
        val reportedIds = HashSet<PointerId>()
        val idsWithoutButton = HashSet<PointerId>()
        actor.onActivePointers = { pointers ->
            pointers.keys.forEach { id ->
                if (reportedIds.add(id) && button !in manager.getPressedButtons(id)) idsWithoutButton += id
            }
        }

        kubriko.tickDuring {
            repeat(TAP_COUNT) {
                val id = PointerId(FIRST_TAPPED_ID + it)
                manager.pressPointer(id, Offset(it.toFloat(), 0f), button)
                manager.movePointer(id, Offset(it.toFloat(), 1f))
                manager.releasePointer(id)
            }
        }

        assertEquals(0, TAP_COUNT - reportedIds.size, "Pointers never reported, of $TAP_COUNT.")
        assertEquals(0, idsWithoutButton.size, "Pointers reported without their button, of $TAP_COUNT.")
        assertTrue(manager.pressedPointerPositions.value.isEmpty())
    }

    @Test
    fun aHeldPointerEndsUpWhereItWasMovedLast() = withPointers { kubriko, manager, actor ->
        var latestPointers: Map<PointerId, Offset> = emptyMap()
        actor.onActivePointers = { latestPointers = it }
        repeat(ROUND_COUNT) { round ->
            val expected = List(3) { PointerId(it.toLong()) to Offset(round.toFloat(), it.toFloat()) }
            kubriko.tickDuring {
                expected.forEach { (id, _) -> manager.pressPointer(id, Offset.Zero) }
                expected.forEach { (id, position) -> manager.movePointer(id, position) }
            }
            assertEquals(expected.toMap(), latestPointers, "Round $round")
            expected.forEach { (id, _) -> manager.releasePointer(id) }
        }
    }

    /**
     * Every tick has to report what a single thread would have, had it ticked somewhere between the same presses, moves,
     * releases, and changes of the focus.
     */
    @Test
    fun ticksReportWhatTheyWouldBetweenThePressesMovesAndReleases() = ticksReportWhatTheyWould(isActiveAboveViewport = false)

    @Test
    fun ticksReportTheSameWithinALetterboxedViewport() = ticksReportWhatTheyWould(isActiveAboveViewport = true)

    private fun ticksReportWhatTheyWould(isActiveAboveViewport: Boolean) = withPointers(isActiveAboveViewport) { kubriko, manager, actor ->
        val seed = System.nanoTime()
        println("Seed: $seed")
        val random = Random(seed)
        repeat(ROUND_COUNT) { round ->
            val steps = randomSteps(random)
            val pauses = IntArray(steps.size) { random.nextInt(MAXIMUM_PAUSE) }
            // A change of the focus takes long enough for a tick to come between any two steps, unless the ticks are far apart too.
            val tickPause = if (steps.any { it is Step.LoseFocus }) random.nextLong(MAXIMUM_TICK_PAUSE_IN_NANOSECONDS) else 0L
            val reports = mutableListOf<Map<PointerId, Offset>>()
            actor.steps.clear()

            kubriko.tickDuring(
                beforeTick = {
                    LockSupport.parkNanos(tickPause)
                    actor.latestActivePointers = emptyMap()
                },
                afterTick = { reports += actor.latestActivePointers },
            ) {
                steps.forEachIndexed { index, step ->
                    repeat(pauses[index]) { Thread.onSpinWait() }
                    when (step) {
                        is Step.Press -> manager.pressPointer(step.id, step.position)
                        is Step.Move -> manager.movePointer(step.id, step.position)
                        is Step.Release -> manager.releasePointer(step.id)
                        is Step.LoseFocus -> kubriko.setFocusedAndWait(false)
                        is Step.RegainFocus -> kubriko.setFocusedAndWait(true)
                        is Step.PressUnfocused -> {
                            manager.pressPointer(step.id, step.position)
                            manager.movePointer(step.id, step.position)
                        }
                    }
                }
            }

            val message = "Seed $seed, round $round: $steps were reported as $reports."
            assertTrue(canExplain(steps, reports), message)
            assertEquals(steps.flatMap { it.reported }, actor.steps, message)
        }
    }

    private sealed interface Step {
        /** What an actor has to hear of this. */
        val reported: List<Step> get() = listOf(this)

        data class Press(val id: PointerId, val position: Offset) : Step
        data class Move(val id: PointerId, val position: Offset) : Step
        data class Release(val id: PointerId, val position: Offset) : Step

        /** Releases every pointer at once. */
        data class LoseFocus(val held: Map<PointerId, Offset>) : Step {
            override val reported get() = held.map { (id, position) -> Release(id, position) }
        }
        data class PressUnfocused(val id: PointerId, val position: Offset) : Step {
            override val reported get() = emptyList<Step>()
        }
        data object RegainFocus : Step {
            override val reported get() = emptyList<Step>()
        }
    }

    /** Ends with every pointer released and the game focused. */
    private fun randomSteps(random: Random): List<Step> {
        val held = LinkedHashMap<PointerId, Offset>()
        var isFocused = true
        val steps = MutableList(random.nextInt(1, MAXIMUM_STEP_COUNT)) { index ->
            val id = PointerId(random.nextLong(3))
            val position = Offset(index.toFloat(), id.value.toFloat())
            val heldPosition = held[id]
            when {
                !isFocused && random.nextInt(3) == 0 -> Step.RegainFocus.also { isFocused = true }
                !isFocused -> Step.PressUnfocused(id, position)
                random.nextInt(FOCUS_LOSS_RARITY) == 0 -> Step.LoseFocus(held.toMap()).also {
                    held.clear()
                    isFocused = false
                }

                heldPosition == null -> Step.Press(id, position).also { held[id] = position }
                random.nextInt(3) == 0 -> Step.Release(id, heldPosition).also { held.remove(id) }
                else -> Step.Move(id, position).also { held[id] = position }
            }
        }
        return steps + if (isFocused) held.map { (id, position) -> Step.Release(id, position) } else listOf(Step.RegainFocus)
    }

    /** Whether there is a place among [steps] for each of the ticks, in order, that explains what it reported. */
    private fun canExplain(steps: List<Step>, reports: List<Map<PointerId, Offset>>): Boolean {
        val heldAfter = steps.runningFold(emptyMap<PointerId, Offset>()) { held, step ->
            when (step) {
                is Step.Press -> held + (step.id to step.position)
                is Step.Move -> held + (step.id to step.position)
                is Step.Release -> held - step.id
                is Step.LoseFocus -> emptyMap()
                is Step.PressUnfocused, is Step.RegainFocus -> held
            }
        }
        var places = setOf(0)
        reports.forEach { report ->
            val nextPlaces = mutableSetOf<Int>()
            places.forEach { previousPlace ->
                val tapped = mutableMapOf<PointerId, Offset>()
                for (place in previousPlace..steps.size) {
                    if (place > previousPlace) {
                        when (val step = steps[place - 1]) {
                            is Step.Press -> tapped[step.id] = step.position
                            is Step.LoseFocus -> tapped.clear()
                            else -> Unit
                        }
                    }
                    if (tapped + heldAfter[place] == report) nextPlaces += place
                }
            }
            places = nextPlaces
        }
        return steps.size in places
    }

    /** Returns once the manager has heard of it, which it does in events of the main thread that follow. */
    private fun ManualKubriko.setFocusedAndWait(isFocused: Boolean) {
        setFocused(isFocused)
        repeat(3) { SwingUtilities.invokeAndWait {} }
    }

    /** Ticks on this thread for as long as [write] runs on another one, and once more after. */
    private fun ManualKubriko.tickDuring(beforeTick: () -> Unit = {}, afterTick: () -> Unit = {}, write: () -> Unit) {
        val failure = AtomicReference<Throwable>()
        val writer = thread {
            try {
                write()
            } catch (throwable: Throwable) {
                failure.set(throwable)
            }
        }
        do {
            val isLastTick = !writer.isAlive
            beforeTick()
            tick()
            afterTick()
        } while (!isLastTick)
        assertNull(failure.get()?.stackTraceToString(), "The thread of the input failed.")
    }

    private fun withPointers(
        isActiveAboveViewport: Boolean = false,
        block: (ManualKubriko, PointerInputManager, RecordingActor) -> Unit,
    ) {
        val manager = PointerInputManager.newInstance(isActiveAboveViewport = isActiveAboveViewport) as PointerInputManagerImpl
        manager.rootOffset.value = Offset(20f, 0f)
        manager.viewportOffset.value = Offset(70f, 120f)
        newManualKubriko(ActorManager.newInstance(shouldComposeLayers = false), StateManager.newInstance(focusDebounce = 0), manager).use { kubriko ->
            val actor = RecordingActor()
            kubriko.actorManager.add(actor)
            kubriko.tickUntil {
                manager.pressPointer(PROBE_POINTER, Offset.Zero)
                manager.releasePointer(PROBE_POINTER)
                actor.steps.isNotEmpty()
            }
            kubriko.tick(count = 2)
            block(kubriko, manager, actor)
        }
    }

    private class RecordingActor : PointerInputAware {
        val steps = mutableListOf<Step>()
        var latestActivePointers: Map<PointerId, Offset> = emptyMap()
        var onActivePointers: (Map<PointerId, Offset>) -> Unit = {}

        override fun handleActivePointers(pointers: PersistentMap<PointerId, Offset>) {
            latestActivePointers = pointers
            onActivePointers(pointers)
        }

        override fun onPointerPressed(pointerId: PointerId, screenOffset: Offset, button: PointerButton, pressedButtons: PointerButtonSet) {
            steps += Step.Press(pointerId, screenOffset)
        }

        override fun onPointerOffsetChanged(pointerId: PointerId?, screenOffset: Offset) {
            steps += Step.Move(pointerId ?: return, screenOffset)
        }

        override fun onPointerReleased(pointerId: PointerId, screenOffset: Offset, button: PointerButton, pressedButtons: PointerButtonSet) {
            steps += Step.Release(pointerId, screenOffset)
        }
    }

    private companion object {
        const val TAP_COUNT = 20_000
        const val FIRST_TAPPED_ID = 1_000L
        const val ROUND_COUNT = 2_000
        const val MAXIMUM_STEP_COUNT = 24
        const val FOCUS_LOSS_RARITY = 60
        const val MAXIMUM_PAUSE = 60
        const val MAXIMUM_TICK_PAUSE_IN_NANOSECONDS = 3_000_000L
        val PROBE_POINTER = PointerId(99L)
    }
}

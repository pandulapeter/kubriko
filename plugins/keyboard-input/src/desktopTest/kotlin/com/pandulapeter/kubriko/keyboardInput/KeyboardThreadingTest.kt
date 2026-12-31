/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.keyboardInput

import androidx.compose.ui.input.key.Key
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlinx.collections.immutable.ImmutableSet
import java.util.concurrent.atomic.AtomicInteger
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
 * The keys go down and up on a thread of their own, as they do on the main thread of a game that ticks on another one.
 */
class KeyboardThreadingTest {

    @Test
    fun everyTappedKeyIsReportedByATick() = withKeyboard { kubriko, manager, actor ->
        val keys = List(TAP_COUNT) { Key(FIRST_TAPPED_KEY_CODE + it) }
        val reportedKeys = HashSet<Key>()
        actor.onActiveKeys = reportedKeys::addAll

        kubriko.tickDuring {
            keys.forEach { key ->
                manager.pressKey(key)
                manager.releaseKey(key)
            }
        }

        assertEquals(0, keys.count { it !in reportedKeys }, "Keys never reported, of ${keys.size}.")
    }

    @Test
    fun aHeldKeyIsPressedWhileOthersAreReleased() = withKeyboard { _, manager, _ ->
        // Odd while the key is held.
        val holdCount = AtomicInteger()
        val writer = thread {
            repeat(TAP_COUNT) {
                manager.pressKey(Key.B)
                manager.pressKey(Key.A)
                holdCount.incrementAndGet()
                manager.releaseKey(Key.B)
                holdCount.incrementAndGet()
                manager.releaseKey(Key.A)
            }
        }
        var missedCount = 0
        while (writer.isAlive) {
            val hold = holdCount.get()
            if (hold % 2 == 1 && !manager.isKeyPressed(Key.A) && holdCount.get() == hold) missedCount++
        }

        assertEquals(0, missedCount, "Times a held key was reported as not pressed.")
    }

    /**
     * Every tick has to report what a single thread would have, had it ticked somewhere between the same presses, releases,
     * and changes of the focus.
     */
    @Test
    fun ticksReportWhatTheyWouldBetweenThePressesAndReleases() = withKeyboard { kubriko, manager, actor ->
        val seed = System.nanoTime()
        println("Seed: $seed")
        val random = Random(seed)
        repeat(ROUND_COUNT) { round ->
            val steps = randomSteps(random)
            val pauses = IntArray(steps.size) { random.nextInt(MAXIMUM_PAUSE) }
            // A change of the focus takes long enough for a tick to come between any two steps, unless the ticks are far apart too.
            val tickPause = if (steps.any { it is Step.LoseFocus }) random.nextLong(MAXIMUM_TICK_PAUSE_IN_NANOSECONDS) else 0L
            val reports = mutableListOf<Set<Key>?>()
            actor.pressedKeys.clear()
            actor.releasedKeys.clear()

            kubriko.tickDuring(
                beforeTick = {
                    LockSupport.parkNanos(tickPause)
                    actor.latestActiveKeys = null
                },
                afterTick = { reports += actor.latestActiveKeys },
            ) {
                steps.forEachIndexed { index, step ->
                    repeat(pauses[index]) { Thread.onSpinWait() }
                    when (step) {
                        is Step.Press -> manager.pressKey(step.key)
                        is Step.Release -> manager.releaseKey(step.key)
                        is Step.ReleaseAll -> manager.releaseAllActiveKeys()
                        is Step.LoseFocus -> kubriko.setFocusedAndWait(false)
                        is Step.RegainFocus -> kubriko.setFocusedAndWait(true)
                        is Step.PressUnfocused -> manager.pressKey(step.key)
                        is Step.Unfocus, is Step.ForgetTaps -> Unit
                    }
                }
            }

            val message = "Seed $seed, round $round: $steps were reported as $reports."
            assertTrue(canExplain(steps.flatMap { it.changes }, reports), message)
            reports.zipWithNext { previous, next -> assertTrue(!previous.isNullOrEmpty() || next == null || next.isNotEmpty(), message) }
            assertEquals(steps.filterIsInstance<Step.Press>().map { it.key }, actor.pressedKeys, message)
            assertEquals(steps.flatMap { it.changes }.filterIsInstance<Step.Release>().map { it.key }, actor.releasedKeys, message)
        }
    }

    private sealed interface Step {
        /** The changes this makes one by one, between any two of which a tick may come. */
        val changes: List<Step> get() = listOf(this)

        data class Press(val key: Key) : Step
        data class Release(val key: Key) : Step
        data object ForgetTaps : Step
        data object Unfocus : Step
        data object RegainFocus : Step

        /** Not to be heard of. */
        data class PressUnfocused(val key: Key) : Step {
            override val changes get() = emptyList<Step>()
        }
        data class LoseFocus(val keys: List<Key>) : Step {
            override val changes get() = listOf(Unfocus) + keys.map(::Release) + ForgetTaps
        }
        data class ReleaseAll(val keys: List<Key>) : Step {
            override val changes get() = keys.map(::Release) + ForgetTaps
        }
    }

    /** Ends with every key released and the game focused. */
    private fun randomSteps(random: Random): List<Step> {
        val held = LinkedHashSet<Key>()
        var isFocused = true
        val steps = MutableList(random.nextInt(1, MAXIMUM_STEP_COUNT)) {
            val key = KEYS.random(random)
            when {
                !isFocused && random.nextInt(3) == 0 -> Step.RegainFocus.also { isFocused = true }
                !isFocused -> Step.PressUnfocused(key)
                random.nextInt(FOCUS_LOSS_RARITY) == 0 -> Step.LoseFocus(held.toList()).also {
                    held.clear()
                    isFocused = false
                }

                random.nextInt(12) == 0 -> Step.ReleaseAll(held.toList()).also { held.clear() }
                held.add(key) -> Step.Press(key)
                else -> Step.Release(key).also { held.remove(key) }
            }
        }
        return steps + if (isFocused) held.map(Step::Release) else listOf(Step.RegainFocus)
    }

    /** Whether there is a place among [changes] for each of the ticks, in order, that explains what it reported. */
    private fun canExplain(changes: List<Step>, reports: List<Set<Key>?>): Boolean {
        val heldAfter = changes.runningFold(emptySet<Key>()) { held, change ->
            when (change) {
                is Step.Press -> held + change.key
                is Step.Release -> held - change.key
                else -> held
            }
        }
        val isFocusedAfter = changes.runningFold(true) { isFocused, change ->
            if (change is Step.Unfocus) false else isFocused || change is Step.RegainFocus
        }
        var places = setOf(0)
        reports.forEach { report ->
            val nextPlaces = mutableSetOf<Int>()
            places.forEach { previousPlace ->
                val tapped = mutableSetOf<Key>()
                for (place in previousPlace..changes.size) {
                    if (place > previousPlace) {
                        when (val change = changes[place - 1]) {
                            is Step.Press -> tapped += change.key
                            is Step.ForgetTaps -> tapped.clear()
                            else -> Unit
                        }
                    }
                    val expected = if (isFocusedAfter[place]) heldAfter[place] + tapped else emptySet()
                    if (expected == report.orEmpty()) nextPlaces += place
                }
            }
            places = nextPlaces
        }
        return changes.size in places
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

    private fun withKeyboard(block: (ManualKubriko, KeyboardInputManagerImpl, RecordingActor) -> Unit) {
        val manager = KeyboardInputManager.newInstance() as KeyboardInputManagerImpl
        newManualKubriko(ActorManager.newInstance(shouldComposeLayers = false), StateManager.newInstance(focusDebounce = 0), manager).use { kubriko ->
            val actor = RecordingActor()
            kubriko.actorManager.add(actor)
            kubriko.tickUntil {
                manager.pressKey(Key.Z)
                manager.releaseKey(Key.Z)
                actor.pressedKeys.isNotEmpty()
            }
            kubriko.tick(count = 2)
            block(kubriko, manager, actor)
        }
    }

    private class RecordingActor : KeyboardInputAware {
        val pressedKeys = mutableListOf<Key>()
        val releasedKeys = mutableListOf<Key>()
        var latestActiveKeys: Set<Key>? = null
        var onActiveKeys: (Set<Key>) -> Unit = {}

        override fun handleActiveKeys(activeKeys: ImmutableSet<Key>) {
            latestActiveKeys = activeKeys
            onActiveKeys(activeKeys)
        }

        override fun onKeyPressed(key: Key) {
            pressedKeys += key
        }

        override fun onKeyReleased(key: Key) {
            releasedKeys += key
        }
    }

    private companion object {
        const val TAP_COUNT = 20_000
        const val FIRST_TAPPED_KEY_CODE = 1_000_000L
        const val ROUND_COUNT = 2_000
        const val MAXIMUM_STEP_COUNT = 24
        const val FOCUS_LOSS_RARITY = 60
        const val MAXIMUM_PAUSE = 60
        const val MAXIMUM_TICK_PAUSE_IN_NANOSECONDS = 3_000_000L
        val KEYS = listOf(Key.A, Key.B, Key.C, Key.D)
    }
}

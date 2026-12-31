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
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * A headless instance is never shown, so it stays focused: what focus loss does to the held keys is called directly.
 */
class KeyboardInputManagerTest {

    @Test
    fun checkingWhetherAKeyIsHeldAllocatesNothing() = withKeyboard { _, manager, _ ->
        manager.onKeyPressed(Key.DirectionLeft)
        manager.onKeyPressed(Key.W)
        var heldCount = 0
        val allocated = measureAllocatedBytesPerRun {
            if (manager.isKeyPressed(Key.DirectionLeft)) heldCount++
            if (manager.isKeyPressed(Key.DirectionRight)) heldCount++
            if (manager.isKeyPressed(Key.W)) heldCount++
            if (manager.isKeyPressed(Key.S)) heldCount++
        }
        assertTrue(heldCount > 0)
        assertTrue(allocated < 1.0, "Checking four keys allocated $allocated bytes.")
    }

    @Test
    fun aKeyIsHeldFromItsPressUntilItsRelease() = withKeyboard { _, manager, _ ->
        manager.onKeyPressed(Key.A)
        manager.onKeyPressed(Key.D)
        assertTrue(manager.isKeyPressed(Key.A) && manager.isKeyPressed(Key.D))
        manager.onKeyReleased(Key.A)
        assertFalse(manager.isKeyPressed(Key.A))
        assertTrue(manager.isKeyPressed(Key.D))
        manager.onKeyReleased(Key.D)
        assertFalse(manager.isKeyPressed(Key.D))
    }

    @Test
    fun keyTappedBetweenTwoTicksIsReportedForExactlyOneTick() = withKeyboard { kubriko, manager, actor ->
        manager.onKeyPressed(Key.A)
        manager.onKeyReleased(Key.A)
        kubriko.tick(count = 3)

        assertEquals(listOf(setOf(Key.A), emptySet()), actor.activeKeySets)
    }

    @Test
    fun heldKeyIsReportedEveryTickAndItsReleaseOnce() = withKeyboard { kubriko, manager, actor ->
        manager.onKeyPressed(Key.A)
        kubriko.tick(count = 3)
        manager.onKeyReleased(Key.A)
        kubriko.tick(count = 3)

        assertEquals(listOf(setOf(Key.A), setOf(Key.A), setOf(Key.A), emptySet()), actor.activeKeySets)
    }

    @Test
    fun pressingAHeldKeyAgainDoesNotReportItTwice() = withKeyboard { kubriko, manager, actor ->
        manager.onKeyPressed(Key.A)
        kubriko.tick()
        manager.onKeyPressed(Key.A)
        kubriko.tick()

        assertEquals(listOf(Key.A), actor.pressedKeys)
    }

    @Test
    fun keysHeldTogetherAreReportedInOneSet() = withKeyboard { kubriko, manager, actor ->
        manager.onKeyPressed(Key.A)
        manager.onKeyPressed(Key.W)
        kubriko.tick()

        assertEquals(listOf(setOf(Key.A, Key.W)), actor.activeKeySets)
    }

    @Test
    fun releasingAKeyIsReportedOnce() = withKeyboard { _, manager, actor ->
        manager.onKeyPressed(Key.A)
        manager.onKeyReleased(Key.A)

        assertEquals(listOf(Key.A), actor.releasedKeys)
    }

    @Test
    fun releasingAKeyThatWasNeverPressedIsNotReported() = withKeyboard { kubriko, manager, actor ->
        manager.onKeyReleased(Key.B)
        kubriko.tick()

        assertEquals(emptyList(), actor.releasedKeys)
        assertTrue(actor.activeKeySets.none { Key.B in it })
    }

    @Test
    fun releasingAKeyTwiceReportsItOnce() = withKeyboard { _, manager, actor ->
        manager.onKeyPressed(Key.A)
        manager.onKeyReleased(Key.A)
        manager.onKeyReleased(Key.A)

        assertEquals(listOf(Key.A), actor.releasedKeys)
    }

    @Test
    fun handlerSeesTheKeyAsPressedDuringItsRelease() = withKeyboard { _, manager, actor ->
        val isPressedDuringRelease = mutableListOf<Boolean>()
        actor.onRelease = { key -> isPressedDuringRelease.add(manager.isKeyPressed(key)) }
        manager.onKeyPressed(Key.A)
        manager.onKeyReleased(Key.A)

        assertEquals(listOf(true), isPressedDuringRelease)
    }

    @Test
    fun isKeyPressedIsLiveBetweenTicks() = withKeyboard { _, manager, _ ->
        manager.onKeyPressed(Key.A)
        assertTrue(manager.isKeyPressed(Key.A))

        manager.onKeyReleased(Key.A)
        assertFalse(manager.isKeyPressed(Key.A))
    }

    @Test
    fun keysPressedByTheGameAreReportedAsTheKeyboardsAre() = withKeyboard { kubriko, manager, actor ->
        val keyboardInputManager: KeyboardInputManager = manager
        keyboardInputManager.pressKey(Key.A)
        kubriko.tick(count = 2)
        assertTrue(keyboardInputManager.isKeyPressed(Key.A))
        keyboardInputManager.releaseKey(Key.A)
        kubriko.tick()

        assertFalse(keyboardInputManager.isKeyPressed(Key.A))
        assertEquals(listOf(Key.A), actor.pressedKeys)
        assertEquals(listOf(Key.A), actor.releasedKeys)
        assertEquals(listOf(setOf(Key.A), setOf(Key.A), emptySet()), actor.activeKeySets)
    }

    @Test
    fun aKeyPressedByTheGameIsReleasedByTheKeyboard() = withKeyboard { _, manager, actor ->
        manager.pressKey(Key.A)
        manager.onKeyReleased(Key.A)
        manager.releaseKey(Key.A)

        assertFalse(manager.isKeyPressed(Key.A))
        assertEquals(listOf(Key.A), actor.releasedKeys)
    }

    @Test
    fun losingFocusReleasesEveryKeyOnceEvenIfAHandlerReleasesOthers() = withKeyboard { _, manager, actor ->
        actor.onRelease = { HELD_KEYS.forEach(manager::releaseKey) }
        HELD_KEYS.forEach(manager::onKeyPressed)

        manager.releaseAllActiveKeys()

        assertEquals(HELD_KEYS.size, actor.releasedKeys.size)
        assertEquals(HELD_KEYS.toSet(), actor.releasedKeys.toSet())
        assertTrue(HELD_KEYS.none(manager::isKeyPressed))
    }

    @Test
    fun aHandlerReleasingTheKeyBeingReleasedIsNotCalledAgain() = withKeyboard { _, manager, actor ->
        actor.onRelease = manager::releaseKey
        manager.onKeyPressed(Key.A)

        manager.onKeyReleased(Key.A)

        assertEquals(listOf(Key.A), actor.releasedKeys)
        assertFalse(manager.isKeyPressed(Key.A))
    }

    @Test
    fun aKeyWhoseReleaseHandlerFailedCanBePressedAgain() = withKeyboard { _, manager, actor ->
        actor.onRelease = { error("Failing on purpose.") }
        manager.onKeyPressed(Key.A)
        runCatching { manager.onKeyReleased(Key.A) }.onSuccess { fail("The failure was swallowed.") }

        manager.onKeyPressed(Key.A)

        assertEquals(listOf(Key.A, Key.A), actor.pressedKeys)
    }

    @Test
    fun aKeyReleasedByLosingFocusIsNotReportedAsActiveAfterwards() = withKeyboard { kubriko, manager, actor ->
        manager.onKeyPressed(Key.A)
        manager.releaseAllActiveKeys()

        kubriko.tick(count = 3)

        assertTrue(actor.activeKeySets.none { Key.A in it }, "Reported: ${actor.activeKeySets}")
    }

    /** Ticked by whatever hears of the lost focus first, as a tick on another thread can be. */
    @Test
    fun aTickBetweenLosingFocusAndTheReleasesReportsNoKeysAsHeld() = withKeyboard { kubriko, manager, actor ->
        manager.onKeyPressed(Key.A)
        kubriko.tick()
        val ticking = CoroutineScope(Dispatchers.Unconfined).launch {
            kubriko.kubriko.get<StateManager>().isFocused.filterNot { it }.collect { kubriko.tick() }
        }
        kubriko.setFocused(false)
        awaitCondition { !manager.isKeyPressed(Key.A) }
        ticking.cancel()
        kubriko.tick()

        assertEquals(listOf(setOf(Key.A), emptySet()), actor.activeKeySets)
    }

    private fun withKeyboard(block: (ManualKubriko, KeyboardInputManagerImpl, RecordingActor) -> Unit) {
        val manager = KeyboardInputManager.newInstance() as KeyboardInputManagerImpl
        val kubriko = newManualKubriko(
            ActorManager.newInstance(shouldComposeLayers = false),
            manager,
        )
        try {
            val actor = RecordingActor()
            kubriko.actorManager.add(actor)
            kubriko.tickUntil {
                manager.onKeyPressed(PROBE_KEY)
                manager.onKeyReleased(PROBE_KEY)
                actor.pressedKeys.isNotEmpty()
            }
            kubriko.tick(count = 3)
            actor.activeKeySets.clear()
            actor.pressedKeys.clear()
            actor.releasedKeys.clear()
            block(kubriko, manager, actor)
        } finally {
            kubriko.dispose()
        }
    }

    private class RecordingActor : KeyboardInputAware {
        val activeKeySets = mutableListOf<Set<Key>>()
        val pressedKeys = mutableListOf<Key>()
        val releasedKeys = mutableListOf<Key>()
        var onRelease: (Key) -> Unit = {}

        override fun handleActiveKeys(activeKeys: ImmutableSet<Key>) {
            activeKeySets.add(activeKeys.toSet())
        }

        override fun onKeyPressed(key: Key) {
            pressedKeys.add(key)
        }

        override fun onKeyReleased(key: Key) {
            releasedKeys.add(key)
            onRelease(key)
        }
    }

    private companion object {
        val PROBE_KEY = Key.Z
        val HELD_KEYS = listOf(Key.A, Key.B, Key.C)
    }
}

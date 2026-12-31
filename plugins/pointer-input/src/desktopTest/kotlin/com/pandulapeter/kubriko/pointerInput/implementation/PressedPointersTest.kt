/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.pointerInput.implementation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerId
import com.pandulapeter.kubriko.pointerInput.PointerButton
import com.pandulapeter.kubriko.pointerInput.PointerButtonSet
import kotlin.concurrent.thread
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Compose's cancellations, which postpone a pointer's release, only reach the manager with a device's events.
 */
class PressedPointersTest {

    @Test
    fun aPostponedReleaseIsCarriedOutWhenDueUnlessThePointerComesBack() {
        val pointers = PressedPointers()
        pointers.press(LEAVING, Offset.Zero, BUTTONS)
        pointers.press(RETURNING, Offset.Zero, BUTTONS)
        pointers.move(LEAVING, Offset(1f, 2f))
        pointers.postponeRelease(LEAVING, ticks = 2)
        pointers.postponeRelease(RETURNING, ticks = 2)

        assertTrue(pointers.releasePostponed().isEmpty())
        assertTrue(pointers.keep(RETURNING))
        val released = pointers.releasePostponed()

        assertEquals(mapOf(LEAVING to Offset(1f, 2f)), released.mapValues { it.value.position })
        assertEquals(setOf(RETURNING), pointers.startTick().keys - LEAVING)
        assertFalse(pointers.keep(LEAVING))
        assertFalse(pointers.setButtons(LEAVING, BUTTONS))
        assertFalse(pointers.move(LEAVING, Offset.Zero))
        assertTrue(pointers.releasePostponed().isEmpty())
    }

    /** One thread presses, cancels, and moves the pointers as the main one does, another one ticks. */
    @Test
    fun everyPressIsReleasedExactlyOnceWhicheverThreadDoesIt() {
        val seed = System.nanoTime()
        println("Seed: $seed")
        val random = Random(seed)
        val pointers = PressedPointers()
        var pressCount = 0
        var releaseCount = 0
        val writer = thread {
            repeat(STEP_COUNT) {
                val id = PointerId(random.nextLong(3))
                when {
                    !pointers.keep(id) -> pointers.press(id, Offset.Zero, BUTTONS).also { pressCount++ }
                    random.nextInt(4) == 0 -> if (pointers.release(id) != null) releaseCount++
                    random.nextInt(4) == 0 -> pointers.move(id, Offset(it.toFloat(), 0f))
                    else -> pointers.postponeRelease(id, ticks = 1)
                }
                repeat(random.nextInt(60)) { Thread.onSpinWait() }
            }
        }
        var postponedReleaseCount = 0
        while (writer.isAlive) {
            postponedReleaseCount += pointers.releasePostponed().size
            pointers.startTick()
            pointers.finishTick()
        }
        writer.join()

        assertTrue(postponedReleaseCount > 0)
        assertEquals(pressCount, releaseCount + postponedReleaseCount + pointers.releaseAll().size, "Seed: $seed")
        assertTrue(pointers.startTick().keys.all { it.value < 3 })
        pointers.finishTick()
        assertTrue(pointers.startTick().isEmpty())
    }

    private companion object {
        const val STEP_COUNT = 200_000
        val LEAVING = PointerId(1L)
        val RETURNING = PointerId(2L)
        val BUTTONS = PointerButtonSet.of(PointerButton.Primary)
    }
}

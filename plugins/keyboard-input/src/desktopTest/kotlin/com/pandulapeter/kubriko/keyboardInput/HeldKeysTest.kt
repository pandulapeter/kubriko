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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HeldKeysTest {

    @Test
    fun keysAreHeldUntilTheirReleaseIsFinished() {
        val keys = listOf(Key.A, Key.B, Key.C, Key.D, Key.E)
        val held = HeldKeys()
        keys.forEach(held::press)
        held.press(Key.C)
        assertTrue(keys.all { it in held })

        assertTrue(held.startRelease(Key.C))
        assertFalse(held.startRelease(Key.C))
        assertTrue(Key.C in held)
        held.finishRelease(Key.C)
        held.finishRelease(Key.C)

        assertFalse(Key.C in held)
        assertTrue((keys - Key.C).all { it in held })
        assertFalse(held.startRelease(Key.Z))
    }

    @Test
    fun aTapIsTakenOnceAndAHeldKeyEveryTime() {
        val held = HeldKeys()
        held.press(Key.A)
        held.press(Key.B)
        held.startRelease(Key.B)
        held.finishRelease(Key.B)

        assertEquals(listOf(setOf(Key.A, Key.B), setOf(Key.A)), listOf(held.takeActive().toSet(), held.takeActive().toSet()))
    }
}

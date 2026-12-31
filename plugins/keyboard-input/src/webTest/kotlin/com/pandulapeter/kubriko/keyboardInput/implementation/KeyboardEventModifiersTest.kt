/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.keyboardInput.implementation

import androidx.compose.ui.input.key.Key
import org.w3c.dom.events.KeyboardEvent
import org.w3c.dom.events.KeyboardEventInit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KeyboardEventModifiersTest {

    @Test
    fun aBrowserEventTellsTheFourModifiersApart() {
        val events = mapOf(
            Key.ShiftLeft to KeyboardEventInit(shiftKey = true),
            Key.CtrlLeft to KeyboardEventInit(ctrlKey = true),
            Key.AltLeft to KeyboardEventInit(altKey = true),
            Key.MetaLeft to KeyboardEventInit(metaKey = true),
        )

        events.forEach { (modifier, init) ->
            assertEquals(listOf(modifier), events.keys.filter(KeyboardEvent("keydown", init)::isModifierDown))
        }
    }

    @Test
    fun altGrCountsAsAlt() {
        val event = KeyboardEvent("keydown", KeyboardEventInit(modifierAltGraph = true))

        assertTrue(event.isModifierDown(Key.AltLeft))
        assertFalse(event.isModifierDown(Key.CtrlLeft))
    }
}

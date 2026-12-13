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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PointerButtonSetTest {

    @Test
    fun theEmptySetHoldsNoButton() {
        assertTrue(PointerButtonSet.Empty.isEmpty)
        assertFalse(PointerButton.Primary in PointerButtonSet.Empty)
        assertFalse(PointerButtonSet.Empty.isOnly(PointerButton.Primary))
    }

    @Test
    fun aSetOfOneButtonHoldsOnlyThatButton() {
        val buttons = PointerButtonSet.of(PointerButton.Secondary)

        assertFalse(buttons.isEmpty)
        assertTrue(PointerButton.Secondary in buttons)
        assertFalse(PointerButton.Primary in buttons)
        assertTrue(buttons.isOnly(PointerButton.Secondary))
    }

    @Test
    fun buttonsAreAddedAndRemovedIndependently() {
        val chord = PointerButtonSet.of(PointerButton.Primary) + PointerButton.Forward

        assertTrue(PointerButton.Primary in chord)
        assertTrue(PointerButton.Forward in chord)
        assertFalse(chord.isOnly(PointerButton.Primary))
        assertEquals(PointerButtonSet.of(PointerButton.Forward), chord - PointerButton.Primary)
        assertEquals(chord, chord + PointerButton.Primary)
        assertEquals(chord, chord - PointerButton.Back)
        assertTrue((chord - PointerButton.Primary - PointerButton.Forward).isEmpty)
    }

    @Test
    fun setsNameTheirButtons() {
        assertEquals("PointerButtonSet()", PointerButtonSet.Empty.toString())
        assertEquals(
            "PointerButtonSet(Primary, Tertiary, Back)",
            (PointerButtonSet.of(PointerButton.Back) + PointerButton.Primary + PointerButton.Tertiary).toString(),
        )
    }
}

/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NameListTest {
    private val names = NameList(listOf("Ball", "Brick", "Paddle"))

    @Test
    fun itIsTheListItWasMadeOf() {
        assertEquals(listOf("Ball", "Brick", "Paddle"), names)
        assertEquals(names, listOf("Ball", "Brick", "Paddle"))
        assertEquals(listOf("Ball", "Brick", "Paddle").hashCode(), names.hashCode())
        assertEquals(1, names.indexOf("Brick"))
    }

    @Test
    fun itHoldsItsNamesAndNoOthers() {
        assertTrue("Brick" in names)
        assertFalse("brick" in names)
        assertTrue(names.containsAll(listOf("Paddle", "Ball")))
        assertFalse(names.containsAll(listOf("Paddle", "Wall")))
    }
}

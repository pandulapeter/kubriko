/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.keyboardInput.implementation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EventFanOutTest {
    private val fanOut = EventFanOut<String>()
    private val heard = mutableListOf<String>()

    private fun listener(name: String, isUsing: Boolean): (String) -> Boolean = { event ->
        heard += "$name $event"
        isUsing
    }

    @Test
    fun everyListenerHearsAnEventThatOneOfThemUses() {
        fanOut.add(listener("first", isUsing = true))
        fanOut.add(listener("second", isUsing = false))
        fanOut.add(listener("third", isUsing = true))

        assertTrue(fanOut.dispatch("event"))
        assertEquals(listOf("first event", "second event", "third event"), heard)
    }

    @Test
    fun anEventNobodyUsesIsReportedAsUnused() {
        assertFalse(fanOut.dispatch("early"))
        fanOut.add(listener("first", isUsing = false))

        assertFalse(fanOut.dispatch("event"))
        assertEquals(listOf("first event"), heard)
    }

    @Test
    fun removingAListenerLeavesTheOthers() {
        val first = listener("first", isUsing = true)
        val second = listener("second", isUsing = true)
        fanOut.add(first)
        fanOut.add(second)

        fanOut.remove(first)
        assertFalse(fanOut.isEmpty)
        fanOut.dispatch("event")
        assertEquals(listOf("second event"), heard)

        fanOut.remove(second)
        assertTrue(fanOut.isEmpty)
    }

    @Test
    fun aListenerRemovedWhileAnEventIsHandedOutDoesNotKeepItFromTheOthers() {
        lateinit var removingItself: (String) -> Boolean
        removingItself = {
            fanOut.remove(removingItself)
            true
        }
        fanOut.add(removingItself)
        fanOut.add(listener("second", isUsing = false))

        assertTrue(fanOut.dispatch("one"))
        assertFalse(fanOut.dispatch("two"))
        assertEquals(listOf("second one", "second two"), heard)
    }
}

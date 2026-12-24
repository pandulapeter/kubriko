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
import kotlin.test.assertNull

class CustomBlockNamingTest {

    @Test
    fun theNamesWindowsKeepsForDevicesAreRefused() {
        listOf("con", "prn", "aux", "nul", "com0", "lpt9").forEach { assertEquals(NameProblem.NAME_RESERVED_ON_WINDOWS, CustomBlockNaming.validate(it, emptyList()), it) }
        listOf("console", "com10", "auxiliary").forEach { assertNull(CustomBlockNaming.validate(it, emptyList()), it) }
    }

    @Test
    fun aSentenceNamesItsCustomBlock() {
        assertEquals("greetThePlayer", CustomBlockNaming.nameFor("Greet the player!"))
        assertEquals("dontWakeTheOldDog", CustomBlockNaming.nameFor("Don't wake the old dog at night"))
        listOf("", "3 cheers", "Update", "Ébredj", "Get ready").forEach { assertEquals(true, CustomBlockNaming.isValid(CustomBlockNaming.nameFor(it)), it) }
        assertEquals("doSomething", CustomBlockNaming.nameFor("3 cheers"))
    }
}

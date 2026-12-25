/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class FreeNamesTest {

    @Test
    fun aNewNameIsFreeIgnoringCase() {
        assertEquals("NewEvent", freeNameAmong(listOf("Hit"), "NewEvent"))
        assertEquals("NewEvent3", freeNameAmong(listOf("newevent", "NewEvent2"), "NewEvent"))
    }
}

/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.project

import kotlin.test.Test
import kotlin.test.assertEquals

class KeptLinesTest {

    @Test
    fun keptLinesOfALongTextStayInOrder() {
        val old = (0..2_000).map { "Line $it" }
        val new = listOf("Line 1999") + old.subList(1, 1_999) + listOf("Line 0", "Line 2000 changed")
        val kept = keptLines(old, new)
        assertEquals(kept.filter { it >= 0 }.sorted(), kept.filter { it >= 0 })
        assertEquals(1_000, kept[1_000])
    }
}

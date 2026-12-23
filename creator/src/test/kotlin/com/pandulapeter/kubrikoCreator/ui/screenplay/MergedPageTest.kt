/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.screenplay

import kotlin.test.Test
import kotlin.test.assertEquals

class MergedPageTest {
    private val base = "# H\n\nA\n\nB\n\nC\n"

    @Test
    fun changesInDifferentPlacesAreBothIn() {
        assertEquals("# H\n\nA mine\n\nB\n\nC theirs\n", mergedPage(base, mine = base.replace("A", "A mine"), theirs = base.replace("C", "C theirs")))
        assertEquals("# H\n\nB\n\nC\n\nD\n", mergedPage(base, mine = base.replace("A\n\n", ""), theirs = base + "\nD\n"))
    }

    @Test
    fun bothChangesOfOnePlaceAreKept() {
        assertEquals("# H\n\nA\n\nB theirs\n\nB mine\n\nC\n", mergedPage(base, mine = base.replace("B", "B mine"), theirs = base.replace("B", "B theirs")))
    }

    @Test
    fun aChangeToWhatTheOtherDeletedIsKept() {
        val without = base.replace("B\n\n", "")
        val changed = base.replace("B", "B more")
        assertEquals(listOf("# H", "A", "B more", "C"), mergedPage(base, mine = changed, theirs = without).lines().filter { it.isNotBlank() })
        assertEquals(listOf("# H", "A", "B more", "C"), mergedPage(base, mine = without, theirs = changed).lines().filter { it.isNotBlank() })
    }

    @Test
    fun theSameChangeIsInOnce() {
        val changed = base.replace("B", "B2")
        assertEquals(changed, mergedPage(base, mine = changed, theirs = changed))
        assertEquals(changed, mergedPage(base, mine = base, theirs = changed))
        assertEquals(changed, mergedPage(base, mine = changed, theirs = base))
    }
}

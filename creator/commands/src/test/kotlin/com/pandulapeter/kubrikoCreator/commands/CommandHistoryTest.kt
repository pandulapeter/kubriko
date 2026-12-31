/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.commands.screenplay.DeletePage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

class CommandHistoryTest {

    @Test
    fun onlyTheStepsWhoseContentChangedAreCopied() {
        fun step(type: String, hash: Int) = Invocation(DeletePage, DeletePage.Input(type)).let { HistoryEntry(it, it, contentHashes = mapOf(CommandTarget.BlockType(type) to hash)) }
        val history = CommandHistory(undoable = listOf(step("Ant", 1), step("Bat", 1), step("Ant", 2)), redoable = listOf(step("Ant", 2)))
        val ant = CommandTarget.BlockType("Ant")
        assertSame(history, history.withContentHashesChanged(mapOf(ant to 2), mapOf(ant to 2)))
        val changed = history.withContentHashesChanged(mapOf(ant to 2), mapOf(ant to 3))
        assertEquals(listOf(1, 1, 3, 3), (changed.undoable + changed.redoable).map { it.contentHashes.values.single() })
        listOf(0, 1).forEach { assertSame(history.undoable[it], changed.undoable[it]) }
        assertNotSame(history.undoable[2], changed.undoable[2])
    }
}

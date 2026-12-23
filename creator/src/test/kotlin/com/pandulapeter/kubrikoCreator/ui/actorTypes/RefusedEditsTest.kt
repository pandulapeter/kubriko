/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import com.pandulapeter.kubrikoCreator.commands.AskedAndRefused
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditBlock
import kotlin.test.Test
import kotlin.test.assertEquals

class RefusedEditsTest {
    private val edits = RefusedEdits()

    private fun edit(about: Any, typed: String, area: EditorArea = EditorArea.BLOCKS) =
        RefusedEdit(area, "Ball", AskedAndRefused(EditBlock.name, Rejection(CommandProblem.CHANGED_MEANWHILE, "Ball"), changedBy = null), about, typed)

    private fun typedIn(area: EditorArea) = edits.of(area).map { it.typed }

    @Test
    fun eachLetterRefusedTakesThePlaceOfTheOneBefore() {
        edits.add(edit(0, "a"))
        edits.add(edit(1, "x"))
        edits.add(edit(0, "ab"))
        edits.add(edit(0, "c", EditorArea.DETAILS))
        assertEquals(listOf<String?>("x", "ab"), typedIn(EditorArea.BLOCKS))
        assertEquals(listOf<String?>("c"), typedIn(EditorArea.DETAILS))
    }

    @Test
    fun oneIsKeptUntilItIsDismissedOrTooManyCameAfterIt() {
        edits.add(edit(0, "a"))
        edits.dismiss(edits.of(EditorArea.BLOCKS).single())
        assertEquals(emptyList(), typedIn(EditorArea.BLOCKS))
        repeat(100) { edits.add(edit(it, "$it")) }
        assertEquals("99", typedIn(EditorArea.BLOCKS).last())
        assertEquals(6, typedIn(EditorArea.BLOCKS).size, "what fits above the list")
    }
}

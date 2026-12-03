/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.project.ProjectProblem
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ConversationStartTest {

    @Test
    fun aProjectThatMayNotBeChangedSaysSoFirst() = runTest {
        val start = ConversationStart.of(commandContext(rejectChanges = { Rejection(ProjectProblem.NEWER_FORMAT, "2.0.0") }))
        assertTrue(start.startsWith("This project was saved by Kubriko Creator 2.0.0 or newer"))
        assertContains(start, "Change none of its files.")
    }

    @Test
    fun theGamesNotesAreReadLastAndCutShortWhenLong() = runTest {
        val context = commandContext()
        val notes = File(context.project.rootDirectory, "AGENTS.md")
        assertFalse("The game's notes" in ConversationStart.of(context))
        notes.writeText("Bricks give 10 points.\n")
        assertTrue(ConversationStart.of(context).endsWith("The game's notes (AGENTS.md):\nBricks give 10 points."))
        notes.writeText("x".repeat(20_000))
        val start = ConversationStart.of(context)
        assertContains(start, "(the file has the rest)")
        assertTrue(start.length < 10_000)
    }
}

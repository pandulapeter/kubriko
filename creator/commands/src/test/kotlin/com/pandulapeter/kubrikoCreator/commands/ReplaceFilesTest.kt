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

import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(EditorMutation::class)
class ReplaceFilesTest {

    @Test
    fun deletionsGoBeforeWrites() = runTest {
        val context = commandContext()
        val folder = File(context.project.rootDirectory, "notes").apply { mkdirs() }
        File(folder, "Plan.txt").writeText("old")
        fun listing() = folder.list().orEmpty().sorted().associateWith { File(folder, it).readText() }
        val moved = context.assertRoundTrip(Invocation(ReplaceFiles, ReplaceFiles.Input(linkedMapOf("notes/PLAN.txt" to "new".toByteArray(), "notes/Plan.txt" to null)))) { listing() }
        assertEquals(mapOf("PLAN.txt" to "new"), moved)
    }

    @Test
    fun itsTargetsAreEveryFileItReplaces() = runTest {
        val input = ReplaceFiles.Input(linkedMapOf("notes.txt" to null, "more.txt" to byteArrayOf(1)))
        assertEquals(setOf<CommandTarget>(CommandTarget.File("notes.txt"), CommandTarget.File("more.txt")), ReplaceFiles.targets(commandContext(), input))
    }
}

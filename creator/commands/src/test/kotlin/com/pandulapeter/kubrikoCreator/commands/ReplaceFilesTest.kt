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
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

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

    @Test
    fun filesWrittenBeforeOneThatCantBeArePutBack() = runTest {
        val context = commandContext()
        val root = context.project.rootDirectory
        val before = mapOf("deleted.bin" to listOf<Byte>(0, -1, 2), "replaced.bin" to listOf<Byte>(3, 13, 10), "file" to listOf<Byte>(4))
        before.forEach { (path, bytes) -> File(root, path).writeBytes(bytes.toByteArray()) }
        val input = ReplaceFiles.Input(linkedMapOf("replaced.bin" to byteArrayOf(9), "new.bin" to byteArrayOf(9), "file/inside.bin" to byteArrayOf(9), "deleted.bin" to null))
        assertFailsWith<IOException> { ReplaceFiles.apply(context, input) }
        assertEquals(before, root.listFiles().orEmpty().filter { it.isFile }.associate { it.name to it.readBytes().toList() })
    }
}

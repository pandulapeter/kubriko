/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.code

import com.pandulapeter.kubrikoCreator.code.CodeFiles
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class WriteCodeTest {
    private val path = "src/desktopMain/kotlin/Main.kt"

    private fun CommandContext.file() = File(project.rootDirectory, path).apply { parentFile.mkdirs() }

    @Test
    fun aFileMixingLineBreaksKeepsThemAndGetsThemBack() = runTest {
        val root = testDirectory()
        val mixed = "class A\r\n\nfun a() = 1\r\nfun b() = 2\n"
        val file = File(root, "src/A.kt").apply { parentFile.mkdirs() }.apply { writeText(mixed) }
        listOf(
            "class A\n\nfun a() = 3\nfun b() = 2\n" to "class A\r\n\nfun a() = 3\r\nfun b() = 2\n",
            "class A\n\nfun b() = 2\n" to "class A\r\n\nfun b() = 2\n",
            null to null,
        ).forEach { (text, written) ->
            val executor = CommandExecutor(commandContext(rootDirectory = root), testScope())
            fun held() = file.takeIf { it.isFile }?.readText()
            assertIs<CommandOutcome.Success>(executor.execute(Invocation(WriteCode, WriteCode.Input("src/A.kt", text, known = mixed.replace("\r\n", "\n")))))
            assertEquals(written, held())
            repeat(2) {
                assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
                assertEquals(mixed, held())
                assertIs<CommandOutcome.Success>(executor.step(isUndo = false))
                assertEquals(written, held())
            }
            assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
        }
    }

    @Test
    fun aFileIsSavedWithItsLineBreaksAndUndone() = runTest {
        val context = commandContext()
        val file = context.file().apply { writeText("fun a() = 1\r\n") }
        assertEquals("fun a() = 2\r\n", context.assertRoundTrip(Invocation(WriteCode, WriteCode.Input(path, "fun a() = 2\n", "fun a() = 1\n"))) { file.readText() })
    }

    @Test
    fun aFileThatIsGoneIsCreatedAgainAndUndone() = runTest {
        val context = commandContext()
        val file = context.file()
        assertEquals("a", context.assertRoundTrip(Invocation(WriteCode, WriteCode.Input(path, "a", known = null))) { file.takeIf { it.isFile }?.readText() })
    }

    @Test
    fun whatTheEditorDoesntKnowOfIsNeverWrittenOver() = runTest {
        val context = commandContext()
        val file = context.file().apply { writeText("theirs") }
        assertEquals(Rejection(CommandProblem.CODE_CHANGED, path), WriteCode.apply(context, WriteCode.Input(path, "mine", "before")).failure)
        assertEquals(Rejection(CommandProblem.CODE_CHANGED, path), WriteCode.apply(context, WriteCode.Input(path, "mine", known = null)).failure)
        assertEquals("theirs", file.readText())
        assertTrue(WriteCode.apply(context, WriteCode.Input(path, "theirs", "before")).isUnchanged)
        file.delete()
        assertEquals(Rejection(CommandProblem.CODE_CHANGED, path), WriteCode.apply(context, WriteCode.Input(path, "mine", "before")).failure)
        assertFalse(file.exists())
    }

    @Test
    fun whatIsNoTextOrOutsideTheProjectIsLeftAlone() = runTest {
        val context = commandContext()
        val file = context.file().apply { writeBytes(byteArrayOf(65, 0)) }
        assertEquals(Rejection(CommandProblem.CODE_UNREADABLE, path), WriteCode.apply(context, WriteCode.Input(path, "a", "A")).failure)
        assertEquals(2, file.length())
        assertEquals(Rejection(CommandProblem.CODE_UNREADABLE, "../a.kt"), WriteCode.validate(context, WriteCode.Input("../a.kt", "a", null)))
    }

    @Test
    fun aFileWithWindowsLineBreaksIsCreatedAgainWithThem() = runTest {
        val context = commandContext()
        val file = context.file().apply { writeText("a\r\nb\r\n") }
        val deleting = WriteCode.apply(context, WriteCode.Input(path, text = null, known = "a\nb\n"))
        assertFalse(file.exists())
        assertNotNull(deleting.inverse).apply(context)
        assertEquals("a\r\nb\r\n", file.readText())
        file.delete()
        WriteCode.apply(context, WriteCode.Input(path, "a\nc\n", known = null, hasWindowsLineBreaks = true))
        assertEquals("a\r\nc\r\n", file.readText())
    }

    @Test
    fun whatCouldntBeEditedAnyMoreIsntSaved() = runTest {
        val context = commandContext()
        context.file().writeText("a")
        listOf("a".repeat(CodeFiles.MAXIMUM_LENGTH + 1), "a\u0000").forEach { text ->
            assertEquals(Rejection(CommandProblem.CODE_NOT_SHOWN_AGAIN, path), WriteCode.validate(context, WriteCode.Input(path, text, "a")))
        }
    }
}

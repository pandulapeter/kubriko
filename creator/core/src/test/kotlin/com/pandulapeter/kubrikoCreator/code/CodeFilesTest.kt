/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.code

import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.ProjectFolderGoneException
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(EditorMutation::class)
class CodeFilesTest {
    private val root = testDirectory()
    private val files = CodeFiles(root)

    private fun file(path: String) = File(root, path).apply { parentFile.mkdirs() }

    @Test
    fun aFileIsReadWithUnixLineBreaksAndWrittenWithItsOwn() {
        val file = file("src/A.kt").apply { writeText("a\r\nb\r\n") }
        assertEquals(CodeFile.Text("a\nb\n", hasWindowsLineBreaks = true), files.read("src/A.kt"))
        files.write("src/A.kt", "a\nc\n")
        assertEquals("a\r\nc\r\n", file.readText())
        files.write("src/deep/B.kt", "b\n")
        assertEquals("b\n", file("src/deep/B.kt").readText())
        files.delete("src/A.kt")
        assertFalse(file.exists())
        assertEquals(CodeFile.Gone, files.read("src/A.kt"))
        files.write("src/A.kt", "a\nc\n", hasWindowsLineBreaks = true)
        assertEquals("a\r\nc\r\n", file.readText())
    }

    @Test
    fun whatIsNoTextOrTooLongIsTold() {
        file("a.kt").writeBytes(byteArrayOf(0xC3.toByte(), 0x28))
        file("b.kt").writeBytes(byteArrayOf(65, 0, 66))
        file("c.kt").writeText("a".repeat(CodeFiles.MAXIMUM_LENGTH + 1))
        file("d.kt").writeText("a".repeat(CodeFiles.MAXIMUM_LENGTH * 3 + 1))
        file("e.kt").writeText("")
        assertEquals(listOf(CodeFile.NotText, CodeFile.NotText, CodeFile.TooLong, CodeFile.TooLong, CodeFile.Text("")), listOf("a.kt", "b.kt", "c.kt", "d.kt", "e.kt").map(files::read))
    }

    @Test
    fun whatCouldntBeShownAgainIsKnownBeforeItIsWritten() {
        assertTrue(CodeFiles.canHold("a".repeat(CodeFiles.MAXIMUM_LENGTH)))
        assertFalse(CodeFiles.canHold("a".repeat(CodeFiles.MAXIMUM_LENGTH + 1)))
        assertFalse(CodeFiles.canHold("a\u0000"))
        file("a.kt").writeText("\r\n".repeat(CodeFiles.MAXIMUM_LENGTH))
        assertEquals(CodeFile.Text("\n".repeat(CodeFiles.MAXIMUM_LENGTH), hasWindowsLineBreaks = true), files.read("a.kt"))
    }

    @Test
    fun nothingOutsideTheProjectIsReached() {
        listOf("../a.kt", "src/../../a.kt", "", ".").forEach { path ->
            assertNull(files.fileOf(path), path)
            assertEquals(CodeFile.Gone, files.read(path))
            assertFailsWith<IOException> { files.write(path, "a") }
            assertFailsWith<IOException> { files.delete(path) }
        }
    }

    @Test
    fun everyChangeIsFollowedUntilTheProjectIsGone() = runTest {
        val file = file("a.kt")
        val told = mutableListOf<CodeFile>()
        val following = files.follow("a.kt", StandardTestDispatcher(testScheduler)).onEach(told::add).launchIn(this)
        fun look() {
            advanceTimeBy(600)
            runCurrent()
        }
        look()
        file.writeText("one")
        look()
        look()
        file.writeText("three")
        look()
        // Written again as it was, which whoever wrote something else in between has to hear of.
        file.setLastModified(1_000_000)
        look()
        look()
        root.deleteRecursively()
        look()
        assertEquals(listOf(CodeFile.Gone, CodeFile.Text("one"), CodeFile.Text("three"), CodeFile.Text("three")), told)
        assertFailsWith<ProjectFolderGoneException> { files.write("a.kt", "a") }
        root.mkdirs()
        look()
        assertEquals(CodeFile.Gone, told.last())
        following.cancel()
    }
}

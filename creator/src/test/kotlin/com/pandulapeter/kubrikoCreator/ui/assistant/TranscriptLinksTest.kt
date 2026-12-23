/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.assistant

import com.pandulapeter.kubrikoCreator.testing.testDirectory
import org.junit.Assume.assumeNoException
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class TranscriptLinksTest {
    private val root = testDirectory()
    private val ball = File(root.absoluteFile.normalize(), "src/commonMain/kotlin/Ball.kt")

    /**
     * How [destination] is read when no other reading of it is there.
     */
    private fun agentFileOf(destination: String, root: File) = agentFilesOf(destination, root, isWindows = false).lastOrNull()

    @Test
    fun aPathFromTheProjectsRootIsAFileOfItWithOrWithoutALine() = listOf(
        "src/commonMain/kotlin/Ball.kt",
        "./src/commonMain/kotlin/Ball.kt",
        "src/commonMain/kotlin/Ball.kt:12",
        "src/commonMain/kotlin/Ball.kt:12:5",
        "src/commonMain/kotlin/Ball.kt:12-20",
        "src/commonMain/kotlin/Ball.kt#L12",
        "src/commonMain/kotlin/Ball.kt#L12-L20",
        "src\\commonMain\\kotlin\\Ball.kt",
    ).forEach { assertEquals(ball, agentFileOf(it, root), it) }

    @Test
    fun escapedAndEncodedCharactersAreRead() {
        assertEquals(File(ball.parentFile, "my_ball notes.txt"), agentFileOf("src/commonMain/kotlin/my\\_ball%20notes.txt", root))
    }

    @Test
    fun aPathFromTheRootOfTheDiskIsTheFileThere() {
        assertEquals(File("/my games/Ball.kt"), agentFileOf("/my games/Ball.kt:3", root))
        assertEquals(File("/my games/Ball.kt"), agentFileOf("file:///my%20games/Ball.kt", root))
        assertEquals(File("C:/game/.kubriko/Ball.json"), agentFileOf("C:\\game\\.kubriko\\Ball.json:12", root))
        assertEquals(File("C:/game/Ball.kt"), agentFileOf("file:///C:/game/Ball.kt", root))
        assertEquals(File("/games/Ball.kt"), agentFileOf("file://localhost/games/Ball.kt", root))
        assertEquals(ball, agentFileOf(ball.path, root))
    }

    @Test
    fun whatIsNoPathNamesNoFile() {
        listOf("#a-heading", "vscode://file/Ball.kt", "../outside.kt").forEach { assertNull(agentFileOf(it, root), it) }
    }

    @Test
    fun nothingOnAnotherComputerIsLookedAt() {
        listOf("//server/share/notes.txt", "\\\\server\\share\\notes.txt", "file://server/share/notes.txt", "file:////server/share/notes.txt", "/\\server/share/notes.txt").forEach { destination ->
            listOf(true, false).forEach { isWindows -> assertEquals(emptyList(), agentFilesOf(destination, root, isWindows), destination) }
        }
    }

    @Test
    fun aFileNamedAsWrittenComesBeforeTheOneItIsDecodedTo() {
        val encoded = File(root, "100%25 #1.txt")
        val decoded = File(root, "100% #1.txt")
        assertEquals(encoded.absoluteFile.normalize(), agentFilesOf("100%25 #1.txt", root, isWindows = false).first())
        assertEquals(decoded.absoluteFile.normalize(), agentFilesOf("100%25%20%231.txt", root, isWindows = false).last())
    }

    @Test
    fun onWindowsEveryBackslashSeparatesFoldersFirst() {
        val expected = File(root.absoluteFile.normalize(), "src/_generated/Állat.kt")
        assertEquals(expected, agentFilesOf("src\\_generated\\Állat.kt", root, isWindows = true).first())
        assertEquals(File(root.absoluteFile.normalize(), "src/Állat.kt"), agentFileOf("src\\Állat.kt", root))
    }

    @Test
    fun aProjectOpenedThroughALinkHoldsTheFilesOfTheFolderBehindIt() {
        ball.parentFile.mkdirs()
        ball.writeText("")
        val link = File(testDirectory(), "link")
        try {
            Files.createSymbolicLink(link.toPath(), root.absoluteFile.toPath())
        } catch (exception: IOException) {
            assumeNoException("Links need a permission on Windows.", exception)
        }
        listOf(ball, ball.canonicalFile, File(link, "src/commonMain/kotlin/Ball.kt")).forEach { file ->
            assertEquals("src/commonMain/kotlin/Ball.kt", assertNotNull(linkedFileOf(listOf(File(root, "gone.kt"), file), link)).path, "$file")
        }
        val outside = File(testDirectory(), "notes.txt").apply { writeText("") }
        assertNull(assertNotNull(linkedFileOf(listOf(outside), link)).path)
        assertNull(linkedFileOf(listOf(File(root, "gone.kt")), link))
    }
}

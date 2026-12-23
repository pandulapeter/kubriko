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
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TranscriptLinksTest {
    private val root = testDirectory()
    private val ball = File(root.absoluteFile.normalize(), "src/commonMain/kotlin/Ball.kt")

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
        assertEquals(ball, agentFileOf(ball.path, root))
    }

    @Test
    fun whatIsNoPathNamesNoFile() {
        listOf("#a-heading", "vscode://file/Ball.kt", "../outside.kt").forEach { assertNull(agentFileOf(it, root), it) }
    }
}

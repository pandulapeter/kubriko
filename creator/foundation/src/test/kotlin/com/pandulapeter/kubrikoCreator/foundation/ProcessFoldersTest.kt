/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.foundation

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ProcessFoldersTest {
    private val parent = File(createTempDirectory().toFile(), "copies")

    @AfterTest
    fun tearDown() {
        parent.parentFile.deleteRecursively()
    }

    @Test
    fun aFolderIsCreatedInAParentThatIsntThereYetAndNamedAfterThisProcess() {
        val folder = ProcessFolders.create(parent, "classes")
        assertTrue(folder.isDirectory)
        assertEquals(parent, folder.parentFile)
        assertTrue(folder.name.startsWith("classes-${ProcessHandle.current().pid()}-"), folder.name)
    }

    @Test
    fun foldersOfProcessesThatEndedAreDeletedAndThoseOfRunningOnesAndOtherPrefixesAreKept() {
        val ended = ProcessBuilder(File(System.getProperty("java.home"), "bin/java").path, "-version")
            .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
        ended.waitFor()
        val first = ProcessFolders.create(parent, "classes")
        File(parent, "classes-${ended.pid()}-1/0-game.jar").apply { parentFile.mkdirs() }.writeText("jar")
        File(parent, "classes123").mkdirs()
        val other = File(parent, "game-${ended.pid()}-1").apply { mkdirs() }
        val file = File(parent, "classes.txt").apply { writeText("Not a folder.") }
        val second = ProcessFolders.create(parent, "classes")
        assertEquals(setOf(first, second, other, file), parent.listFiles().orEmpty().toSet())
    }

    @Test
    fun aFolderOfAProcessThatEndedIsKeptWhileAProcessItStartedStillUsesIt() {
        val ended = ProcessBuilder(File(System.getProperty("java.home"), "bin/java").path, "-version")
            .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
        ended.waitFor()
        val used = File(parent, "game-${ended.pid()}-1").apply { mkdirs() }
        val unused = File(parent, "game-${ended.pid()}-2").apply { mkdirs() }
        ProcessFolders.keepWhileRunning(used, ProcessHandle.current().pid())
        ProcessFolders.keepWhileRunning(unused, ended.pid())
        ProcessFolders.deleteLeftBehind(parent, "game")
        assertEquals(listOf(used), parent.listFiles().orEmpty().toList())
    }
}

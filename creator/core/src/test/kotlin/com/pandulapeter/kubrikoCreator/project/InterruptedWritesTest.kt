/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.project

import com.pandulapeter.kubrikoCreator.testing.testDirectory
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class InterruptedWritesTest {
    private val root = testDirectory()

    @Test
    fun onlyWhatAnOldWriteLeftIsDeleted() {
        file(".kubriko/actors/Ball.json", "ball")
        file(".kubriko/actors/.Ball.json.1a2b3c4d.creator-write.tmp", "ba", ageInMilliseconds = 61_000)
        file("src/commonMain/kotlin/game/.Wall.kt.1a2b3c4d.creator-write.tmp", "wa", ageInMilliseconds = 59_000)
        InterruptedWrites.cleanUp(root, isAlone = false, nowInMilliseconds = NOW)
        assertEquals(mapOf(".kubriko/actors/Ball.json" to "ball", "src/commonMain/kotlin/game/.Wall.kt.1a2b3c4d.creator-write.tmp" to "wa"), files())
    }

    @Test
    fun whatAWriteJustLeftIsDeletedOnceNobodyElseCanBeWriting() {
        file(".kubriko/actors/.Ball.json.1a2b3c4d.creator-write.tmp", "ba")
        InterruptedWrites.cleanUp(root, isAlone = true, nowInMilliseconds = NOW)
        assertEquals(emptyMap(), files())
    }

    @Test
    fun aFileOrFolderCaughtWhileItWasRenamedGetsItsNameBack() {
        file(".kubriko/actors/.Ball.json.1a2b3c4d.renaming.creator-write.tmp", "ball", ageInMilliseconds = 61_000)
        file(".kubriko/actors/.enemies.1a2b3c4d.renaming.creator-write.tmp/Bat.json", "bat")
        InterruptedWrites.cleanUp(root, isAlone = false, nowInMilliseconds = NOW)
        assertEquals(mapOf(".kubriko/actors/Ball.json" to "ball", ".kubriko/actors/enemies/Bat.json" to "bat"), files())
    }

    @Test
    fun aFileMadeSinceUnderItsNameIsntReplaced() {
        file("notes.md", "new")
        file(".notes.md.1a2b3c4d.renaming.creator-write.tmp", "old", ageInMilliseconds = 61_000)
        InterruptedWrites.cleanUp(root, isAlone = false, nowInMilliseconds = NOW)
        assertEquals(mapOf("notes.md" to "new", ".notes.md.1a2b3c4d.renaming.creator-write.tmp" to "old"), files())
    }

    private fun file(path: String, text: String, ageInMilliseconds: Long = 0) {
        File(root, path).apply { parentFile.mkdirs() }.also { it.writeText(text) }.setLastModified(NOW - ageInMilliseconds)
    }

    private fun files() = root.walkTopDown().filter { it.isFile }.associate { it.relativeTo(root).invariantSeparatorsPath to it.readText() }

    private companion object {
        const val NOW = 1_800_000_000_000L
    }
}

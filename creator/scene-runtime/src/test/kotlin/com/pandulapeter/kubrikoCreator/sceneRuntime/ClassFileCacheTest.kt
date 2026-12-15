/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime

import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ClassFileCacheTest {
    private val root = createTempDirectory().toFile()
    private val classes = File(root, "classes")
    private val otherClasses = File(root, "other")
    private val readNames = mutableListOf<String>()
    private var read: (File) -> ByteArray = File::readBytes
    private val cache = ClassFileCache { file ->
        readNames += file.name
        read(file)
    }

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    private fun write(folder: File, path: String, text: String, lastModified: Long = 1_000_000L) = File(folder, path).apply {
        parentFile.mkdirs()
        writeText(text)
        setLastModified(lastModified)
    }

    private fun classFiles(vararg folders: File = arrayOf(classes)) = cache.classFilesOf(folders.toList()).mapValues { (_, bytes) -> bytes.decodeToString() }

    @Test
    fun anUnchangedClassFileIsNotReadAgain() {
        write(classes, "game/Ball.class", "ball")
        write(classes, "files/scene.json", "{}")
        assertEquals(mapOf("game.Ball" to "ball"), classFiles())
        assertEquals(mapOf("game.Ball" to "ball"), classFiles())
        assertEquals(listOf("Ball.class"), readNames)
    }

    @Test
    fun aChangedClassFileIsRead() {
        write(classes, "game/Ball.class", "ball")
        write(classes, "game/Brick.class", "brick")
        classFiles()
        readNames.clear()
        write(classes, "game/Ball.class", "BALL", lastModified = 1_005_000L)
        assertEquals(mapOf("game.Ball" to "BALL", "game.Brick" to "brick"), classFiles())
        write(classes, "game/Brick.class", "bricks")
        assertEquals(mapOf("game.Ball" to "BALL", "game.Brick" to "bricks"), classFiles())
        assertEquals(listOf("Ball.class", "Brick.class"), readNames)
    }

    @Test
    fun aDeletedClassFileIsDropped() {
        val ball = write(classes, "game/Ball.class", "ball")
        classFiles()
        ball.delete()
        assertEquals(emptyMap(), classFiles())
        write(classes, "game/Ball.class", "ball")
        assertEquals(mapOf("game.Ball" to "ball"), classFiles())
        assertEquals(listOf("Ball.class", "Ball.class"), readNames, "its bytes weren't kept")
    }

    @Test
    fun whatOneLoadTakesOutIsStillThereForTheNext() {
        write(classes, "game/Ball.class", "ball")
        cache.classFilesOf(listOf(classes)).clear()
        assertEquals(mapOf("game.Ball" to "ball"), classFiles())
    }

    @Test
    fun theFirstFolderWinsWhereTwoHaveTheSameClass() {
        write(classes, "game/Ball.class", "first")
        write(otherClasses, "game/Ball.class", "second")
        assertEquals(mapOf("game.Ball" to "first"), classFiles(classes, otherClasses))
        assertEquals(mapOf("game.Ball" to "second"), classFiles(otherClasses, classes))
        assertEquals(2, readNames.size)
    }

    @Test
    fun aClassFileThatCouldntBeReadIsReadByTheNextLoad() {
        write(classes, "game/Ball.class", "ball")
        read = { throw IOException("Locked.") }
        assertFailsWith<IOException> { classFiles() }
        read = File::readBytes
        assertEquals(mapOf("game.Ball" to "ball"), classFiles())
    }
}

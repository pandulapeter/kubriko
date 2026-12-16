/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.mcp

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ClientRootsTest {
    private val folder = createTempDirectory().toFile()

    @AfterTest
    fun tearDown() {
        folder.deleteRecursively()
    }

    private fun uriOf(file: File) = file.toURI().toString().replaceFirst("file:/", "file:///")

    @Test
    fun aRootIsReadAsAUriOrAsAPathBehindTheScheme() {
        val file = File(folder, "my game")
        assertEquals(file, ClientRoots.fileOf(uriOf(file)))
        assertEquals(file, ClientRoots.fileOf("file://${file.path}"))
        assertNull(ClientRoots.fileOf("file://server"))
    }

    @Test
    fun aFolderNamedLikeTheProjectsStartIsAnotherFolder() {
        val project = File(folder, "game")
        val other = File(folder, "game-2")
        assertEquals(listOf(other), ClientRoots.elsewhere(listOf(uriOf(other)), project))
        assertEquals(emptyList(), ClientRoots.elsewhere(listOf(uriOf(other), uriOf(project)), project))
    }

    @Test
    fun aRootReachedThroughItsCanonicalPathIsTheProject() {
        val project = File(folder, "game").apply { mkdirs() }
        assertEquals(emptyList(), ClientRoots.elsewhere(listOf(uriOf(project.canonicalFile)), File(folder, "other/../game")))
    }

    @Test
    fun withARootThatCantBeToldOrNoneNothingIsElsewhere() {
        assertEquals(emptyList(), ClientRoots.elsewhere(emptyList(), folder))
        assertEquals(emptyList(), ClientRoots.elsewhere(listOf("file://server", uriOf(File(folder, "other"))), File(folder, "game")))
    }
}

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

import kotlinx.serialization.builtins.serializer
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LocalProjectStoreTest {
    private val root = createTempDirectory().toFile()

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun aValueIsKeptInTheLocalFolderWhichGitIgnores() {
        val store = LocalProjectStore(root, "choice.json", String.serializer())
        assertTrue(store.write("desktop"))
        assertEquals("desktop", store.read())
        assertEquals("*\n", File(root, "${LocalProjectStore.FOLDER}/.gitignore").readText())
    }

    @Test
    fun aWriteAfterTheRootIsGoneLeavesItGone() {
        val store = LocalProjectStore(root, "choice.json", String.serializer())
        root.deleteRecursively()
        assertFalse(store.write("desktop"))
        assertFalse(root.exists())
    }
}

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
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ProjectLockTest {
    @Test
    fun aSecondLockOfTheSameProjectIsRefused() {
        val directory = testDirectory()
        ProjectLock.acquire(directory).use { first ->
            assertNotNull(first)
            assertNull(ProjectLock.acquire(directory))
        }
    }

    @Test
    fun closingReleasesIt() {
        val directory = testDirectory()
        assertNotNull(ProjectLock.acquire(directory)).close()
        assertNotNull(ProjectLock.acquire(directory)).close()
    }

    @Test
    fun theLockIsKeptWhereGitIgnoresIt() {
        val directory = testDirectory()
        assertNotNull(ProjectLock.acquire(directory)).close()
        assertEquals("*\n", File(directory, "${LocalProjectStore.FOLDER}/.gitignore").readText())
    }

    @Test
    fun aProjectWhoseLockCantBeTakenOpensUnlocked() {
        val directory = testDirectory()
        File(directory, ".kubriko").writeText("A file where the folder goes.")
        ProjectLock.acquire(directory).use { first ->
            assertNotNull(first)
            assertNotNull(ProjectLock.acquire(directory)).close()
        }
    }
}

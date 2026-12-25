/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.generated

import com.pandulapeter.kubriko.persistence.PersistenceManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Runs what keeps the saved game, as `codegen/GeneratedSaveStorage.kt` among core's resources has it, in a storage that is never opened.
 */
class GeneratedSaveStorageTest {
    private val persistence = PersistenceManager.newInstance("test")

    private fun part(index: Int): MutableStateFlow<String> = persistence.generic("generated.save.$index", "", { it }, { it })

    private fun GeneratedSaveStorage.write(name: String) = write(GeneratedSavedValues().apply { putText("name", name) })

    /**
     * What the next run of the game reads.
     */
    private fun nameRead() = GeneratedSaveStorage(persistence).read()?.text("name", "")

    @Test
    fun theLastGameSavedIsRead() {
        assertEquals(null, nameRead())
        val storage = GeneratedSaveStorage(persistence)
        assertFalse(storage.isRead)
        listOf("Ann", "Bo".repeat(10_000), "Cid", "Dee").forEach { name ->
            assertTrue(storage.write(name))
            assertEquals(name, nameRead())
        }
    }

    @Test
    fun aGameThatWasntAllWrittenLeavesTheOneBeforeIt() {
        val storage = GeneratedSaveStorage(persistence)
        storage.write("Ann".repeat(10_000))
        storage.write("Bo".repeat(10_000))
        part(9).value = ""
        assertEquals("Ann".repeat(10_000), nameRead())
        val next = GeneratedSaveStorage(persistence).apply { read() }
        next.write("Cid")
        assertEquals("Cid", nameRead())
        part(8).value = "nothing it wrote"
        assertEquals("Ann".repeat(10_000), nameRead(), "The broken one was written over, not this.")
    }

    @Test
    fun aGameTooLongToKeepLeavesTheLast() {
        val storage = GeneratedSaveStorage(persistence)
        storage.write("Ann")
        assertFalse(storage.write("Bo".repeat(100_000)))
        assertEquals("Ann", nameRead())
    }
}

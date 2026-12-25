/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import com.pandulapeter.kubrikoCreator.testing.testDirectory
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InterruptedMovesTest {
    private val root = testDirectory()
    private val recorded = mutableListOf<File>()

    private fun file(path: String, text: String, lastModified: Long) = File(root, path).apply {
        parentFile.mkdirs()
        writeText(text)
        setLastModified(lastModified)
    }

    private fun finish() = InterruptedMoves.finish(root) { recorded += it }

    @Test
    fun whatWasBeingMovedStaysOnlyWhereItWasMovedTo() {
        val oldEvent = file(".kubriko/events/combat/Hit.json", "{\r\n}\r\n", lastModified = 1_000_000)
        val newEvent = file(".kubriko/events/Hit.json", "{\n}\n", lastModified = 2_000_000)
        val oldType = file(".kubriko/actors/Ball.json", "{}", lastModified = 1_000_000)
        val newType = file(".kubriko/actors/toys/Ball.json", "{}", lastModified = 2_000_000)
        finish()
        assertFalse(oldEvent.exists())
        assertFalse(oldType.exists())
        assertTrue(newEvent.isFile && newType.isFile)
        assertEquals(setOf(oldEvent, oldType), recorded.toSet())
    }

    @Test
    fun filesOfOneNameThatDifferOrAreOfTwoKindsStay() {
        val files = listOf(
            file(".kubriko/events/Hit.json", "{}", lastModified = 1_000_000),
            file(".kubriko/events/combat/Hit.json", "{ }", lastModified = 2_000_000),
            file(".kubriko/actors/Ball.json", "{}", lastModified = 1_000_000),
            file(".kubriko/managers/Ball.json", "{}", lastModified = 2_000_000),
        )
        finish()
        assertTrue(files.all { it.isFile })
        assertEquals(emptyList(), recorded)
    }
}

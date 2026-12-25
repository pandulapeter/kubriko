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

import com.pandulapeter.kubrikoCreator.actors.SavedNames
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(EditorMutation::class)
class SavedNamesFileTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val ownWrites = OwnWrites()
    private val file get() = File(folder.root, ".kubriko/saves.json")
    private val saved by lazy { SavedNamesFile(folder.root, ownWrites) }

    @Test
    fun itIsThereOnlyWhileSomethingIsCalledOtherwiseThanItWas() {
        assertEquals(SavedNames(), saved.read())
        saved.change { it }
        assertFalse(file.exists())
        saved.change { it.renamed(SavedNames.Kind.BEAT, "Start", "Opening", owner = null) }
        assertTrue(ownWrites.isAsLastWritten(file))
        assertEquals(mapOf("Opening" to "Start"), SavedNamesFile(folder.root, ownWrites).read().beats)
        saved.change { it.renamed(SavedNames.Kind.BEAT, "Opening", "Start", owner = null) }
        assertFalse(file.exists())
    }

    @Test
    fun oneThatCantBeReadIsLeftAsItIsAndWhatItHeldStays() {
        saved.change { it.renamed(SavedNames.Kind.SCENE, "main", "village", owner = null) }
        saved.read()
        file.writeText("{ <<<<<<<")
        assertEquals(mapOf("village" to "main"), saved.read().scenes)
        assertFailsWith<IOException> { saved.change { it.renamed(SavedNames.Kind.SCENE, "village", "town", owner = null) } }
        assertEquals("{ <<<<<<<", file.readText())
    }
}

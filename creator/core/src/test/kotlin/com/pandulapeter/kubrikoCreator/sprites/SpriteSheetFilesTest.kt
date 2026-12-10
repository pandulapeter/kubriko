/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sprites

import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(EditorMutation::class)
class SpriteSheetFilesTest {
    private val root = testDirectory()
    private val store = SpriteFolderStore(root, OwnWrites())
    private val sheet = SpriteSheet(frameWidth = 16, frameHeight = 16, frameCount = 4, framesPerRow = 2)
    private val written = 1_000_000_000L

    @Test
    fun anUnchangedFileIsNotReadAgain() {
        val sheetFiles = SpriteSheetFiles { written + 60_000 }
        store.setSheet("bat", sheet)
        val file = store.filesOf("bat").single()
        file.setLastModified(written)
        assertEquals(mapOf("bat" to sheet), sheetFiles.read(root))
        file.writeText(file.readText().replace("\"frameCount\": 4", "\"frameCount\": 2"))
        file.setLastModified(written)
        assertEquals(mapOf("bat" to sheet), sheetFiles.read(root))
        file.setLastModified(written + 1_000)
        assertEquals(mapOf("bat" to sheet.copy(frameCount = 2)), sheetFiles.read(root))
    }

    @Test
    fun aFileReadRightAfterItChangedIsReadAgainEvenWithItsLengthAndTimeKept() {
        val sheetFiles = SpriteSheetFiles { written + 1_000 }
        store.setSheet("bat", sheet)
        val file = store.filesOf("bat").single()
        file.setLastModified(written)
        assertEquals(mapOf("bat" to sheet), sheetFiles.read(root))
        file.writeText(file.readText().replace("\"frameCount\": 4", "\"frameCount\": 2"))
        file.setLastModified(written)
        assertEquals(mapOf("bat" to sheet.copy(frameCount = 2)), sheetFiles.read(root))
    }
}

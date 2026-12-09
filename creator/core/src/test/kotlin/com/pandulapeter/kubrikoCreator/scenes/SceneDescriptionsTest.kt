/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.scenes

import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import org.junit.Assume.assumeFalse
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@OptIn(EditorMutation::class)
class SceneDescriptionsTest {
    private val root = testDirectory()
    private val file = File(root, ".kubriko/scenes.json")
    private val descriptions = SceneDescriptions(root, OwnWrites())

    @Test
    fun aDescriptionIsKeptByTheScenesName() {
        descriptions.set("level", "the first level")
        assertEquals(mapOf("level" to "the first level"), SceneDescriptions(root, OwnWrites()).all())
        descriptions.set("level", " ")
        assertEquals(emptyMap(), descriptions.all())
    }

    @Test
    fun descriptionsChangedOutsideCreatorAreReadWhenTheScenesAreRefreshed() {
        val scenes = SceneStore(root) { emptyList() }
        scenes.descriptions.set("level", "the first level")
        file.writeText("""{ "descriptions": { "level": "the cave" } }""")
        scenes.refresh()
        assertEquals(mapOf("level" to "the cave"), scenes.descriptions.current.value)
    }

    @Test
    fun aFileThatCanNotBeReadIsNotWrittenOver() {
        file.parentFile.mkdirs()
        file.writeText("""{ "descriptions": { "menu": "the menu" } }""")
        assumeFalse("the file is still readable", !file.setReadable(false) || runCatching { file.readText() }.isSuccess)
        try {
            assertEquals(emptyMap(), descriptions.all())
            assertFailsWith<IOException> { descriptions.set("level", "the first level") }
        } finally {
            file.setReadable(true)
        }
        assertEquals(mapOf("menu" to "the menu"), descriptions.all())
    }

    @Test
    fun aFileWhoseContentIsBrokenIsSetAsideBeforeItIsWritten() {
        file.parentFile.mkdirs()
        file.writeText("{ \"descriptions\": ")
        descriptions.set("level", "the first level")
        assertEquals("{ \"descriptions\": ", File(root, ".kubriko/scenes.json.bak").readText())
        assertEquals(mapOf("level" to "the first level"), descriptions.all())
    }
}

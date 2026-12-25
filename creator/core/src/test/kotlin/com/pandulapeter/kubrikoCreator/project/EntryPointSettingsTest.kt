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
import kotlin.test.assertNull

class EntryPointSettingsTest {
    private val root = testDirectory()

    private fun write(text: String) = File(root, EntryPointSettings.FILE).apply { parentFile.mkdirs() }.writeText(text)

    @Test
    fun eachKindHasOneDefault() {
        val settings = EntryPointSettings().withDefault("web", "web:demo").withDefault("desktop", "desktop:app").withDefault("web", "web:game")
        assertEquals(listOf("desktop:app", "web:game"), settings.defaults)
        assertEquals("web:game", settings.defaultOf("web"))
        assertNull(settings.defaultOf("ios"))
        assertEquals(listOf("desktop:app"), settings.withDefault("web", null).defaults)
    }

    @Test
    fun aToolIsForgottenOnceItIsWhatTheBuildSuggests() {
        val settings = EntryPointSettings().withTool("desktop:editor", true).withTool("desktop:app", false)
        assertEquals(mapOf("desktop:app" to false, "desktop:editor" to true), settings.tools)
        assertEquals(EntryPointSettings(), settings.withTool("desktop:editor", null).withTool("desktop:app", null))
    }

    @Test
    fun aProjectWithoutThemOrWithBrokenOnesKeepsToWhatTheBuildSuggests() {
        assertEquals(EntryPointSettings(), EntryPointSettings.read(root))
        write("{ not json")
        assertEquals(EntryPointSettings(), EntryPointSettings.read(root))
        write("""{"defaults": ["web:demo"], "tools": {"desktop:editor": true}}""")
        assertEquals(EntryPointSettings(listOf("web:demo"), mapOf("desktop:editor" to true)), EntryPointSettings.read(root))
    }
}

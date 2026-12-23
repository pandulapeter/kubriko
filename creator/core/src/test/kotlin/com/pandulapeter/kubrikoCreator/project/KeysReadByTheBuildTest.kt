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

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Whether build files people wrote by hand read what `gradle.properties` says of the game.
 */
class KeysReadByTheBuildTest {
    private val readers = mapOf(GameIdentity.NAME to GameIdentity.Companion::isReadBy, GameSettings.FIRST_SCENE to GameSettings.Companion::isReadBy)

    @Test
    fun aKeyIsReadHoweverTheBuildFileAsksForIt() = listOf(
        "val value = providers.gradleProperty(\"KEY\").orElse(\"\")",
        "val value = findProperty( \"KEY\" ) as String",
        "val value =\r\n    project.properties[\r\n        \"KEY\" // Mine.\r\n    ]\r\n",
        "exclude(\"META-INF/*\")\nval value by lazy { property(\"KEY\") }\nexclude(\"**/*.txt\")",
    ).forEach { assertRead(true, it) }

    @Test
    fun aKeyOnlyNamedIsNotRead() = listOf(
        "",
        "// val value = providers.gradleProperty(\"KEY\")",
        "/*\nval value = providers.gradleProperty(\"KEY\")\n*/",
        "/* /* Old. */ val value = providers.gradleProperty(\"KEY\") */",
        "val value = providers.gradleProperty(\"KEYs\")",
        "KEY",
    ).forEach { assertRead(false, it) }

    private fun assertRead(expected: Boolean, text: String) = readers.forEach { (key, isReadBy) ->
        val build = text.replace("KEY", key)
        assertEquals(expected, isReadBy(build), build)
    }
}

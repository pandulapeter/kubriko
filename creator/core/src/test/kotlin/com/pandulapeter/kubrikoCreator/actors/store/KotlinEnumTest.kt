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

import kotlin.test.Test
import kotlin.test.assertEquals

class KotlinEnumTest {

    @Test
    fun theEntriesAreReadWhateverElseTheEnumHolds() {
        listOf(
            "enum class Gait { WALK, RUN }",
            "internal enum class Gait {\n    WALK, // Slowly, calmly\n    RUN,\n}",
            "enum class Gait(val speed: Float) : Named { WALK(min(1f, 2f)) { override fun a() = 1 }, @Deprecated(\"a, b\") RUN(2f); fun b() = 2 }",
        ).forEach { assertEquals(listOf(KotlinEnum("game.Gait", listOf("WALK", "RUN"))), KotlinEnum.allIn(KotlinSource("package game\n\n$it\n")), it) }
    }

    @Test
    fun anEnumOtherFilesCannotNameIsLeftOut() = listOf(
        "private enum class Gait { WALK }",
        "class Walker { enum class Gait { WALK } }",
        "enum class Gait {}",
        "// enum class Gait { WALK }",
    ).forEach { assertEquals(emptyList(), KotlinEnum.allIn(KotlinSource("package game\n\n$it\n")), it) }

    @Test
    fun anEntrysNameIsReadWhole() {
        fun entries(body: String) = KotlinEnum.allIn(KotlinSource("package game\n\nenum class Gait { $body }\n")).single().entries
        assertEquals(listOf("WALK", "RUN"), entries("@Deprecated(\"Use RUN\", ReplaceWith(\"RUN\")) WALK, RUN"))
        assertEquals(listOf("NY\u00c1R", "T\u00c9L"), entries("NY\u00c1R, T\u00c9L"))
        assertEquals(listOf("`on foot`", "RUN"), entries("`on foot`, RUN"))
    }

    @Test
    fun aTypeNamesTheEnumKotlinMeans() {
        val moves = KotlinEnum("game.moves.Gait", listOf("WALK"))
        val words = KotlinEnum("game.words.Gait", listOf("RUN"))
        fun named(type: String, code: String = "", codePackage: String = "game") = KotlinEnum.namedBy(type, code, codePackage, listOf(moves, words))
        assertEquals(moves, named("game.moves.Gait"))
        assertEquals(moves, named("Gait", codePackage = "game.moves"))
        assertEquals(words, named("Gait", "import game.words.Gait\r\n", "game.moves"))
        assertEquals(moves, named("Gait", "import game.moves.*\n"))
        assertEquals(words, named("Gait", "import game.moves.*\n", "game.words"))
        assertEquals(null, named("Gait"))
        assertEquals(null, named("Gait", "import game.other.Gait\n", "game.moves"))
        assertEquals(null, named("Gait", "import game.moves.Gait as Pace\n"))
    }

    @Test
    fun onlyAPlainEntryIsAKnownDefault() {
        val gait = KotlinEnum("game.Gait", listOf("WALK", "RUN"))
        listOf("RUN", "Gait.RUN", "game.Gait.RUN").forEach { assertEquals("RUN", gait.entryNamedBy(it), it) }
        listOf("if (isNight()) Gait.WALK else Gait.RUN", "Defaults.RUN").forEach { assertEquals(null, gait.entryNamedBy(it), it) }
    }
}

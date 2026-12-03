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
        ).forEach { assertEquals(listOf(KotlinEnum("game.Gait", listOf("WALK", "RUN"))), KotlinEnum.allIn("package game\n\n$it\n"), it) }
    }

    @Test
    fun anEnumOtherFilesCannotNameIsLeftOut() = listOf(
        "private enum class Gait { WALK }",
        "class Walker { enum class Gait { WALK } }",
        "enum class Gait {}",
        "// enum class Gait { WALK }",
    ).forEach { assertEquals(emptyList(), KotlinEnum.allIn("package game\n\n$it\n"), it) }

    @Test
    fun aTypeNamesTheEnumItsFileImports() {
        val gait = KotlinEnum("game.moves.Gait", listOf("WALK"))
        fun isNamed(type: String, code: String = "", codePackage: String = "game") = gait.isNamedBy(type, code, codePackage)
        assertEquals(true, isNamed("game.moves.Gait"))
        assertEquals(true, isNamed("Gait", codePackage = "game.moves"))
        assertEquals(true, isNamed("Gait", "import game.moves.Gait\n"))
        assertEquals(true, isNamed("Gait", "import game.moves.*\n"))
        assertEquals(false, isNamed("Gait"))
        assertEquals(false, isNamed("Gait", "import game.other.Gait\n", "game.moves"))
        assertEquals(false, isNamed("Gait", "import game.moves.Gait as Pace\n"))
    }
}

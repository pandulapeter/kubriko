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

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals

class KotlinPackagesTest {

    @Test
    fun thePackageIsReadPastCommentsAndFileAnnotations() {
        assertEquals(
            "com.game.ui",
            KotlinPackages.declaredPackage(
                """
                /*
                 * License
                 */
                // A note
                @file:JvmName("Menus")
                /* one */ package com.game.ui // trailing
                
                import a.b
                """.trimIndent(),
            ),
        )
    }

    @Test
    fun aSemicolonBackticksAndWindowsLineBreaksDoNotEndUpInThePackage() {
        assertEquals("game.in.level", KotlinPackages.declaredPackage(fileOf("package game.`in`.level;\r")))
        assertEquals("game", KotlinPackages.declaredPackage(fileOf("\uFEFFpackage game")))
    }

    @Test
    fun aFileWithoutAPackageLineIsInTheDefaultPackage() {
        assertEquals("", KotlinPackages.declaredPackage(fileOf("// Nothing", "import a.b", "package not.this")))
        assertEquals("", KotlinPackages.declaredPackage(""))
        assertEquals("game", KotlinPackages.declaredPackage(fileOf("/* never closed", "package game")), "as everything else reads it")
    }

    @Test
    fun aHeaderOfAnyLengthIsReadToThePackage() {
        val root = createTempDirectory().toFile()
        try {
            val comment = "/*\npackage not.this\n" + "A long license.\n".repeat(3_000) + "*/\n"
            listOf("", "\uFEFF", comment, comment + comment, "// Note.\n".repeat(5_000)).forEachIndexed { index, header ->
                val file = File(root, "File$index.kt").apply { writeText("${header}package game.ui\n\nclass Menu\n") }
                assertEquals("game.ui", KotlinPackages.of(file, "Menu.kt"), "$index")
            }
            assertEquals("", KotlinPackages.of(File(root, "Empty.kt").apply { writeText(comment) }, "game/Empty.kt"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun aFileThatCannotBeReadFallsBackToItsFolders() {
        val root = createTempDirectory().toFile()
        try {
            assertEquals("game.ui", KotlinPackages.of(File(root, "missing.kt"), "app/src/commonMain/kotlin/game/ui/Menu.kt"))
            assertEquals("", KotlinPackages.packageOfFolders("src/commonMain/kotlin/Main.kt"))
            assertEquals("", KotlinPackages.packageOfFolders("scripts/Tool.kt"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun commentsInCommentsAndAnnotationsOnSeveralLinesComeBeforeThePackage() {
        assertEquals("game", KotlinPackages.declaredPackage(fileOf("/* a /* b */", "package not.this", "*/ package game")))
        assertEquals("game", KotlinPackages.declaredPackage(fileOf("@file:OptIn(", "    First::class, // (", "    Second::class,", ")", "", "package game")))
        assertEquals("game", KotlinPackages.declaredPackage(fileOf("@file:OptIn(First::class", "", "package game")), "not closed yet")
    }

    private fun fileOf(vararg lines: String) = lines.joinToString("\n")
}

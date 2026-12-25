/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.code

import com.pandulapeter.kubrikoCreator.actors.NameProblem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FileNamingTest {

    @Test
    fun aFileWithoutAListOfItsOwnCanBePutInAnyPlainFolder() {
        listOf("notes.txt", ".gitignore", "app/src/main/res/values/colors.xml", "src/commonMain/kotlin/game/Hud.kt", "tools/run me.sh").forEach { assertNull(FileNaming.validate(it), it) }
        mapOf(
            "docs/plan.md" to NameProblem.FILE_OF_A_LIST,
            "screenplay/hero.txt" to NameProblem.FILE_OF_A_LIST,
            "src/commonMain/composeResources/drawable/hero.png" to NameProblem.FILE_OF_A_LIST,
            "src/commonMain/composeResources/files/scenes/cave.json" to NameProblem.FILE_OF_A_LIST,
            "app/build/notes.txt" to NameProblem.FILE_IN_LEFT_OUT_FOLDER,
            ".hidden/notes.txt" to NameProblem.FILE_FIRST_CHARACTER,
            "..txt" to NameProblem.FILE_FIRST_CHARACTER,
            "a!b.txt" to NameProblem.FILE_CHARACTERS,
            "../notes.txt" to NameProblem.FILE_FIRST_CHARACTER,
            "docs//notes.txt" to NameProblem.PATH_PART_EMPTY,
            "" to NameProblem.PATH_PART_EMPTY,
            "/notes.txt" to NameProblem.PATH_PART_EMPTY,
            "src/ui/.kt" to NameProblem.PATH_PART_EMPTY,
            "aux.txt" to NameProblem.NAME_RESERVED_ON_WINDOWS,
        ).forEach { (path, problem) -> assertEquals(problem to emptyList(), FileNaming.validate(path), path) }
        assertEquals(NameProblem.FILE_PATH_TOO_LONG to listOf("200"), FileNaming.validate("a".repeat(197) + ".txt"))
    }

    @Test
    fun aFolderThatIsThereMayBeCalledAnything() {
        assertNull(FileNaming.validate(".github/workflows/tests.yml", existingFolder = ".github"))
        assertEquals(NameProblem.FILE_FIRST_CHARACTER to emptyList(), FileNaming.validate(".github/.more/tests.yml", existingFolder = ".github"))
    }

    @Test
    fun aNewFileIsOneTheCodeEditorOpens() {
        assertNull(FileNaming.validateNew("notes.txt"))
        assertEquals(NameProblem.FILE_NOT_TEXT to emptyList(), FileNaming.validateNew("notes"))
        assertNull(FileNaming.validate("notes"), "One that is there can be called that.")
    }

    @Test
    fun aKotlinFileStaysOneWhateverItIsCalled() {
        assertEquals("src/Hud.kt", FileNaming.kotlinPathOf("src", "Hud"))
        assertEquals("src/ui/Hud.kt", FileNaming.kotlinPathOf("src", "ui/Hud.kt"))
        assertEquals("src/Score.kt", FileNaming.renamedPathOf("src/Hud.kt", "Score"))
        assertEquals("Score.kt", FileNaming.renamedPathOf("Hud.kt", "Score.kt"))
        assertEquals("docs/plan.json", FileNaming.renamedPathOf("docs/notes.txt", "plan.json"))
    }

    @Test
    fun aNewKotlinFileStartsWithThePackageOfItsFolders() {
        assertEquals("package com.game.ui\n\n", FileNaming.kotlinTextOf("com.game", "ui/Hud"))
        assertEquals("package com.`in`.`object`\n\n", FileNaming.kotlinTextOf("com.in", "object/Hud"))
        assertEquals("", FileNaming.kotlinTextOf("", "Hud"))
        assertEquals("package ui\n\n", FileNaming.kotlinTextOf("", "ui/Hud"))
        assertNull(FileNaming.kotlinFolderProblemOf("ui/menu_2/Hud"))
        assertEquals(NameProblem.KOTLIN_FOLDER, FileNaming.kotlinFolderProblemOf("ui-menu/Hud"))
        assertEquals(NameProblem.KOTLIN_FOLDER, FileNaming.kotlinFolderProblemOf("2d/Hud"))
    }
}

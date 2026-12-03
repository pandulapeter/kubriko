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

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import kotlin.test.Test
import kotlin.test.assertEquals

class KotlinWordFilesTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun aMemberIsAWordOnlyOfTheParentsThatHaveIt() {
        folder.newFile("Creature.kt").writeText("package game\n\nimport com.pandulapeter.kubriko.actor.Actor\n\nabstract class Creature : Actor {\n    @BlockSentence(\"Rest\")\n    fun rest() = Unit\n}\n\nclass Rock : Actor {\n    @BlockSentence(\"Roll\")\n    fun roll() = Unit\n}\n")
        folder.newFile("Walker.kt").writeText("package game\n\nopen class Walker : Creature()\n")
        val kotlin = KotlinWordFiles(folder.root, folder.root, "game.generated").read()
        assertEquals(listOf("game.Creature", "game.Walker"), kotlin.parents.map { it.qualifiedName })
        assertEquals(mapOf("game.Creature.rest" to setOf("game.Creature", "game.Walker")), kotlin.words.associate { it.qualifiedName to it.parents })
    }
}

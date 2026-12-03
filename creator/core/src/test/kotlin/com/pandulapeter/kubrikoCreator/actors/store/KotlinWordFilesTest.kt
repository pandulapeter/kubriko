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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import org.junit.Assume.assumeTrue
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class KotlinWordFilesTest {
    private val root = createTempDirectory().toFile()
    private val file = File(root, "src/commonMain/kotlin/game/Words.kt")
    private val store by lazy {
        File(root, ".kubriko/project.json").apply { parentFile.mkdirs() }.writeText("""{ "packageName": "com.example.game" }""")
        assertNotNull(BlockTypeStore.open(root))
    }

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    private fun declare(function: String) {
        file.parentFile.mkdirs()
        file.writeText("package game\n\n@BlockSentence(\"Act\")\nfun $function() {}\n")
    }

    @Test
    fun theWordsFollowTheirFiles() {
        declare("act")
        assertEquals(listOf("game.act"), store.load().words.map { it.qualifiedName })
        declare("perform")
        assertEquals(listOf("game.perform"), store.load().words.map { it.qualifiedName })
        file.delete()
        assertEquals(emptyList(), store.load().words)
    }

    @Test
    fun aParametersChoicesFollowTheEnumsOwnFile() {
        fun choices() = store.load().words.map { it.choicesOf("gait") }
        file.parentFile.mkdirs()
        file.writeText("package game\n\nimport game.moves.Gait\n\n@BlockSentence(\"Go at a {gait}\")\nfun go(gait: Gait) {}\n")
        assertEquals(emptyList(), choices())
        val enum = File(root, "src/commonMain/kotlin/game/moves/Gait.kt").apply { parentFile.mkdirs() }
        enum.writeText("package game.moves\n\nenum class Gait { WALK, RUN }\n")
        assertEquals(listOf(listOf("WALK", "RUN")), choices())
        enum.writeText("package game.moves\n\nenum class Gait { WALK, TROT, RUN }\n")
        assertEquals(listOf(listOf("WALK", "TROT", "RUN")), choices())
        enum.writeText("package game.other\n\nenum class Gait { WALK, RUN }\n")
        assertEquals(emptyList(), choices())
    }

    @Test
    fun aFileThatCannotBeReadKeepsItsWordsAndFailsNothing() {
        declare("act")
        store.load()
        declare("perform")
        assumeTrue(file.setReadable(false) && !file.canRead())
        assertEquals(listOf("game.act"), store.load().words.map { it.qualifiedName })
        file.setReadable(true)
        assertEquals(listOf("game.perform"), store.load().words.map { it.qualifiedName })
    }

    @Test
    fun aCategoryTakesTheSpellingTheCustomBlocksUse() {
        store.save(ActorTypeDefinition("Walker", events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "hit", category = "Combat"))))
        file.parentFile.mkdirs()
        file.writeText("package game\n\n@BlockSentence(\"Act\", category = \"combat\")\nfun act() {}\n")
        assertEquals("Combat", store.load().words.single().category)
    }

    @Test
    fun theCodeFollowsAWordThatGoesMissingAndComesBack() {
        store.save(ActorTypeDefinition("Walker", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.CallBlock("game.act"))))))
        declare("act")
        assertContains(generated(), "import game.act as act_\n")
        assertContains(generated(), "        act_()\n")
        file.delete()
        assertContains(generated(), "// There is no custom Block called game.act to call.")
        declare("act")
        assertContains(generated(), "        act_()\n")
    }

    private fun generated(): String {
        store.regenerateAll()
        return File(root, "${store.generatedPath}/Walker.kt").readText()
    }
}

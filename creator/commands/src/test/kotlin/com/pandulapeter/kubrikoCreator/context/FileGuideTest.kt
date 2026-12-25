/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.commands.CommandRegistry
import com.pandulapeter.kubrikoCreator.commands.actorTypes.serialName
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class FileGuideTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun theExampleTypeLoadsWithAllItHas() {
        File(folder.root, ".kubriko/actors").mkdirs()
        File(folder.root, ".kubriko/project.json").writeText("""{"packageName": "com.example.game"}""")
        File(folder.root, ".kubriko/actors/Ball.json").writeText(FileGuideTexts.EXAMPLE_TYPE)
        val ball = assertIs<ActorTypeDefinition>(BlockTypeStore.open(folder.root)!!.load().types.single())
        assertEquals(listOf(1, 5), ball.events.map { it.blocks.size })
        assertEquals("hits", ball.properties.single().name)
    }

    @Test
    fun theExampleSceneLoadsWithAnIdForEachActor() {
        val actors = SceneDocument.parse(FileGuideTexts.EXAMPLE_SCENE)
        assertEquals(listOf("SceneSettings", "Ball"), actors.map { it.typeId })
        assertTrue(SceneDocument.isValid(actors))
        assertEquals(0f to 200f, SceneDocument.positionOf(actors[1].state))
        assertTrue(actors.all { it.id.isNotEmpty() })
    }

    @Test
    fun everyBlockIsDescribed() {
        val blocks = FileGuide.pages.getValue("blocks.md").lines()
        BlockKind.entries.forEach { kind -> assertTrue(blocks.any { it == "## ${kind.serialName}" || it.startsWith("## ${kind.serialName} (") }, kind.serialName) }
    }

    @Test
    fun theBlocksTakingTimeNameEveryRoutineTheyWorkIn() {
        val sections = FileGuide.pages.getValue("blocks.md").split("\n## ").associateBy { it.lineSequence().first().substringBefore(' ') }
        listOf("wait", "waitUntil", "repeatForever").forEach { assertContains(sections.getValue(it), "stateRoutine, routine, beat, or conversation", message = it) }
    }

    @Test
    fun aKotlinBodySaysWhereItsFunctionGoesAndWhoCantHaveOne() {
        val kotlinBody = FileGuide.pages.getValue("values.md").lines().single { "`kotlinBody`" in it }
        listOf("blocks/<Type><Name>.kt", "fun <Type>.<name>(<parameters>)", "a parent or children", "otherActorType", "@BlockSentence").forEach { assertContains(kotlinBody, it) }
    }

    @Test
    fun noPageSendsItsReaderToATool() {
        val tools = CommandRegistry.editor.commands.map { it.name }.filter { '_' in it }
        FileGuide.pages.forEach { (page, text) -> assertEquals(emptyList(), tools.filter { it in text }, page) }
    }

    @Test
    fun onlyPagesThatDifferAreWritten() {
        FileGuide.write(folder.root)
        val guide = File(folder.root, FileGuide.FOLDER)
        val blocks = File(guide, "blocks.md").apply { setLastModified(1_000_000) }
        File(guide, "values.md").writeText("from an earlier version")
        FileGuide.write(folder.root)
        assertEquals(1_000_000, blocks.lastModified())
        assertContains(File(guide, "values.md").readText(), "## NumberValue")
        assertEquals("*\n", File(guide, ".gitignore").readText())
    }
}

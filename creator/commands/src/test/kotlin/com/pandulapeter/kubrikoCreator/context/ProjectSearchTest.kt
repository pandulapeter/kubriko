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
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.EveryBlockTypes
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.OfferInteraction
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.putProjectBlock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ProjectSearchTest {
    private val ball = ActorTypeDefinition(
        name = "Ball",
        description = "Bounces off every wall",
        properties = listOf(PropertyDefinition.Number("wallHits")),
        events = listOf(
            EventDefinition(EventType.EDGE_TOUCHED, blocks = listOf(BlockDefinition.Log("Hit a WALL"), BlockDefinition.Kotlin("val a = 1\nprintln(\"wall wall\")"))),
        ),
    )
    private val game = ManagerTypeDefinition("Game", texts = listOf(ScreenTextDefinition("Walls left: {walls}")), kotlinUi = "Text(\"Wall\")")
    private val markdown = mapOf("screenplay/story.md" to "# Story\n\nThe ball breaks every wall.", "NOTES.md" to "nothing here")

    private fun search(query: String, limit: Int = 100) = ProjectSearch.search(
        query = query,
        types = listOf(ball, game),
        markdown = markdown,
        limit = limit,
    )

    @Test
    fun everyTypesTextsComeFirstThenTheMarkdownEachLineWithItsMatchesMarked() = assertEquals(
        listOf(
            "Ball (description): Bounces off every wall",
            "Ball#0.0 (Block text): Hit a WALL",
            "Ball#0.1:2 (Kotlin): println(\"wall wall\")",
            "Game text 0 (screen text): Walls left: {walls}",
            "Game Kotlin UI:1 (Kotlin): Text(\"Wall\")",
            "screenplay/story.md:3 (Markdown): The ball breaks every wall.",
        ),
        search("wall").hits.map { it.toString() },
    )

    @Test
    fun everyMatchOfALineIsMarked() {
        val hits = search("wall").hits
        assertEquals(listOf(9..12, 14..17), hits.single { it.kind == SearchHit.Kind.KOTLIN && it.line == 2 }.ranges)
    }

    @Test
    fun aBlankQueryFindsNothing() {
        assertEquals(SearchResults(emptyList(), 0), search("  "))
    }

    @Test
    fun theNameABlockLooksForActorsByIsFound() {
        val blocks = listOf(BlockDefinition.WithActors("Ball", WhichActors.NAMED, TextValue.Fixed("Gate")), BlockDefinition.WithActors("Ball", WhichActors.EVERY, TextValue.Fixed("Gate")))
        val guard = ActorTypeDefinition("Guard", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = blocks)))
        val hits = ProjectSearch.search("gate", listOf(guard), emptyMap(), limit = 10).hits
        assertEquals(listOf("Guard#0.0 (Block text): Gate"), hits.map { it.toString() })
    }

    @OptIn(EditorMutation::class)
    @Test
    fun theTextOfASharedCustomBlockIsFound() = runTest {
        val context = commandContext(ball)
        context.blockTypes!!.putProjectBlock(EventDefinition(EventType.CUSTOM_BLOCK, name = "greet", blocks = listOf(BlockDefinition.Log("Well met"))))
        assertEquals(listOf(UsagePlace.InModel(RelationPlace.Type(ProjectCustomBlocks.TYPE_NAME, 0, 0))), context.searchProject("well met", limit = 10).hits.map { it.place })
    }

    @Test
    fun whatABlockOffersAndGivesACustomBlockIsFound() {
        val blocks = listOf(
            OfferInteraction(prompt = TextValue.Fixed("Talk to the smith")),
            BlockDefinition.CallBlock("say", arguments = listOf(BlockArgument.Text("line", TextValue.Fixed("The smith nods")))),
        )
        val smith = ActorTypeDefinition("Smith", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = blocks)))
        val hits = ProjectSearch.search("the smith", listOf(smith), emptyMap(), limit = 10).hits
        assertEquals(listOf("Smith#0.0 (Block text): Talk to the smith", "Smith#0.1 (Block text): The smith nods"), hits.map { it.toString() })
    }

    @Test
    fun everyTextWrittenInABlockIsFound() {
        // Read from what each Block says it holds, so that a text of a new kind of Block counts without being named here.
        val written = Regex("""(?:Fixed\(text|Log\(message|Kotlin\(code)=([^)\n]+)""")
        val blocks = EveryBlockTypes.all.flatMap { type -> type.events.flatMap { it.blocks } }.associateWith { block -> written.findAll(block.toString()).map { it.groupValues[1] }.toList() }
        assertTrue(blocks.values.sumOf { it.size } > 10)
        val missed = blocks.mapNotNull { (block, texts) ->
            val type = ActorTypeDefinition("Every", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(block))))
            texts.filter { text -> ProjectSearch.search(text, listOf(type), emptyMap(), limit = 1).total == 0 }.ifEmpty { null }?.let { "$it of $block" }
        }
        assertEquals(emptyList(), missed)
    }

    @Test
    fun handWrittenKotlinIsFoundByItsLinesBeforeThePages() = assertEquals(
        listOf("src/Wall.kt:3 (Kotlin): class Wall(", "screenplay/story.md:3 (Markdown): The ball breaks every wall."),
        ProjectSearch.search("wall", emptyList(), markdown, mapOf("src/Wall.kt" to "package game\n\nclass Wall(\n)", "src/Ball.kt" to "class Ball"), limit = 10).hits.map { it.toString() },
    )

    @Test
    fun theOtherTextFilesAreFoundLastByTheirLines() = assertEquals(
        listOf("screenplay/story.md:3 (Markdown): The ball breaks every wall.", "gradle.properties:2 (text file): game.name=Wall"),
        ProjectSearch.search("wall", emptyList(), markdown, textFiles = mapOf("gradle.properties" to "a=1\ngame.name=Wall\n"), limit = 10).hits.map { it.toString() },
    )

    @Test
    fun theHitsStopAtTheLimitButAreCountedInAll() {
        val results = search("wall", limit = 3)
        assertEquals(3, results.hits.size)
        assertEquals(6, results.total)
    }

    @Test
    fun aLongLineIsShortenedAroundItsFirstMatch() {
        val long = "x".repeat(200) + "needle" + "y".repeat(200)
        val hit = ProjectSearch.search("needle", emptyList(), mapOf("a.md" to long), limit = 10).hits.single()
        assertEquals(true, hit.text.startsWith("…") && hit.text.endsWith("…"))
        assertEquals("needle", hit.text.substring(hit.ranges.single().first, hit.ranges.single().last + 1))
    }
}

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
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionKindSamples
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.EveryBlockProject
import com.pandulapeter.kubrikoCreator.actors.FixtureProjectWriter
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class GeneratedTypeCodeTest {
    private val root = createTempDirectory().toFile()

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun everyTypesCodeIsTheSameWithAndWithoutTheCache() {
        val store = EveryBlockProject.create(root)
        val loaded = store.load()
        val types = loaded.toModel().typesAsGenerated
        val everyGeneratedFile = types.mapTo(HashSet(GeneratedNames.ALL)) { it.name }
        fun generatedTexts() = File(root, store.generatedPath).walkTopDown().filter { it.isFile }.associate { it.name to it.readText() }
        types.forEach { changed ->
            mapOf("emptied" to withBlocks(changed) { emptyList() }, "logging" to withBlocks(changed) { it + BlockDefinition.Log("changed") }).forEach { (change, mutated) ->
                // The project it would leave is the unchanged one, already generated, so the next change would find no cache to be wrong.
                if (mutated == changed) return@forEach
                val project = loaded.toModel().copy(types = types.map { if (it.name == changed.name) mutated else it })
                store.regenerate(loaded.toModel())
                store.regenerate(project)
                val cached = generatedTexts()
                // What is overwritten is generated without the cache. A store of its own would read all the code again.
                store.regenerate(project, overwriting = everyGeneratedFile)
                assertEquals(generatedTexts(), cached, "The code generated from the cache differs once the Blocks of ${changed.name} are $change.")
            }
        }
    }

    @Test
    fun theCacheIsNotUsedOnceDefinitionsATypesCodeReadsChanged() = DefinitionKinds.all.forEach { kind ->
        val store = FixtureProjectWriter.openProject(File(root, kind.id), "com.example.game")
        val sender = ActorTypeDefinition(name = "Ball", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SendEvent(DefinitionKindSamples.nameOf(DefinitionKinds.CUSTOM_EVENTS))))))
        fun <T : Any> DefinitionSets.withSampleOf(sampled: DefinitionKind<T>) = with(sampled, listOf(DefinitionKindSamples.of(sampled)))
        val all = DefinitionKinds.all.fold(DefinitionSets.EMPTY) { sets, sampled -> sets.withSampleOf(sampled) }
        val withoutKind = DefinitionKinds.all.filter { it != kind }.fold(DefinitionSets.EMPTY) { sets, sampled -> sets.withSampleOf(sampled) }
        fun projectWith(definitions: DefinitionSets) = ProjectModel.EMPTY.copy(types = listOf(sender), definitions = definitions)
        fun generatedText() = File(root, "${kind.id}/${store.generatedPath}/Ball.kt").readText()
        store.regenerate(projectWith(all))
        store.regenerate(projectWith(withoutKind))
        val cached = generatedText()
        store.regenerate(projectWith(withoutKind), overwriting = setOf("Ball"))
        assertEquals(generatedText(), cached, "$kind")
    }

    @Test
    fun aTypeIsGeneratedAgainOnlyOnceItOrTheShapeOfTheProjectChanged() {
        val ball = ActorTypeDefinition(name = "Ball", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Log("a")))))
        val wall = ActorTypeDefinition(name = "Wall")
        val code = GeneratedTypeCode()
        var generatedCount = 0
        fun textOf(definition: BlockTypeDefinition, isCached: Boolean = true) = code.textOf(definition, isCached) { "${definition.name} ${++generatedCount}" }
        code.begin(shapeOf(ball, wall))
        assertEquals("Ball 1", textOf(ball))
        assertEquals("Ball 1", textOf(ball))
        assertEquals("Ball 2", textOf(ball, isCached = false))
        assertEquals("Ball 3", textOf(ball))
        code.begin(shapeOf(ball, wall))
        assertEquals("Ball 3", textOf(ball))
        val changedBall = ball.copy(width = 5f)
        assertEquals("Ball 4", textOf(changedBall))
        val wallWithAProperty = wall.copy(properties = listOf(PropertyDefinition.Number("speed")))
        code.begin(shapeOf(changedBall, wallWithAProperty))
        assertEquals("Ball 5", textOf(changedBall))
        code.begin(shapeOf(changedBall, withBlocks(wallWithAProperty) { listOf(BlockDefinition.Log("b")) }))
        assertEquals("Ball 5", textOf(changedBall))
    }

    private fun withBlocks(definition: BlockTypeDefinition, blocks: (List<BlockDefinition>) -> List<BlockDefinition>) = definition.withEvents(
        definition.events.map { event -> if (event.type == EventType.CUSTOM_BLOCK) event else event.copy(blocks = blocks(event.blocks)) },
    )

    private fun shapeOf(vararg types: BlockTypeDefinition) = ProjectShape(
        packageName = "com.example.game",
        types = types.map { withBlocks(it) { emptyList() } },
        converted = emptyList(),
        kubrikoVersion = null,
        spriteSheets = emptyMap(),
        definitions = DefinitionSets.EMPTY,
        words = emptyList(),
        usesSaving = false,
        kotlinParents = emptyList(),
        kotlinManagers = emptyList(),
        countedTypes = emptyList(),
        timedFamilies = emptySet(),
        watches = emptyList(),
        actedOn = emptyMap(),
        navigatingActorTypeNames = emptySet(),
        conversations = emptyMap(),
    )
}

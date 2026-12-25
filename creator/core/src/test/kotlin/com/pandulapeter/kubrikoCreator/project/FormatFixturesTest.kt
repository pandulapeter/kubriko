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

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CreatorProjectSettings
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.EveryBlockTypes
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDescriptions
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Pins the files of a project as Kubriko Creator writes them, names, values, and defaults included, with the fixture project
 * in `src/test/resources/format`: it decodes to [EveryBlockTypes], each Block once, and is written back byte for byte. The
 * family is in a folder, and two types have a description, so that every field is written.
 *
 * A change to the format edits the fixture in place (`KUBRIKO_CREATOR_UPDATE_GOLDEN=true` rewrites its types for review as a
 * diff); the fixture is never copied per version.
 */
class FormatFixturesTest {
    private val fixture = File("src/test/resources/format")

    /**
     * The types with each Block only where it first appears, so that the fixture grows by a Block's own lines rather than by
     * as many copies of it as there are Events.
     */
    private val knownTypes = run {
        val seenBlocks = HashSet<BlockDefinition>()
        EveryBlockTypes.all.map { type ->
            val described = when (type) {
                in EveryBlockTypes.family -> type.withFolder("family")
                EveryBlockTypes.everyBlockInEveryEvent -> EveryBlockTypes.everyBlockInEveryEvent.copy(description = "Uses \"every\" Block,\nin every Event.")
                EveryBlockTypes.everyManager -> EveryBlockTypes.everyManager.copy(description = "Keeps the score.")
                else -> type
            }
            described.withEvents(described.events.map { event -> event.copy(blocks = event.blocks.filter(seenBlocks::add)) })
        }.sortedBy { it.name }
    }
    private val settingsJson = Json { ignoreUnknownKeys = true }

    @Test
    fun theFixtureDecodesToTheKnownTypes() {
        val project = copyOfFixture()
        val loaded = BlockTypeStore.open(project)!!.load()
        assertEquals(emptyList(), loaded.unreadableFiles)
        assertEquals(knownTypes, loaded.types)
        assertEquals(listOf("Spark"), loaded.convertedNames)
        assertEquals(EveryBlockTypes.projectBlocks, loaded.projectBlocks)
        assertEquals(EveryBlockTypes.customEvents.sortedBy { it.name }, loaded.customEvents)
        assertEquals(EveryBlockTypes.cast.sortedBy { it.name }, loaded.definitions[DefinitionKinds.CAST])
        assertEquals(EveryBlockTypes.conversations.sortedBy { it.name }, loaded.definitions[DefinitionKinds.CONVERSATIONS])
        val textsBefore = textsOf(project)
        assertEquals(ProjectFormatStatus.Writable, ProjectFormat(project, "test").prepare())
        assertEquals(textsBefore, textsOf(project))
    }

    @Test
    fun theFixtureIsWrittenByteForByte() {
        val project = testDirectory()
        File(fixture, BlockTypeStore.SETTINGS_FILE).copyTo(File(project, BlockTypeStore.SETTINGS_FILE))
        val store = BlockTypeStore.open(project)!!
        knownTypes.forEach { store.save(it) }
        EveryBlockTypes.projectBlocks.forEach { store.saveDefinition(DefinitionKinds.PROJECT_BLOCKS, it) }
        EveryBlockTypes.customEvents.forEach { store.saveDefinition(DefinitionKinds.CUSTOM_EVENTS, it) }
        EveryBlockTypes.cast.forEach { store.saveDefinition(DefinitionKinds.CAST, it) }
        EveryBlockTypes.conversations.forEach { store.saveDefinition(DefinitionKinds.CONVERSATIONS, it) }
        val paths = knownTypes.map(DefinitionPaths::definitionPath) +
            EveryBlockTypes.projectBlocks.map { DefinitionKinds.PROJECT_BLOCKS.pathOf(checkNotNull(it.name)) } +
            EveryBlockTypes.customEvents.map { DefinitionPaths.customEventPath(it.name) } +
            EveryBlockTypes.cast.map { DefinitionKinds.CAST.pathOf(it.name) } +
            EveryBlockTypes.conversations.map { DefinitionKinds.CONVERSATIONS.pathOf(checkNotNull(it.name)) }
        if (System.getenv("KUBRIKO_CREATOR_UPDATE_GOLDEN") == "true") {
            paths.forEach { File(project, it).copyTo(File(fixture, it), overwrite = true) }
            fail("The format fixture is written; review the diff.")
        }
        paths.forEach { assertEquals(File(fixture, it).readText().replace("\r\n", "\n"), File(project, it).readText(), "$it is written differently.") }
    }

    @Test
    fun theFixtureStaysSmall() {
        val size = fixture.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        assertTrue(size <= SIZE_LIMIT, "The format fixture grew to $size bytes, over its limit of $SIZE_LIMIT: a Block belongs in it once, and no version of it is kept.")
    }

    @Test
    fun projectSettingsKeepTheirFieldNames() {
        val text = File(copyOfFixture(), BlockTypeStore.SETTINGS_FILE).readText()
        assertEquals(
            CreatorProjectSettings(
                packageName = "com.example.formats",
                templateVersion = 9,
                formatVersion = ProjectFormat.CURRENT_VERSION,
                minimumCreatorVersion = "0.0.0-fixture",
            ),
            settingsJson.decodeFromString(CreatorProjectSettings.serializer(), text),
        )
    }

    @Test
    fun sceneDescriptionsAndScenesKeepTheirShape() {
        val project = copyOfFixture()
        assertEquals(
            mapOf(
                "level" to "The first level, with \"quotes\".",
                "menu" to "The title screen.",
            ),
            SceneDescriptions(project, OwnWrites()).all(),
        )
        val levelText = File(project, "src/commonMain/composeResources/files/scenes/level.json").readText()
        val parsed = SceneDocument.parse(levelText)
        assertEquals(
            listOf(
                SceneActorEntry(
                    typeId = "EveryBlock",
                    state = """{"body":{"position":{"x":10.0,"y":-20.5},"size":{"width":64.0,"height":32.0}}}""",
                    id = "a1b2c3",
                ),
                SceneActorEntry(
                    typeId = "wall",
                    state = """{"body":{"position":{"x":0.0,"y":100.0}},"isSolid":true}""",
                    id = "i1",
                ),
            ),
            parsed,
        )
        assertEquals(levelText, SceneDocument.format(parsed))
    }

    private fun copyOfFixture() = testDirectory().also { fixture.copyRecursively(it, overwrite = true) }

    private fun textsOf(directory: File) = directory.walkTopDown()
        .filter { it.isFile }
        .associate { it.relativeTo(directory).invariantSeparatorsPath to it.readText() }

    private companion object {
        const val SIZE_LIMIT = 500_000L
    }
}

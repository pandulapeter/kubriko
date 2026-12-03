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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CreatorProjectSettings
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.EveryBlockTypes
import com.pandulapeter.kubrikoCreator.actors.EveryListUse
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDescriptions
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Pins the files of a project as each format version writes them, with one fixture project per version in
 * `src/test/resources/formats/v<version>`: the current version's decodes to [EveryBlockTypes] and is written back byte for
 * byte, and every older one is brought up to it. The family is in a folder, and two types have a description, so that every
 * field is written. [PersistedShapeTest] pins the shape; these pin names, values, and defaults.
 *
 * A released version's folder is never edited ("released" meaning present on `main` when a Kubriko Creator release was cut;
 * until releases are tagged, every folder on `main`). Raising the format version copies `v<N>` to `v<N+1>`, and edits the
 * copy to show what the raise added. A test that reads a fixture of an older version reads it through
 * [ProjectFormat.prepare]. Version 0 is kept because [ProjectFormat.MIGRATIONS] still reads it.
 */
class FormatFixturesTest {
    private val fixtures = File(assertNotNull(javaClass.getResource("/formats"), "The format fixtures are missing.").toURI()).also {
        assertTrue(it.isDirectory, "${it.path} isn't a folder.")
    }
    private val knownTypes = EveryBlockTypes.all.map { type ->
        when (type) {
            in EveryBlockTypes.family -> type.withFolder("family")
            EveryBlockTypes.everyBlockInEveryEvent -> EveryBlockTypes.everyBlockInEveryEvent.copy(description = "Uses \"every\" Block,\nin every Event.")
            EveryBlockTypes.everyManager -> EveryBlockTypes.everyManager.copy(description = "Keeps the score.")
            else -> type
        }
    }.sortedBy { it.name }
    private val settingsJson = Json { ignoreUnknownKeys = true }

    @Test
    fun theCurrentFormatDecodesToTheKnownTypes() {
        val project = copyOfFixture(ProjectFormat.CURRENT_VERSION)
        val loaded = BlockTypeStore.open(project)!!.load()
        assertEquals(emptyList(), loaded.unreadableFiles)
        assertEquals(knownTypes, loaded.types)
        assertEquals(listOf("Spark"), loaded.convertedNames)
        assertEquals(EveryBlockTypes.projectBlocks, loaded.projectBlocks)
        assertEquals(EveryBlockTypes.customEvents.sortedBy { it.name }, loaded.customEvents)
        val textsBefore = textsOf(project)
        assertEquals(ProjectFormatStatus.Writable, ProjectFormat(project, "test").prepare())
        assertEquals(textsBefore, textsOf(project))
    }

    @Test
    fun theCurrentFormatIsWrittenByteForByte() {
        val fixture = copyOfFixture(ProjectFormat.CURRENT_VERSION)
        knownTypes.forEach { type ->
            val project = testDirectory()
            File(fixture, BlockTypeStore.SETTINGS_FILE).copyTo(File(project, BlockTypeStore.SETTINGS_FILE))
            BlockTypeStore.open(project)!!.save(type)
            val path = DefinitionPaths.definitionPath(type)
            assertEquals(File(fixture, path).readText(), File(project, path).readText(), "$path is written differently.")
        }
        EveryBlockTypes.projectBlocks.forEach { block ->
            val project = testDirectory()
            File(fixture, BlockTypeStore.SETTINGS_FILE).copyTo(File(project, BlockTypeStore.SETTINGS_FILE))
            BlockTypeStore.open(project)!!.saveProjectBlock(block)
            val path = DefinitionPaths.projectBlockPath(checkNotNull(block.name))
            assertEquals(File(fixture, path).readText(), File(project, path).readText(), "$path is written differently.")
        }
        EveryBlockTypes.customEvents.forEach { event ->
            val project = testDirectory()
            File(fixture, BlockTypeStore.SETTINGS_FILE).copyTo(File(project, BlockTypeStore.SETTINGS_FILE))
            BlockTypeStore.open(project)!!.saveCustomEvent(event)
            val path = DefinitionPaths.customEventPath(event.name)
            assertEquals(File(fixture, path).readText(), File(project, path).readText(), "$path is written differently.")
        }
    }

    @Test
    fun projectSettingsKeepTheirFieldNames() {
        val text = File(copyOfFixture(ProjectFormat.CURRENT_VERSION), BlockTypeStore.SETTINGS_FILE).readText()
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
        val project = copyOfFixture(ProjectFormat.CURRENT_VERSION)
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

    @Test
    fun everyOlderFormatIsBroughtUpToTheCurrentOne() {
        (0 until ProjectFormat.CURRENT_VERSION).forEach { version ->
            val project = copyOfFixture(version)
            assertEquals(ProjectFormatStatus.Writable, ProjectFormat(project, "test").prepare())
            val loaded = BlockTypeStore.open(project)!!.load()
            assertEquals(emptyList(), loaded.unreadableFiles, "v$version has unreadable files.")
            assertEquals(knownTypes.map { it.asOf(version) }, loaded.types, "v$version isn't brought up to the current format.")
            assertEquals(if (version < 34) emptyList() else EveryBlockTypes.projectBlocks, loaded.projectBlocks, "v$version has other project custom Blocks.")
            assertEquals(if (version < 35) emptyList() else EveryBlockTypes.customEvents.sortedBy { it.name }, loaded.customEvents, "v$version has other custom Events.")
            val settings = settingsJson.decodeFromString(
                CreatorProjectSettings.serializer(),
                File(project, BlockTypeStore.SETTINGS_FILE).readText(),
            )
            assertEquals(ProjectFormat.CURRENT_VERSION, settings.formatVersion)
        }
    }

    @Test
    fun thereIsAFixtureForEveryFormatVersion() {
        assertEquals(
            (0..ProjectFormat.CURRENT_VERSION).mapTo(sortedSetOf()) { "v$it" },
            fixtures.listFiles().orEmpty().filter { it.isDirectory }.mapTo(sortedSetOf()) { it.name },
            "Raising the format version copies the folder of the previous version to a new one, edited to show what it adds; " +
                "a released version's folder is never edited.",
        )
    }

    /**
     * [this] type as a project of format [version] could hold it, without what later versions added, which bringing it
     * up to the current format doesn't make up.
     */
    private fun BlockTypeDefinition.asOf(version: Int): BlockTypeDefinition {
        if (version >= 40) return this
        val withoutLists = withEvents(events - EveryListUse.events.values.toSet())
            .let { it.withProperties(it.properties - (EveryListUse.properties + EveryListUse.changedProperty).toSet()) }
            .let { if (it is ManagerTypeDefinition) it.copy(texts = it.texts - EveryListUse.text) else it }
        if (version == 39) return withoutLists
        val withoutActingOnOther = withoutLists.withEvents(withoutLists.events - EveryBlockTypes.actingOnOtherEvents.values.toSet())
        if (version == 38) return withoutActingOnOther
        val withoutNewActorValues = withoutActingOnOther.withEvents(withoutActingOnOther.events - EveryBlockTypes.newActorValueEvents.values.toSet())
        if (version == 37) return withoutNewActorValues
        val withoutNamedActors = withoutNewActorValues.withEvents(withoutNewActorValues.events - EveryBlockTypes.namedActorEvents.values.toSet())
        if (version == 36) return withoutNamedActors
        val withoutOtherActors = withoutNamedActors.withEvents(withoutNamedActors.events - EveryBlockTypes.otherActorEvents.values.toSet())
        if (version == 35) return withoutOtherActors
        val withoutCustomEvents = withoutOtherActors.withEvents(withoutOtherActors.events - EveryBlockTypes.customEventEvents.values.flatten().toSet())
        if (version == 34) return withoutCustomEvents
        return withoutCustomEvents.withEvents(withoutCustomEvents.events - EveryBlockTypes.projectBlockCallEvents.values.toSet()).asOfBeforeProjectBlocks(version)
    }

    private fun BlockTypeDefinition.asOfBeforeProjectBlocks(version: Int): BlockTypeDefinition {
        if (version >= 33) return this
        if (version == 32) return withEvents(events - EveryBlockTypes.kotlinBodyEvents.toSet())
        val withoutKotlinBodies = withEvents(events - EveryBlockTypes.kotlinBodyEvents.toSet())
        val withoutSceneAndKeyParameters = withoutKotlinBodies.withReferenceParametersOf(version = 31)
        if (version == 31) return withoutSceneAndKeyParameters
        val withoutReferenceParameters = withoutKotlinBodies.withReferenceParametersOf(version = 30)
        if (version == 30) return withoutReferenceParameters
        val withoutLocals = withoutReferenceParameters.withEvents(withoutReferenceParameters.events.map { event -> event.copy(locals = emptyList(), blocks = event.blocks.without(EveryBlockTypes.localValueBlocks)) })
        if (version == 29) return withoutLocals
        val withoutResults = withoutLocals.withEvents(
            withoutLocals.events.filterNot { it in EveryBlockTypes.resultCustomBlocks }.map { event -> event.copy(blocks = event.blocks.without(EveryBlockTypes.resultBlocks)) },
        )
        if (version == 28) return withoutResults
        val withoutReading = withoutResults.withEvents(withoutResults.events.map { it.copy(sentence = null, category = null, icon = null) })
        if (version == 27) return withoutReading
        val withoutCustomBlocks = withoutReading.withEvents(withoutReading.events.filterNot { it.type.isCustomBlock }.map { event -> event.copy(blocks = event.blocks.without(callBlocksWithoutReferenceArguments)) })
        if (version >= 25) return withoutCustomBlocks
        val withoutComposable = (withoutCustomBlocks as? ManagerTypeDefinition)?.copy(composable = null) ?: withoutCustomBlocks
        if (version == 24) return withoutComposable
        val withoutFontFiles = (withoutComposable as? ManagerTypeDefinition)?.let { it.copy(texts = it.texts - EveryBlockTypes.fontFileText) } ?: withoutComposable
        if (version == 23) return withoutFontFiles
        val withoutSize = withoutFontFiles.withEvents(withoutFontFiles.events.map { event -> event.copy(blocks = event.blocks.without(EveryBlockTypes.sizeBlocks)) })
        if (version == 22) return withoutSize
        val withoutCamera = withoutSize.withEvents(withoutSize.events.map { event -> event.copy(blocks = event.blocks.without(EveryBlockTypes.cameraBlocks)) })
        if (version == 21) return withoutCamera
        val withoutAudioValues = withoutCamera.withProperties(withoutCamera.properties - EveryBlockTypes.audioProperties.toSet())
            .let { type -> type.withEvents(type.events.map { event -> event.copy(blocks = event.blocks.without(EveryBlockTypes.audioValueBlocks)) }) }
        if (version == 20) return withoutAudioValues
        val withoutVolumes = withoutAudioValues.withEvents(withoutAudioValues.events.map { event -> event.copy(blocks = event.blocks.without(EveryBlockTypes.volumeBlocks)) })
        if (version == 19) return withoutVolumes
        val withoutDistances = withoutVolumes.withEvents(withoutVolumes.events.map { event -> event.copy(blocks = event.blocks.without(EveryBlockTypes.distanceBlocks)) })
        if (version == 18) return withoutDistances
        val withoutTextAndToggleValues = withoutDistances.withEvents(withoutDistances.events.map { event -> event.copy(blocks = event.blocks.without(EveryBlockTypes.textAndToggleValueBlocks)) })
            .let { if (it is ManagerTypeDefinition) it.copy(texts = it.texts - EveryBlockTypes.textAndToggleValueText) else it }
        if (version == 17) return withoutTextAndToggleValues
        val withoutMoreEvents = withoutTextAndToggleValues.withEvents(withoutTextAndToggleValues.events.filterNot { it.type == EventType.KEY_RELEASED || it.type == EventType.KEY_HELD || it.type == EventType.REMOVED_FROM_SCENE })
        if (version == 16) return withoutMoreEvents
        val withoutCombinedConditions = withoutMoreEvents.withEvents(withoutMoreEvents.events.map { event -> event.copy(blocks = event.blocks.without(EveryBlockTypes.combinedConditionBlocks)) })
            .let { if (it is ManagerTypeDefinition) it.copy(texts = it.texts - EveryBlockTypes.combinedConditionText) else it }
        if (version == 15) return withoutCombinedConditions
        val withoutActorTypeReferences = withoutCombinedConditions.withProperties(withoutCombinedConditions.properties - EveryBlockTypes.actorTypeProperty)
            .withEvents(withoutCombinedConditions.events.map { event -> event.copy(blocks = event.blocks.without(EveryBlockTypes.actorTypeValueBlocks)) })
        if (version == 14) return withoutActorTypeReferences
        val withoutColorProperties = withoutActorTypeReferences.withProperties(withoutActorTypeReferences.properties - EveryBlockTypes.colorProperty)
            .withEvents(withoutActorTypeReferences.events.map { event -> event.copy(blocks = event.blocks.without(EveryBlockTypes.colorPropertyBlocks)) })
        if (version == 13) return withoutColorProperties
        val withoutTextOptions = if (withoutColorProperties is ManagerTypeDefinition) withoutColorProperties.copy(texts = withoutColorProperties.texts - EveryBlockTypes.textOptionTexts.toSet()) else withoutColorProperties
        if (version == 12) return withoutTextOptions
        val withoutActorWatching = withoutTextOptions.withEvents(
            withoutTextOptions.events.filterNot { it.type == EventType.ACTOR_ADDED || it.type == EventType.ACTOR_REMOVED }
                .map { event -> event.copy(blocks = event.blocks.without(EveryBlockTypes.actorCountBlocks)) },
        )
        if (version == 11) return withoutActorWatching
        val withoutSteering = withoutActorWatching.withEvents(withoutActorWatching.events.map { event -> event.copy(blocks = event.blocks.without(EveryBlockTypes.steeringBlocks)) })
        if (version == 10) return withoutSteering
        val withoutAnimate = withoutSteering.withEvents(withoutSteering.events.map { event -> event.copy(blocks = event.blocks.without(EveryBlockTypes.animateBlocks)) })
        if (version == 9) return withoutAnimate
        val withoutAppearance = withoutAnimate.withEvents(withoutAnimate.events.map { event -> event.copy(blocks = event.blocks.without(EveryBlockTypes.appearanceBlocks)) })
        if (version == 8) return withoutAppearance
        val withoutDirections = withoutAppearance.withEvents(withoutAppearance.events.map { event -> event.copy(blocks = event.blocks.without(EveryBlockTypes.directionBlocks)) })
        if (version == 7) return withoutDirections
        val withoutLeaving = withoutDirections.withEvents(withoutDirections.events.filterNot { it.type == EventType.LEFT_SCENE }).let { type ->
            if (type is ActorTypeDefinition) type.copy(staysInsideScene = true) else type
        }
        if (version == 6) return withoutLeaving
        val withoutEdges = withoutLeaving.withEvents(withoutLeaving.events.map { event -> event.copy(blocks = event.blocks.without(EveryBlockTypes.edgeValueBlocks)) })
        if (version == 5) return withoutEdges
        val withFixedNumbers = withoutEdges.withEvents(withoutEdges.events.map { event -> event.copy(blocks = event.blocks.without(EveryBlockTypes.numberValueBlocks)) })
        if (version == 4) return withFixedNumbers
        val withoutAnimation = withFixedNumbers.withEvents(withFixedNumbers.events.map { event -> event.copy(blocks = event.blocks.filterNot { it is BlockDefinition.SetFrame || it is BlockDefinition.SetAnimation }) })
        return if (withoutAnimation is ActorTypeDefinition) withoutAnimation.copy(tintsSprite = false) else withoutAnimation
    }

    /**
     * [this] type without the parameters (and the Blocks reading them, and the arguments given them) that came after
     * format version [version]: version 31's Actor type, sound, and music ones from 30, and version 32's Scene and key
     * ones from 31.
     */
    private fun BlockTypeDefinition.withReferenceParametersOf(version: Int): BlockTypeDefinition {
        val laterParameters = EveryBlockTypes.referenceParameters.filter { version < 31 || it is PropertyDefinition.Scene || it is PropertyDefinition.Key }.toSet()
        val laterArguments = EveryBlockTypes.referenceArguments.filter { version < 31 || it is BlockArgument.Scene || it is BlockArgument.Key }.toSet()
        val laterBlocks = if (version < 31) EveryBlockTypes.referenceParameterBlocks else EveryBlockTypes.referenceParameterBlocks.drop(3)
        return withEvents(
            events.map { event ->
                event.copy(
                    parameters = event.parameters - laterParameters,
                    blocks = event.blocks.without(laterBlocks).map { block ->
                        if (block is BlockDefinition.CallBlock) block.copy(arguments = block.arguments - laterArguments) else block
                    },
                )
            },
        )
    }

    /**
     * [EveryBlockTypes.callBlocks] as a project of format version 30 or older holds them, without the arguments of the
     * parameter kinds version 31 added.
     */
    private val callBlocksWithoutReferenceArguments = EveryBlockTypes.callBlocks.map { block ->
        if (block is BlockDefinition.CallBlock) block.copy(arguments = block.arguments - EveryBlockTypes.referenceArguments.toSet()) else block
    }

    private fun List<BlockDefinition>.without(blocks: List<BlockDefinition>): List<BlockDefinition> {
        val start = (0..size - blocks.size).firstOrNull { subList(it, it + blocks.size) == blocks } ?: return this
        return (take(start) + drop(start + blocks.size)).without(blocks)
    }

    private fun copyOfFixture(version: Int): File {
        val fixture = File(fixtures, "v$version")
        assertTrue(fixture.isDirectory, "The fixture of format version $version is missing.")
        return testDirectory().also { fixture.copyRecursively(it, overwrite = true) }
    }

    private fun textsOf(directory: File) = directory.walkTopDown()
        .filter { it.isFile }
        .associate { it.relativeTo(directory).invariantSeparatorsPath to it.readText() }
}

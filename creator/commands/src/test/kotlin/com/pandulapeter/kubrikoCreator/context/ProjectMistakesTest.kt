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
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CarriedActor
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.EveryBlockTypes
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneSettingsCodeGenerator
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.RestoreType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.scopeOf
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateBlocks
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.foundation.englishWith
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProjectMistakesTest {

    /**
     * The project has no Scenes, resources, or custom Events, so Blocks of many kinds name what is missing.
     */
    @Test
    fun theCheckOfTheProjectSaysOfEachBlockWhatEditingItWould() = runTest {
        val context = commandContext(*EveryBlockTypes.all.toTypedArray())
        val expected = EveryBlockTypes.all.flatMap { type ->
            type.events.flatMapIndexed { eventIndex, event ->
                event.blocks.indices.mapNotNull { index ->
                    validateBlocks(event, listOf(index), context.scopeOf(type))?.let { "${type.name} events[$eventIndex].blocks[$index] ${it.reason.englishWith(it.arguments)}" }
                }
            }
        }
        assertTrue(expected.size > 3, "$expected")
        assertEquals(expected.sorted(), context.projectMistakes().filter { ".blocks[" in it.place }.map { "${it.path.substringAfterLast('/').removeSuffix(".json")}${it.place} ${it.reason}" }.sorted())
    }

    @OptIn(EditorMutation::class)
    @Test
    fun theVillageHasNoMistakes() = runTest {
        val context = commandContext(*VillageFixture.types.toTypedArray())
        listOf(VillageFixture.SCENE, VillageFixture.BARN).forEach { context.scenes.write(it, "[]") }
        context.blockTypes!!.replaceDefinitions(DefinitionKinds.CAST, put = listOf(VillageFixture.baker))
        context.blockTypes.replaceDefinitions(DefinitionKinds.CONVERSATIONS, put = listOf(VillageFixture.bread))
        assertEquals(emptyList(), context.projectMistakes())
    }

    @Test
    fun aParameterHidingAReceiversPropertyIsAMistake() = runTest {
        val bat = ActorTypeDefinition(name = "Bat", properties = listOf(PropertyDefinition.Number("hp")), events = listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit")))
        val mistake = mistakesWith(bat, customEvent = CustomEventDefinition("Hit", parameters = listOf(PropertyDefinition.Number("hp")))).single()
        assertEquals(CommandProblem.PARAMETER_IS_PROPERTY to ".kubriko/actors/Bat.json events[0]", mistake.problem to mistake.path + mistake.place)
    }

    @Test
    fun aParameterNoCustomEventCanHaveIsAMistakeOfItsFile() = runTest {
        val mistakes = mistakesWith(customEvent = CustomEventDefinition("Spawn", parameters = listOf(PropertyDefinition.ActorType("spawned", "Ghost"))))
        assertEquals(listOf(LookupProblem.ACTOR_TYPE_MISSING to ".kubriko/events/Spawn.json parameters"), mistakes.map { it.problem to it.path + it.place })
    }

    @Test
    fun twoStatesOfAFamilyDifferingInCapitalsAreAMistakeSaidOnce() = runTest {
        val types = listOf(
            ActorTypeDefinition(name = "Animal", states = listOf("idle", "fleeing")),
            ActorTypeDefinition(name = "Cat", parent = "Animal", states = listOf("idle", "fLeeing")),
            ActorTypeDefinition(name = "Dog", parent = "Animal"),
        )
        val mistake = commandContext(*types.toTypedArray()).projectMistakes().single()
        assertEquals(CommandProblem.STATE_SPELLED_TWICE to ".kubriko/actors/Cat.json", mistake.problem to mistake.path)
    }

    @Test
    fun aStateNoTypeCouldHaveAndWhatNoStateCouldCarryAreMistakes() = runTest {
        val guard = ActorTypeDefinition(
            name = "Guard",
            states = listOf("idle", "Chasing", "idle"),
            carriedActors = listOf(CarriedActor(state = "chasing", actorType = "Guard"), CarriedActor(state = "Chasing", actorType = "Ghost"), CarriedActor(state = "Chasing", name = "The other", actorType = "Guard")),
        )
        assertEquals(
            listOf(
                " states[1]" to NameProblem.STATE_FIRST_CHARACTER,
                " states[2]" to NameProblem.STATE_TAKEN,
                " carriedActors[0]" to LookupProblem.STATE_UNKNOWN_SIMILAR,
                " carriedActors[1]" to LookupProblem.ACTOR_TYPE_MISSING,
                " carriedActors[2]" to NameProblem.CARRIED_ACTOR_FIRST_CHARACTER,
            ),
            commandContext(guard).projectMistakes().map { it.place to it.problem },
        )
    }

    @Test
    fun aMistakeThatIsThereAlreadyStopsNoNewTypeButOneOfItsOwnDoesUnlessItIsPutBack() = runTest {
        val context = commandContext(ActorTypeDefinition(name = "Animal", states = listOf("fleeing", "fLeeing")), ActorTypeDefinition(name = "Wall", width = -1f))
        assertNull(CreateActorType.validate(context, ActorTypeDefinition(name = "Cat", parent = "Animal", states = listOf("idle"))))
        val dog = ActorTypeDefinition(name = "Dog", parent = "Animal", states = listOf("Fleeing2"))
        assertEquals(NameProblem.STATE_FIRST_CHARACTER, CreateActorType.validate(context, dog)?.reason)
        assertNull(RestoreType.validate(context, RestoreType.Input(dog, wasNameTakenElsewhere = false)))
    }

    @OptIn(EditorMutation::class)
    @Test
    fun aSceneIsHeldToWhatPlacingAnActorAndSettingItsSizeWouldBe() = runTest {
        val context = commandContext(ActorTypeDefinition(name = "Thing", isOnlyParent = true), ActorTypeDefinition(name = "Wall"))
        context.scenes.write(
            "main",
            listOf(
                SceneActorEntry(SceneSettingsCodeGenerator.SETTINGS_NAME, """{"body":{"size":{"width":0,"height":900}}}""", "settings"),
                SceneActorEntry("Wall", "{}", "a wall"),
                SceneActorEntry("Thing", "{}", "a1"),
                SceneActorEntry("Thing", "{}", "a2"),
                SceneActorEntry("Wall", "{}", "a3"),
            ),
        )
        assertEquals(
            listOf(" [0]" to CommandProblem.SIZE_INVALID, " [1]" to CommandProblem.ACTOR_ID_INVALID, " [2]" to CommandProblem.ACTOR_TYPE_ONLY_PARENT),
            context.projectMistakes().map { it.place to it.problem },
        )
    }

    /**
     * The audio files are asked for once the project is taken and before a rule looks at it, which stands in for a change made
     * while the rules run on another thread.
     */
    @OptIn(EditorMutation::class)
    @Test
    fun aChangeMadeWhileTheProjectIsCheckedIsLeftOutWhole() = runTest {
        val blockTypes = blockTypesController(ActorTypeDefinition(name = "Animal"), ActorTypeDefinition(name = "Cat", parent = "Animal")).apply { reload() }
        var isChecking = false
        val context = commandContext(
            blockTypes = blockTypes,
            scannedAudioFiles = {
                if (isChecking) blockTypes.delete("Animal")
                null
            },
            rescan = { isChecking = true },
        )
        assertEquals(emptyList(), context.projectMistakes())
        assertEquals(listOf("Cat"), blockTypes.model.value.types.map { it.name })
        assertEquals(listOf(LookupProblem.ACTOR_TYPE_MISSING), context.projectMistakes().map { it.problem })
    }

    /**
     * What the types name is gone by the time the rules run, which the dispatcher they run on takes care of.
     */
    @OptIn(EditorMutation::class)
    @Test
    fun whatTheTypesNameIsLookedUpBeforeTheRulesRun() = runTest {
        val root = testDirectory()
        fun resource(group: ResourceGroup, path: String) = "src/commonMain/composeResources/$path".let { group to listOf(ProjectResource(group, File(root, it), it)) }
        val resources = mutableMapOf(resource(ResourceGroup.SPRITES, "drawable/ball.png"), resource(ResourceGroup.FONTS, "font/pixel.ttf"))
        var audioFiles = AudioFiles(sounds = listOf("files/sounds/beep.wav"))
        lateinit var context: CommandContext
        val rulesDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                takeEverythingAway()
                block.run()
            }

            private fun takeEverythingAway() {
                resources.clear()
                audioFiles = AudioFiles()
                context.scenes.delete("main")
            }
        }
        context = commandContext(
            ActorTypeDefinition(name = "Ball", sprite = "drawable/ball.png", properties = listOf(PropertyDefinition.Sound("beep", "files/sounds/beep.wav"))),
            ManagerTypeDefinition(
                name = "Hud",
                texts = listOf(ScreenTextDefinition("Score", fontFile = "font/pixel.ttf")),
                events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.GoToScene("main")))),
            ),
            rootDirectory = root,
            resources = resources,
            scannedAudioFiles = { audioFiles },
            ioDispatcher = rulesDispatcher,
        )
        context.scenes.write("main", emptyList())
        assertEquals(emptyList(), context.projectMistakes())
        assertEquals(4, context.projectMistakes().size, "The next check finds everything gone.")
    }

    private suspend fun TestScope.mistakesWith(vararg types: BlockTypeDefinition, customEvent: CustomEventDefinition): List<ProjectMistake> {
        val repository = FakeBlockTypeRepository(types.toList()).apply { storedCustomEvents[customEvent.name] = customEvent }
        return commandContext(blockTypes = blockTypesController(repository = repository).apply { reload() }).projectMistakes()
    }

    @Test
    fun aBeatOfTwoStorylinesIsAMistakeOfBoth() = runTest {
        fun storyline(name: String) = ManagerTypeDefinition(name, events = listOf(EventDefinition(EventType.BEAT, name = "Opening")))
        val mistakes = commandContext(storyline("Story"), storyline("SideStory")).projectMistakes()
        assertEquals(setOf("Story", "SideStory"), mistakes.filter { it.problem == NameProblem.BEAT_TAKEN }.map { it.path.substringAfterLast('/').removeSuffix(".json") }.toSet())
    }
}

/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.FollowKotlinWords
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetAppearance
import com.pandulapeter.kubrikoCreator.commands.managerTypes.CreateManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.EditText
import com.pandulapeter.kubrikoCreator.commands.managerTypes.SetKotlinUi
import com.pandulapeter.kubrikoCreator.commands.project.SetDescription
import com.pandulapeter.kubrikoCreator.commands.scenes.ActorValueChanges
import com.pandulapeter.kubrikoCreator.commands.scenes.MoveActor
import com.pandulapeter.kubrikoCreator.commands.scenes.MoveActorOrder
import com.pandulapeter.kubrikoCreator.commands.scenes.PlaceActors
import com.pandulapeter.kubrikoCreator.commands.scenes.RemoveActors
import com.pandulapeter.kubrikoCreator.commands.scenes.SetActorsValues
import com.pandulapeter.kubrikoCreator.commands.scenes.SetSceneSettings
import com.pandulapeter.kubrikoCreator.commands.screenplay.EditDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.EditPage
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDescriptions
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * What an undo has to leave exactly as it was besides what the change was about: the folders, and the layout of a Scene that
 * someone else wrote.
 */
@OptIn(EditorMutation::class, ExperimentalCoroutinesApi::class)
class UndoingToTheByteTest {

    private suspend fun CommandExecutor.make(invocation: Invocation<*>) = assertIs<CommandOutcome.Success>(execute(invocation), invocation.commandName)

    private suspend fun CommandExecutor.stepBack() = assertIs<CommandOutcome.Success>(step(isUndo = true))

    private suspend fun CommandExecutor.stepForward() = assertIs<CommandOutcome.Success>(step(isUndo = false))

    @Test
    fun aTypesNewFoldersGoWithIt() = runTest {
        val root = testDirectory()
        File(root, BlockTypeStore.SETTINGS_FILE).apply { parentFile.mkdirs() }.writeText("""{ "packageName": "com.example" }""")
        val context = commandContext(blockTypes = blockTypesController(repository = checkNotNull(BlockTypeStore.open(root))), rootDirectory = root)
        val executor = CommandExecutor(context, testScope())
        suspend fun folders() = context.blockTypes!!.awaitWrites().let { listOf("actors", "managers").map { File(root, ".kubriko/$it/wild/tame").isDirectory to File(root, ".kubriko/$it/wild").isDirectory } }
        val before = folders()
        executor.make(Invocation(CreateActorType, ActorTypeDefinition("Ant", folder = "wild/tame")))
        executor.make(Invocation(CreateManagerType, ManagerTypeDefinition("Rules", folder = "wild")))
        val after = folders()
        assertNotEquals(before, after)
        repeat(2) { executor.stepBack() }
        assertEquals(before, folders())
        repeat(2) { executor.stepForward() }
        assertEquals(after, folders())
        repeat(2) { executor.stepBack() }
        assertEquals(before, folders())
    }

    private fun TestScope.brickContext(text: String) = commandContext(ActorTypeDefinition("Brick")).apply { scenes.write("main", text) }

    @Test
    fun aSceneLaidOutByHandComesBackAsItWas() = runTest {
        listOf(HAND_WRITTEN, HAND_WRITTEN.replace("\n", "\r\n"), WITHOUT_IDS).forEach { text ->
            val first = SceneDocument.parse(text).first().id
            listOf(
                Invocation(PlaceActors, PlaceActors.Input("main", listOf(PlaceActors.Placement("Brick", 1f, 2f)))),
                Invocation(RemoveActors, RemoveActors.Input("main", listOf(first))),
                Invocation(SetActorsValues, SetActorsValues.Input("main", listOf(ActorValueChanges(first, x = 7f)))),
                Invocation(MoveActor, MoveActor.Input("main", first, 7f, 8f)),
                Invocation(MoveActorOrder, MoveActorOrder.Input("main", first, 1)),
                Invocation(SetSceneSettings, SetSceneSettings.Input("main", width = 300f)),
            ).forEach { invocation ->
                val context = brickContext(text)
                val executor = CommandExecutor(context, testScope())
                executor.make(invocation)
                val after = context.scenes.read("main")
                assertNotEquals(text, after)
                repeat(2) {
                    executor.stepBack()
                    assertEquals(text, context.scenes.read("main"), "Undoing ${invocation.commandName}")
                    executor.stepForward()
                    assertEquals(after, context.scenes.read("main"), "Redoing ${invocation.commandName}")
                }
            }
        }
    }

    @Test
    fun windowsLineBreaksComeBackWithTheLastActor() = runTest {
        val text = SceneDocument.format(listOf(SceneActorEntry("Brick", "{}", "a"))).replace("\n", "\r\n")
        val context = brickContext(text)
        val executor = CommandExecutor(context, testScope())
        executor.make(Invocation(RemoveActors, RemoveActors.Input("main", listOf("a"))))
        executor.stepBack()
        assertEquals(text, context.scenes.read("main"))
    }

    @Test
    fun twoActorsDraggedInASceneWrittenByHandGoBackOneAfterTheOther() = runTest {
        val context = brickContext(TWO_WITH_STATES_BY_HAND)
        val executor = CommandExecutor(context, testScope())
        val texts = arrayListOf(context.scenes.read("main"))
        listOf("a", "b").forEach { actor ->
            executor.make(Invocation(MoveActor, MoveActor.Input("main", actor, 7f, 8f)))
            texts += context.scenes.read("main")
        }
        repeat(2) {
            listOf(1, 0).forEach { step ->
                executor.stepBack()
                assertEquals(texts[step], context.scenes.read("main"))
            }
            listOf(1, 2).forEach { step ->
                executor.stepForward()
                assertEquals(texts[step], context.scenes.read("main"))
            }
        }
    }

    @Test
    fun aSceneDescriptionsFileWrittenByHandComesBackAsItWas() = runTest {
        val text = "{\"descriptions\":{ \"other\": \"The cave.\",\r\n \"main\" : \"\" }, \"note\": 1}\n"
        val root = testDirectory()
        val file = File(root, SceneDescriptions.FILE).apply { parentFile.mkdirs() }.apply { writeText(text) }
        val context = commandContext(rootDirectory = root).apply { listOf("main", "other").forEach { scenes.write(it, "[]") } }
        val executor = CommandExecutor(context, testScope())
        val texts = arrayListOf(text)
        listOf("other" to "The dark cave.", "main" to "The start.", "main" to "The first level.").forEach { (scene, description) ->
            executor.make(Invocation(SetDescription, SetDescription.Input(scene = scene, description = description)))
            texts += file.readText()
        }
        repeat(2) {
            listOf(2, 1, 0).forEach { step ->
                executor.stepBack()
                assertEquals(texts[step], file.readText())
            }
            listOf(1, 2, 3).forEach { step ->
                executor.stepForward()
                assertEquals(texts[step], file.readText())
            }
        }
    }

    @Test
    fun pagesAndDocumentsMixingLineBreaksKeepThem() = runTest {
        val root = testDirectory()
        val files = listOf("screenplay/hero.md", "docs/hero.md").map { File(root, it) }
        files.forEach { it.apply { parentFile.mkdirs() }.writeText(MIXED_LINE_BREAKS) }
        val context = commandContext(rootDirectory = root, documents = listOf("docs/hero.md")).apply { screenplay.refresh() }
        val executor = CommandExecutor(context, testScope())
        val edited = MIXED_LINE_BREAKS.replace("Two.", "Second.")
        listOf(
            edited.replace("\r\n", "\n") to edited,
            "# Hero\n\nOne.\nFour.\n" to "# Hero\r\n\nOne.\nFour.\n",
            "# Hero\n\nOne.\nNew.\nTwo.\nThree.\nFour.\n" to "# Hero\r\n\nOne.\nNew.\nTwo.\r\nThree.\r\nFour.\n",
            "" to "",
        ).forEach { (typed, written) ->
            listOf(Invocation(EditPage, EditPage.Input("hero", typed)), Invocation(EditDocument, EditDocument.Input("docs/hero.md", typed))).zip(files).forEach { (invocation, file) ->
                executor.make(invocation)
                assertEquals(written, file.readText(), invocation.commandName)
                repeat(2) {
                    executor.stepBack()
                    assertEquals(MIXED_LINE_BREAKS, file.readText(), "Undoing ${invocation.commandName}")
                    executor.stepForward()
                    assertEquals(written, file.readText(), "Redoing ${invocation.commandName}")
                }
                executor.stepBack()
            }
        }
    }

    @Test
    fun whatATypeWrittenByHandLeavesEmptyComesBackEmpty() = runTest {
        val brick = ActorTypeDefinition("Brick", description = "", sprite = "")
        val game = ManagerTypeDefinition("Game", kotlinUi = "")
        listOf(
            Invocation(SetDescription, SetDescription.Input("Brick", description = "Red.")),
            Invocation(SetAppearance, SetAppearance.Input("Brick", tintsSprite = true)),
            Invocation(SetKotlinUi, SetKotlinUi.Input("Game", "Text(\"Hi\")")),
        ).forEach { invocation ->
            val context = commandContext(brick, game)
            val executor = CommandExecutor(context, testScope())
            executor.make(invocation)
            executor.stepBack()
            assertEquals(listOf(brick, game), context.blockTypes?.types?.value, "Undoing ${invocation.commandName}")
        }
    }

    @Test
    fun everyStepBeforeAFunctionWasRenamedCanBeUndone() = runTest {
        val sing = KotlinWord("game.sing", null, "Words.kt", emptyList(), "Sing")
        fun events(word: String) = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.CallBlock(word), BlockDefinition.Log("a"))))
        val ball = ActorTypeDefinition("Ball", properties = listOf(PropertyDefinition.Number("speed")), events = events(sing.qualifiedName))
        val game = ManagerTypeDefinition("Game", texts = listOf(ScreenTextDefinition("Hi")), events = events(sing.qualifiedName))
        listOf(true, false).forEach { isFollowedAfterEach ->
            val repository = FakeBlockTypeRepository(listOf(ball, game)).apply { words = listOf(sing) }
            val blockTypes = blockTypesController(repository = repository)
            blockTypes.reload()
            val executor = CommandExecutor(commandContext(blockTypes = blockTypes), testScope())
            val invocations = listOf(
                Invocation(SetDescription, SetDescription.Input("Ball", description = "Round.")),
                Invocation(EditProperty, EditProperty.Input("Ball", "speed", PropertyDefinition.Number("speed", 3f))),
                Invocation(EditBlock, EditBlock.Input("Ball", 0, 1, BlockDefinition.Log("b"))),
                Invocation(SetAppearance, SetAppearance.Input("Ball", width = 7f)),
                Invocation(SetKotlinUi, SetKotlinUi.Input("Game", "Text(\"Hi\")")),
                Invocation(EditText, EditText.Input("Game", 0, ScreenTextDefinition("Hello"))),
                Invocation(RenameActorType, RenameActorType.Input("Ball", "Puck")),
                Invocation(AddProperty, AddProperty.Input("Puck", PropertyDefinition.Number("size"))),
                Invocation(RenameActorType, RenameActorType.Input("Puck", "Disc")),
            )
            invocations.forEach { executor.make(it) }
            blockTypes.awaitWrites()
            repository.words = listOf(sing.copy(qualifiedName = "game.hum"))
            blockTypes.reload()
            executor.make(Invocation(FollowKotlinWords, NoInput))
            val made = blockTypes.types.value
            suspend fun stepAll(isUndo: Boolean) {
                repeat(invocations.size) {
                    assertIs<CommandOutcome.Success>(executor.step(isUndo))
                    if (isFollowedAfterEach) executor.make(Invocation(FollowKotlinWords, NoInput))
                }
                executor.make(Invocation(FollowKotlinWords, NoInput))
            }
            stepAll(isUndo = true)
            assertEquals(listOf(ball.copy(events = events("game.hum")), game.copy(events = events("game.hum"))), blockTypes.types.value)
            stepAll(isUndo = false)
            assertEquals(made, blockTypes.types.value)
            stepAll(isUndo = true)
            assertEquals(listOf(ball.copy(events = events("game.hum")), game.copy(events = events("game.hum"))), blockTypes.types.value)
        }
    }

    @Test
    fun whatIsTypedIntoASceneLaidOutByHandIsStillOneStep() = runTest {
        val context = brickContext(HAND_WRITTEN)
        val executor = CommandExecutor(context, testScope())
        listOf(7f, 78f, 789f).forEach { executor.make(Invocation(SetActorsValues, SetActorsValues.Input("main", listOf(ActorValueChanges("a", x = it)), isTyped = true))) }
        val after = context.scenes.read("main")
        assertEquals(1, executor.history.value.undoable.size)
        executor.stepBack()
        assertEquals(HAND_WRITTEN, context.scenes.read("main"))
        executor.stepForward()
        assertEquals(after, context.scenes.read("main"))
    }

    @Test
    fun undoingARemovalStillSaysWhatItBroughtBack() = runTest {
        val executor = CommandExecutor(brickContext(HAND_WRITTEN), testScope())
        val broughtBack = ArrayList<ActorsBroughtBack>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { executor.broughtBack.collect(broughtBack::add) }
        executor.make(Invocation(RemoveActors, RemoveActors.Input("main", listOf("b"))))
        executor.undo()
        assertEquals(listOf("b"), broughtBack.single().actors.map { it.id })
    }

    @Test
    fun onlyASceneLaidOutByHandIsKeptWhole() = runTest {
        val actors = List(200) { SceneActorEntry("Brick", """{"body":{"position":{"x":$it.0,"y":2.0}}}""", "brick$it") }
        val text = SceneDocument.format(actors)
        suspend fun isKeptWhole(written: String): Boolean {
            val executor = CommandExecutor(brickContext(written), testScope())
            executor.make(Invocation(RemoveActors, RemoveActors.Input("main", listOf("brick3"))))
            return executor.history.value.undoable.single().retainedBytes > written.length
        }
        assertFalse(isKeptWhole(text))
        assertFalse(isKeptWhole(text.replace("\n", "\r\n")))
        assertTrue(isKeptWhole(text.replace(",\n", ", \n")))
    }

    private companion object {
        const val HAND_WRITTEN = "[ {\"typeId\": \"Brick\", \"id\": \"a\",\n   \"state\": \"{ \\\"body\\\": {\\\"position\\\":{\\\"x\\\":1,\\\"y\\\":2.50}} }\"} ,\n\n {\"typeId\":\"Brick\",\"state\":\"{\\\"body\\\":{}}\",\"id\":\"b\"}]"
        const val MIXED_LINE_BREAKS = "# Hero\r\n\nOne.\nTwo.\r\nThree.\r\nFour.\n"
        const val TWO_WITH_STATES_BY_HAND =
            "[\n{\"typeId\":\"Brick\",\"state\":\"{\\\"body\\\":{\\\"position\\\":{\\\"x\\\":1,\\\"y\\\":2.50}}}\",\"id\":\"a\"},\n{\"typeId\":\"Brick\",\"state\":\"{ \\\"body\\\":{\\\"position\\\":{\\\"x\\\":1,\\\"y\\\":2.50,\\\"z\\\":3}}}\",\"id\":\"b\"}\n]\n"
        const val WITHOUT_IDS = "[\n{\"typeId\":\"Brick\",\"state\":\"{\\\"body\\\":{\\\"position\\\":{\\\"x\\\":1.0,\\\"y\\\":2.0}}}\"},\n{\"typeId\":\"Brick\",\"state\":\"{}\"}\n]\n"
    }
}

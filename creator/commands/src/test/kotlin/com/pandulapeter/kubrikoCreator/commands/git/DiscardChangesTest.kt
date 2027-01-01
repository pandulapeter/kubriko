/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.git

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.ReplaceTypes
import com.pandulapeter.kubrikoCreator.commands.RestoreType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.folders.CreateFolder
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.gitController
import com.pandulapeter.kubrikoCreator.commands.resources.CreateSprite
import com.pandulapeter.kubrikoCreator.commands.scenes.CreateScene
import com.pandulapeter.kubrikoCreator.commands.scenes.PlaceActors
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreateDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreatePage
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.git.ChangeKind
import com.pandulapeter.kubrikoCreator.git.FileChange
import com.pandulapeter.kubrikoCreator.git.RepositoryStatus
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.FakeGitRepository
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class DiscardChangesTest {
    private val ball = ActorTypeDefinition("Ball")
    private val wall = ActorTypeDefinition("Wall")
    private val brick = ActorTypeDefinition("Brick")

    private fun TestScope.executor(vararg changedPaths: String, types: List<ActorTypeDefinition> = emptyList(), rootDirectory: File = testDirectory()): CommandExecutor {
        val repository = FakeGitRepository(RepositoryStatus("main", changedPaths.map { FileChange(it, ChangeKind.MODIFIED) }))
        val context = commandContext(git = gitController(repository), blockTypes = blockTypesController(repository = FakeBlockTypeRepository(types)), rootDirectory = rootDirectory)
        return CommandExecutor(context, testScope())
    }

    private suspend fun CommandExecutor.make(vararg invocations: Invocation<*>) = invocations.forEach { assertIs<CommandOutcome.Success>(execute(it)) }

    private suspend fun CommandExecutor.discard(vararg paths: String) = assertIs<CommandOutcome.Success>(execute(Invocation(DiscardChanges, DiscardChanges.Input(paths.toList()))))

    private fun CommandExecutor.undoable() = history.value.undoable.map { it.reapply.copy(isRestoring = false) }

    private fun create(type: ActorTypeDefinition) = Invocation(CreateActorType, type)

    @Test
    fun discardingAFileKeepsTheStepsOfOtherFiles() = runTest {
        val executor = executor(".kubriko/actors/Wall.json")
        executor.make(create(ball), create(wall), create(brick))
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
        executor.discard(".kubriko/actors/Wall.json")
        assertEquals(listOf(create(ball)), executor.undoable())
        assertEquals(listOf<Invocation<*>>(Invocation(RestoreType, RestoreType.Input(brick, wasNameTakenElsewhere = false))), executor.history.value.redoable.map { it.reapply.copy(isRestoring = false) })
    }

    @Test
    fun stepsSharingADroppedStepsTargetsAreDroppedToo() = runTest {
        val executor = executor(".kubriko/actors/Wall.json")
        executor.make(create(brick), create(ball), create(wall), Invocation(ReplaceTypes, ReplaceTypes.Input(listOf(ball.copy(width = 5f), wall.copy(width = 5f)))))
        executor.discard(".kubriko/actors/Wall.json")
        assertEquals(listOf(create(brick)), executor.undoable())
    }

    @OptIn(EditorMutation::class)
    @Test
    fun aStepNamingAnEventOfTheDiscardedTypeIsDropped() = runTest {
        val root = testDirectory()
        val scenePath = commandContext(rootDirectory = root).scenes.fileOf("main").relativeTo(root).invariantSeparatorsPath
        val executor = executor(".kubriko/actors/Wall.json", scenePath, "docs/combat.md", types = listOf(ball, wall), rootDirectory = root)
        executor.context.scenes.write("main", SceneDocument.format(emptyList()))
        val place = Invocation(PlaceActors, PlaceActors.Input("main", listOf(PlaceActors.Placement("Ball", 5f, 6f, "placed"))))
        val document = Invocation(CreateDocument, CreateDocument.Input("docs/combat.md", "# Combat"))
        executor.make(create(brick), Invocation(AddEvent, AddEvent.Input("Wall", EventType.EVERY_FRAME)), place, document)
        executor.discard(".kubriko/actors/Wall.json")
        assertEquals(listOf(create(brick), place, document), executor.undoable())
        executor.discard(scenePath)
        assertEquals(listOf(create(brick), document), executor.undoable())
        executor.discard("docs/combat.md")
        assertEquals(listOf(create(brick)), executor.undoable())
    }

    @Test
    fun discardingAPageKeepsTheStepsOfSpritesAndFoldersAndASpriteThoseOfPages() = runTest {
        val spriteFile = "src/commonMain/composeResources/drawable/ship.png"
        val executor = executor("screenplay/hero.md", spriteFile)
        val page = Invocation(CreatePage, CreatePage.Input("hero", "# Hero\n"))
        val sprite = Invocation(CreateSprite, CreateSprite.Input("drawable/ship.png"))
        val folder = Invocation(CreateFolder, CreateFolder.Input(FolderGroup.ACTOR_TYPES, "enemies"))
        executor.make(page, sprite, folder)
        executor.discard("screenplay/hero.md")
        assertEquals(listOf(sprite, folder), executor.undoable())
        executor.make(Invocation(CreatePage, CreatePage.Input("villain", "# Villain\n")))
        executor.discard(spriteFile)
        assertEquals(listOf("create_folder", "create_page"), executor.history.value.undoable.map { it.commandName })
    }

    @Test
    fun aDiscardedDefinitionIsTakenBeforeTheCommandReturns() = runTest {
        val types = FakeBlockTypeRepository(listOf(wall.copy(width = 5f)))
        val repository = FakeGitRepository(RepositoryStatus("main", listOf(FileChange(".kubriko/actors/Wall.json", ChangeKind.MODIFIED))))
        // A disk that takes its time, so that a reload only started by then isn't done.
        val blockTypes = blockTypesController(repository = types, ioDispatcher = StandardTestDispatcher(testScheduler))
        val executor = CommandExecutor(commandContext(git = gitController(repository), blockTypes = blockTypes), testScope())
        blockTypes.awaitLoaded()
        blockTypes.awaitWrites()
        types.stored["Wall"] = wall
        executor.discard(".kubriko/actors/Wall.json")
        assertEquals(listOf(wall), blockTypes.types.value)
    }

    @Test
    fun discardingGeneratedCodeAloneHasItGeneratedAgain() = runTest {
        val generatedFile = "src/commonMain/kotlin/com/example/game/generated/GeneratedActorTypes.kt"
        val types = FakeBlockTypeRepository(listOf(ball), codeLocation = GeneratedCodeLocation(sourceDirectory = "src/commonMain/kotlin", packageName = "com.example.game"))
        val repository = FakeGitRepository(RepositoryStatus("main", listOf(FileChange(generatedFile, ChangeKind.MODIFIED), FileChange("README.md", ChangeKind.MODIFIED))))
        val executor = CommandExecutor(commandContext(git = gitController(repository), blockTypes = blockTypesController(repository = types)), testScope())
        executor.context.blockTypes!!.awaitWrites()
        val before = types.regeneratedNames.size
        executor.discard("README.md")
        executor.context.blockTypes!!.awaitWrites()
        assertEquals(before, types.regeneratedNames.size)
        executor.discard(generatedFile)
        executor.context.blockTypes!!.awaitWrites()
        assertEquals(before + 1, types.regeneratedNames.size)
    }

    @Test
    fun aSceneMadeWithItsFolderIsStillUndoneOnceAnotherFileIsDiscarded() = runTest {
        val executor = executor(".kubriko/actors/Wall.json")
        val scene = Invocation(CreateScene, CreateScene.Input("levels/first"))
        executor.make(scene)
        executor.discard(".kubriko/actors/Wall.json")
        assertEquals(listOf(scene), executor.undoable())
    }
}

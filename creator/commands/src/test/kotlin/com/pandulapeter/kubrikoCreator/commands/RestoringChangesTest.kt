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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetAppearance
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetEventOtherActorType
import com.pandulapeter.kubrikoCreator.commands.customEvents.CreateCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.DeleteCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.RenameCustomEvent
import com.pandulapeter.kubrikoCreator.commands.managerTypes.CreateManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.DeleteManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType
import com.pandulapeter.kubrikoCreator.commands.scenes.DeleteScene
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.HandWrittenActorTypes
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.putCustomEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * Undo and redo restore what was there, which may refer to things deleted since: valid to keep, though not to create.
 */
@OptIn(ExperimentalCoroutinesApi::class, EditorMutation::class)
class RestoringChangesTest {
    private val bat = ActorTypeDefinition(name = "Bat")
    private val player = ActorTypeDefinition(
        name = "Player",
        events = listOf(
            EventDefinition(EventType.COLLISION, otherActorType = "Bat", blocks = listOf(BlockDefinition.RemoveOther)),
            EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.GoToScene("level2"))),
        ),
    )

    private fun TestScope.executor(context: CommandContext) = CommandExecutor(context = context, scope = testScope())

    private fun CommandContext.names() = blockTypes!!.types.value.map { it.name }

    private suspend fun CommandExecutor.assertSuccess(invocation: Invocation<*>) = assertIs<CommandOutcome.Success>(execute(invocation))

    private suspend fun CommandExecutor.assertStepped(isUndo: Boolean) = assertIs<CommandOutcome.Success>(step(isUndo))

    @Test
    fun aTypeReferringToADeletedTypeComesBackWithItsReferences() = runTest {
        val context = commandContext(bat, player)
        val executor = executor(context)
        executor.assertSuccess(Invocation(DeleteActorType, DeleteActorType.Input("Bat")))
        executor.assertSuccess(Invocation(DeleteActorType, DeleteActorType.Input("Player")))
        executor.assertStepped(isUndo = true)
        assertEquals(player.copy(events = player.events.filter { it.otherActorType != "Bat" }), context.blockTypes!!["Player"])
        executor.assertStepped(isUndo = true)
        assertEquals(listOf("Bat", "Player"), context.names())
        assertEquals(player, context.blockTypes!!["Player"])
        executor.assertStepped(isUndo = false)
        executor.assertStepped(isUndo = false)
        assertEquals(emptyList(), context.names())
    }

    @Test
    fun aManagerTypeReferringToADeletedSceneComesBack() = runTest {
        val score = ManagerTypeDefinition(name = "Score", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.GoToScene("level2")))))
        val context = commandContext(score)
        val executor = executor(context)
        executor.assertSuccess(Invocation(DeleteManagerType, DeleteManagerType.Input("Score")))
        executor.assertStepped(isUndo = true)
        assertEquals(score, context.blockTypes!!["Score"])
    }

    @Test
    fun eventsAndBlocksReferringToDeletedThingsComeBack() = runTest {
        val context = commandContext(player)
        val executor = executor(context)
        executor.assertSuccess(Invocation(RemoveEvent, RemoveEvent.Input("Player", 0)))
        executor.assertSuccess(Invocation(RemoveBlock, RemoveBlock.Input("Player", 0, 0)))
        executor.assertStepped(isUndo = true)
        executor.assertStepped(isUndo = true)
        assertEquals(player, context.blockTypes!!["Player"])
        executor.assertSuccess(Invocation(EditBlock, EditBlock.Input("Player", 1, 0, BlockDefinition.RestartScene)))
        executor.assertSuccess(Invocation(SetEventOtherActorType, SetEventOtherActorType.Input("Player", 0, null)))
        executor.assertStepped(isUndo = true)
        executor.assertStepped(isUndo = true)
        assertEquals(player, context.blockTypes["Player"])
    }

    @Test
    fun aNewChangeStillNeedsWhatItRefersToToExist() = runTest {
        val context = commandContext(ActorTypeDefinition(name = "Player", events = listOf(EventDefinition(EventType.EVERY_FRAME))))
        val executor = executor(context)
        val rejected = assertIs<CommandOutcome.Rejected>(executor.execute(Invocation(AddBlock, AddBlock.Input("Player", 0, BlockDefinition.AddActor(ActorTypeValue.Fixed("Bat"), NumberValue.Fixed(0f), NumberValue.Fixed(0f))))))
        assertEquals(LookupProblem.ACTOR_TYPE_MISSING, rejected.rejection.reason)
        assertEquals(LookupProblem.ACTOR_TYPE_MISSING, executor.validate(Invocation(CreateActorType, player.copy(name = "Enemy", events = listOf(player.events.first()))))?.reason)
    }

    @Test
    fun restoringATypeStillNeedsItsNameToBeFree() = runTest {
        val context = commandContext(bat)
        val executor = executor(context)
        executor.assertSuccess(Invocation(DeleteActorType, DeleteActorType.Input("Bat")))
        val restoring = executor.history.value.undoable.last().revert
        context.blockTypes!!.put(bat)
        assertEquals(NameProblem.TYPE_TAKEN, restoring.validate(context)?.reason)
    }

    @Test
    fun aSceneThatDoesNotParseComesBack() = runTest {
        val context = commandContext()
        val content = SceneDocument.format(listOf(SceneActorEntry("Ball", "not an object", "a")))
        context.scenes.write("main", content)
        val executor = executor(context)
        executor.assertSuccess(Invocation(DeleteScene, DeleteScene.Input("main")))
        executor.assertStepped(isUndo = true)
        assertEquals(content, context.scenes.read("main"))
    }

    @Test
    fun replacingAMissingSpriteOrStartingValueIsUndone() = runTest {
        val enemy = ActorTypeDefinition(
            name = "Enemy",
            sprite = "drawable/gone.png",
            properties = listOf(PropertyDefinition.Sound("cry", "files/sounds/gone.wav"), PropertyDefinition.Music("theme", "files/music/gone.mp3"), PropertyDefinition.ActorType("prey", "Gone")),
        )
        val context = commandContext(enemy, audioFiles = AudioFiles(), spriteFiles = SpriteFiles())
        val executor = executor(context)
        executor.assertSuccess(Invocation(SetAppearance, SetAppearance.Input("Enemy", sprite = "")))
        val cleared = listOf(PropertyDefinition.Sound("cry"), PropertyDefinition.Music("theme"), PropertyDefinition.ActorType("prey"))
        cleared.forEach { executor.assertSuccess(Invocation(EditProperty, EditProperty.Input("Enemy", it.name, it))) }
        repeat(4) { executor.assertStepped(isUndo = true) }
        assertEquals(enemy, context.blockTypes!!["Enemy"])
        repeat(4) { executor.assertStepped(isUndo = false) }
        assertEquals(ActorTypeDefinition(name = "Enemy", properties = cleared), context.blockTypes["Enemy"])
    }

    /**
     * A file's own name is its type's, so one written by hand may end in what names generated base classes, or be called
     * like a hand-written class.
     */
    @Test
    fun aTypeNamedOutsideCreatorGetsItsNameBack() = runTest {
        val handWritten = object : HandWrittenActorTypes {
            override val typeIds = setOf("Spawner")

            override fun newState(typeId: String, x: Float, y: Float): String? = null
        }
        val types = arrayOf<BlockTypeDefinition>(ActorTypeDefinition("EnemyBase"), ActorTypeDefinition("Spawner"), ManagerTypeDefinition("GameBase"))
        val creating = listOf(Invocation(CreateActorType, ActorTypeDefinition("WallBase")), Invocation(CreateManagerType, ManagerTypeDefinition("WallBase")))
        creating.forEach { assertEquals(Rejection(NameProblem.TYPE_BASE_SUFFIX), it.validate(commandContext(*types))) }
        listOf(
            Invocation(RenameActorType, RenameActorType.Input("EnemyBase", "Enemy")),
            Invocation(DeleteActorType, DeleteActorType.Input("EnemyBase")),
            Invocation(RenameActorType, RenameActorType.Input("Spawner", "Nest")),
            Invocation(DeleteActorType, DeleteActorType.Input("Spawner")),
            Invocation(RenameManagerType, RenameManagerType.Input("GameBase", "Game")),
            Invocation(DeleteManagerType, DeleteManagerType.Input("GameBase")),
        ).forEach { invocation ->
            val context = commandContext(*types, handWrittenActorTypes = handWritten)
            context.assertRoundTrip<Any?>(invocation) { context.names().sorted() }
        }
    }

    @Test
    fun aTypeDoesntGetItsNameBackOverAnother() = runTest {
        val context = commandContext(bat)
        val executor = executor(context)
        executor.assertSuccess(Invocation(RenameActorType, RenameActorType.Input("Bat", "Ghost")))
        val restoring = executor.history.value.undoable.last().revert
        context.blockTypes!!.put(ActorTypeDefinition("BAT"))
        assertEquals(Rejection(NameProblem.TYPE_TAKEN), restoring.validate(context))
    }

    @Test
    fun aTypeDoesntGetANameBackThatACustomEventTookSince() = runTest {
        listOf(
            Invocation(DeleteActorType, DeleteActorType.Input("Bat")) to "Bat",
            Invocation(RenameActorType, RenameActorType.Input("Bat", "Ghost")) to "Bat",
            Invocation(DeleteManagerType, DeleteManagerType.Input("Game")) to "Game",
            Invocation(RenameManagerType, RenameManagerType.Input("Game", "Rules")) to "Game",
        ).forEach { (invocation, name) ->
            val context = commandContext(bat, ManagerTypeDefinition("Game"))
            val executor = executor(context)
            executor.assertSuccess(invocation)
            context.blockTypes!!.putCustomEvent(CustomEventDefinition(name.uppercase()))
            val names = context.names()
            assertEquals(CommandOutcome.Rejected(Rejection(NameProblem.TYPE_TAKEN)), executor.step(isUndo = true))
            assertEquals(names, context.names())
            context.blockTypes.replaceDefinitions(DefinitionKinds.CUSTOM_EVENTS, put = emptyList(), delete = listOf(name.uppercase()))
            executor.assertStepped(isUndo = true)
            assertEquals(listOf("Bat", "Game"), context.names().sorted())
        }
    }

    @Test
    fun aCustomEventDoesntComeBackOverWhatTookItsNameSince() = runTest {
        val receiver = ActorTypeDefinition("Player", events = listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit")))
        val changes = listOf(Invocation(DeleteCustomEvent, DeleteCustomEvent.Input("Hit")), Invocation(RenameCustomEvent, RenameCustomEvent.Input("Hit", "Strike")))
        changes.forEach { change ->
            listOf(true, false).forEach { isTakenByType ->
                val context = commandContext(receiver)
                val blockTypes = context.blockTypes!!
                blockTypes.putCustomEvent(CustomEventDefinition("Hit"))
                val executor = executor(context)
                executor.assertSuccess(change)
                if (isTakenByType) blockTypes.put(ActorTypeDefinition("HIT")) else blockTypes.putCustomEvent(CustomEventDefinition("HIT"))
                val types = blockTypes.types.value
                val customEvents = blockTypes.customEvents.value
                assertEquals(CommandOutcome.Rejected(Rejection(NameProblem.CUSTOM_EVENT_TAKEN)), executor.step(isUndo = true))
                assertEquals(types.toSet(), blockTypes.types.value.toSet())
                assertEquals(customEvents, blockTypes.customEvents.value)
                if (isTakenByType) blockTypes.delete("HIT") else blockTypes.replaceDefinitions(DefinitionKinds.CUSTOM_EVENTS, put = emptyList(), delete = listOf("HIT"))
                executor.assertStepped(isUndo = true)
                assertEquals(listOf(CustomEventDefinition("Hit")), blockTypes.customEvents.value)
                assertEquals<List<BlockTypeDefinition>>(listOf(receiver), blockTypes.types.value)
            }
        }
    }

    @Test
    fun aCreatedCustomEventIsntMadeAgainOverATypeMadeSince() = runTest {
        val context = commandContext()
        val executor = executor(context)
        executor.assertSuccess(Invocation(CreateCustomEvent, CreateCustomEvent.Input("Bat")))
        executor.assertStepped(isUndo = true)
        context.blockTypes!!.put(bat)
        assertEquals(CommandOutcome.Rejected(Rejection(NameProblem.CUSTOM_EVENT_TAKEN)), executor.step(isUndo = false))
        assertEquals(emptyList(), context.blockTypes.customEvents.value)
    }

    /**
     * A class written since is known from its file before it is loaded, and once loaded even if its file doesn't say its type ID.
     */
    @Test
    fun aTypeDoesntGetANameBackThatAHandWrittenClassTookSince() = runTest {
        listOf(true, false).forEach { isLoaded ->
            var loadedTypeIds = emptySet<String>()
            val repository = FakeBlockTypeRepository(listOf(bat))
            val context = commandContext(
                blockTypes = blockTypesController(repository = repository),
                handWrittenActorTypes = object : HandWrittenActorTypes {
                    override val typeIds get() = loadedTypeIds

                    override fun newState(typeId: String, x: Float, y: Float): String? = null
                },
            )
            val executor = executor(context)
            executor.assertSuccess(Invocation(DeleteActorType, DeleteActorType.Input("Bat")))
            suspend fun setTaken(isTaken: Boolean) {
                val typeIds = setOf("Bat").filter { isTaken }
                if (isLoaded) loadedTypeIds = typeIds.toSet() else repository.handWrittenTypeIds = typeIds
                context.blockTypes!!.awaitWrites()
                context.reloadTypes()
            }
            setTaken(true)
            assertEquals(Rejection(NameProblem.TYPE_TAKEN), Invocation(CreateActorType, bat).validate(context))
            assertEquals(CommandOutcome.Rejected(Rejection(NameProblem.TYPE_TAKEN)), executor.step(isUndo = true))
            assertEquals(emptyList(), context.names())
            setTaken(false)
            executor.assertStepped(isUndo = true)
            assertEquals(listOf("Bat"), context.names())
        }
    }

    @Test
    fun aCreatedTypeIsntMadeAgainOverACustomEventMadeSince() = runTest {
        listOf(Invocation(CreateActorType, bat), Invocation(CreateManagerType, ManagerTypeDefinition("Bat"))).forEach { creating ->
            val context = commandContext()
            val executor = executor(context)
            executor.assertSuccess(creating)
            executor.assertStepped(isUndo = true)
            context.blockTypes!!.putCustomEvent(CustomEventDefinition("Bat"))
            assertEquals(CommandOutcome.Rejected(Rejection(NameProblem.TYPE_TAKEN)), executor.step(isUndo = false))
            assertEquals(emptyList(), context.names())
        }
    }
}

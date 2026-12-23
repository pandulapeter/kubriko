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
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.actors.routineNames
import com.pandulapeter.kubrikoCreator.actors.timerNames
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditParameter
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameCustomBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameRoutine
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameTimer
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.customEvents.EditCustomEventParameter
import com.pandulapeter.kubrikoCreator.commands.customEvents.RenameCustomEvent
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.folders.MoveToFolder
import com.pandulapeter.kubrikoCreator.commands.folders.RenameFolder
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType
import com.pandulapeter.kubrikoCreator.commands.scenes.RenameScene
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.putCustomEvent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Every rename refuses the name a thing already has in the same words, and a name differing from it only in capital
 * letters where that name is a folder's, and one made in memory shows at once.
 */
@OptIn(EditorMutation::class, ExperimentalCoroutinesApi::class)
class RenamingTest {
    private val bat = ActorTypeDefinition(
        name = "Bat",
        folder = "enemies",
        states = listOf("midAir"),
        properties = listOf(PropertyDefinition.Number("speed")),
        events = listOf(
            EventDefinition(EventType.CUSTOM_BLOCK, name = "dive", parameters = listOf(PropertyDefinition.Number("depth"))),
            EventDefinition(EventType.ROUTINE, routine = "patrolArea"),
            EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.StartTimer("spawnWave"))),
        ),
    )

    private fun TestScope.context(ioDispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(testScheduler)) = commandContext(bat, ManagerTypeDefinition(name = "Game"), ioDispatcher = ioDispatcher).also { context ->
        context.requireBlockTypes.putCustomEvent(CustomEventDefinition("Hit", parameters = listOf(PropertyDefinition.Number("damage"))))
        context.scenes.write("level", "[]")
    }

    private fun <I> CommandContext.rejection(command: WriteCommand<I>, input: I) = Invocation(command, input).validate(this)

    @Test
    fun renamingToTheSameNameIsRefusedTheSameWayEverywhere() = runTest {
        val context = context()
        assertEquals(Rejection(CommandProblem.NAME_UNCHANGED, "Bat"), context.rejection(RenameActorType, RenameActorType.Input("Bat", "Bat")))
        assertEquals(Rejection(CommandProblem.NAME_UNCHANGED, "Game"), context.rejection(RenameManagerType, RenameManagerType.Input("Game", "Game")))
        assertEquals(Rejection(CommandProblem.NAME_UNCHANGED, "midAir"), context.rejection(RenameState, RenameState.Input("Bat", "midAir", "midAir")))
        assertEquals(Rejection(CommandProblem.NAME_UNCHANGED, "spawnWave"), context.rejection(RenameTimer, RenameTimer.Input("Bat", "spawnWave", "spawnWave")))
        assertEquals(Rejection(CommandProblem.NAME_UNCHANGED, "patrolArea"), context.rejection(RenameRoutine, RenameRoutine.Input("Bat", "patrolArea", "patrolArea")))
        assertEquals(Rejection(CommandProblem.NAME_UNCHANGED, "dive"), context.rejection(RenameCustomBlock, RenameCustomBlock.Input("Bat", "dive", "dive")))
        assertEquals(Rejection(CommandProblem.NAME_UNCHANGED, "Hit"), context.rejection(RenameCustomEvent, RenameCustomEvent.Input("Hit", "Hit")))
        assertEquals(Rejection(CommandProblem.NAME_UNCHANGED, "level"), context.rejection(RenameScene, RenameScene.Input("level", "level")))
        assertEquals(Rejection(CommandProblem.NAME_UNCHANGED, "enemies"), context.rejection(RenameFolder, RenameFolder.Input(FolderGroup.ACTOR_TYPES, "enemies", "enemies")))
    }

    @Test
    fun aNameDifferingOnlyInCapitalLettersIsRefusedOnlyForAFolder() = runTest {
        val context = context()
        assertNull(context.rejection(RenameActorType, RenameActorType.Input("Bat", "BAT")))
        assertNull(context.rejection(RenameManagerType, RenameManagerType.Input("Game", "GAME")))
        assertNull(context.rejection(RenameCustomEvent, RenameCustomEvent.Input("Hit", "HIT")))
        assertEquals(Rejection(CommandProblem.NAME_DIFFERS_ONLY_IN_CASE, "enemies", "Enemies"), context.rejection(RenameFolder, RenameFolder.Input(FolderGroup.ACTOR_TYPES, "enemies", "Enemies")))
        assertNull(context.rejection(RenameState, RenameState.Input("Bat", "midAir", "midair")))
        assertNull(context.rejection(RenameTimer, RenameTimer.Input("Bat", "spawnWave", "spawnwave")))
        assertNull(context.rejection(RenameRoutine, RenameRoutine.Input("Bat", "patrolArea", "patrolarea")))
        assertNull(context.rejection(RenameScene, RenameScene.Input("level", "Level")))
    }

    @Test
    fun aTypeAndACustomEventRenamedOnlyInCapitalLettersFollowAndComeBackWithUndo() = runTest {
        val context = context()
        val types = context.assertRoundTrip(Invocation(RenameActorType, RenameActorType.Input("Bat", "BAT"))) { context.requireBlockTypes.actorTypes.value.map { it.name } }
        val customEvents = context.assertRoundTrip(Invocation(RenameCustomEvent, RenameCustomEvent.Input("Hit", "HIT"))) { context.requireBlockTypes.customEvents.value.map { it.name } }
        assertEquals(listOf("BAT") to listOf("HIT"), types to customEvents)
    }

    @Test
    fun aRenameInMemoryShowsBeforeTheDiskIsRead() = runTest {
        val context = context(ioDispatcher = StandardTestDispatcher(testScheduler))
        val executor = CommandExecutor(context, testScope())
        val types = context.requireBlockTypes
        fun assertShown(rename: Invocation<*>, name: String, read: () -> String?) {
            val steps = executor.history.value.undoable.size
            executor.dispatch(rename)
            assertEquals(name, read(), "Right after $rename")
            testScheduler.runCurrent()
            assertEquals(steps + 1, executor.history.value.undoable.size, "The steps after $rename")
        }
        fun owl() = types.actorType("Owl")
        assertShown(Invocation(RenameActorType, RenameActorType.Input("Bat", "Owl")), "Owl") { owl()?.name }
        assertShown(Invocation(RenameManagerType, RenameManagerType.Input("Game", "Rules")), "Rules") { types["Rules"]?.name }
        assertShown(Invocation(EditProperty, EditProperty.Input("Owl", "speed", PropertyDefinition.Number("pace"))), "pace") { owl()?.properties?.single()?.name }
        assertShown(Invocation(RenameState, RenameState.Input("Owl", "midAir", "gliding")), "gliding") { owl()?.states?.single() }
        assertShown(Invocation(RenameTimer, RenameTimer.Input("Owl", "spawnWave", "spawnFlock")), "spawnFlock") { owl()?.timerNames?.single() }
        assertShown(Invocation(RenameRoutine, RenameRoutine.Input("Owl", "patrolArea", "patrolCave")), "patrolCave") { owl()?.routineNames?.single() }
        assertShown(Invocation(EditParameter, EditParameter.Input("Owl", "dive", "depth", PropertyDefinition.Number("power"))), "power") { owl()?.customBlocks?.single()?.parameters?.single()?.name }
        assertShown(Invocation(RenameCustomBlock, RenameCustomBlock.Input("Owl", "dive", "swoop")), "swoop") { owl()?.customBlocks?.single()?.name }
        assertShown(Invocation(EditCustomEventParameter, EditCustomEventParameter.Input("Hit", "damage", PropertyDefinition.Number("harm"))), "harm") { types.customEvent("Hit")?.parameters?.single()?.name }
        assertShown(Invocation(RenameCustomEvent, RenameCustomEvent.Input("Hit", "Strike")), "Strike") { types.customEvent("Strike")?.name }
        assertShown(Invocation(RenameFolder, RenameFolder.Input(FolderGroup.ACTOR_TYPES, "enemies", "foes")), "foes") { owl()?.folder }
        assertShown(Invocation(MoveToFolder, MoveToFolder.Input("Owl", "")), "") { owl()?.folder }
    }
}

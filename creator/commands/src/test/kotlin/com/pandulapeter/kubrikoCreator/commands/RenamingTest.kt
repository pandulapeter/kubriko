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
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameCustomBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameRoutine
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameTimer
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.customEvents.RenameCustomEvent
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.folders.RenameFolder
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType
import com.pandulapeter.kubrikoCreator.commands.scenes.RenameScene
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Every rename refuses the name a thing already has in the same words, and a name differing from it only in capital
 * letters where that name is a folder's.
 */
@OptIn(EditorMutation::class)
class RenamingTest {
    private val bat = ActorTypeDefinition(
        name = "Bat",
        folder = "enemies",
        states = listOf("midAir"),
        events = listOf(
            EventDefinition(EventType.CUSTOM_BLOCK, name = "dive"),
            EventDefinition(EventType.ROUTINE, routine = "patrolArea"),
            EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.StartTimer("spawnWave"))),
        ),
    )

    private fun TestScope.context() = commandContext(bat, ManagerTypeDefinition(name = "Game")).also { context ->
        context.requireBlockTypes.putCustomEvent(CustomEventDefinition("Hit"))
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
}

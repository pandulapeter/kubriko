/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.KeyValue
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NamedKind
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SceneValue
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.actors.renaming
import com.pandulapeter.kubrikoCreator.actors.renamingResources
import com.pandulapeter.kubrikoCreator.actors.withNames
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReferenceParametersTest {
    private val spawn = EventDefinition(
        EventType.CUSTOM_BLOCK,
        name = "spawn",
        parameters = listOf(PropertyDefinition.ActorType("kind", "Bat"), PropertyDefinition.Sound("cry", "files/sounds/hit.wav")),
        blocks = listOf(BlockDefinition.AddActor(ActorTypeValue.Property("kind"))),
    )
    private val call = BlockDefinition.CallBlock("spawn", manager = "Game", arguments = listOf(BlockArgument.ActorType("kind", ActorTypeValue.Fixed("Bat"))))
    private val game = ManagerTypeDefinition(name = "Game", events = listOf(spawn))
    private val bat = ActorTypeDefinition(name = "Bat")
    private val cave = ActorTypeDefinition(name = "Cave", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(call))))

    @Test
    fun anActorTypesRenameReachesTheParametersStartingAsItAndTheArgumentsNamingIt() = runTest {
        val context = commandContext(game, bat, cave)
        context.assertRoundTrip(Invocation(RenameActorType, RenameActorType.Input("Bat", "Owl"))) { context.blockTypes!!.types.value }
        assertEquals(PropertyDefinition.ActorType("kind", "Owl"), context.blockTypes!!["Game"]!!.events.single().parameters.first())
        assertEquals(BlockArgument.ActorType("kind", ActorTypeValue.Fixed("Owl")), (context.blockTypes["Cave"]!!.events.single().blocks.single() as BlockDefinition.CallBlock).arguments.single())
    }

    @Test
    fun anActorTypesDeleteClearsTheParametersStartingAsItAndTheArgumentsNamingIt() = runTest {
        val context = commandContext(game, bat, cave)
        context.assertRoundTrip(Invocation(DeleteActorType, DeleteActorType.Input("Bat"))) { context.blockTypes!!.types.value }
        assertEquals(PropertyDefinition.ActorType("kind", ""), context.blockTypes!!["Game"]!!.events.single().parameters.first())
        assertEquals(BlockArgument.ActorType("kind", ActorTypeValue.Fixed("")), (context.blockTypes["Cave"]!!.events.single().blocks.single() as BlockDefinition.CallBlock).arguments.single())
    }

    @Test
    fun aSoundsRenameReachesTheParametersStartingAsItAndTheArgumentsPlayingIt() {
        val withSound = cave.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(call.copy(arguments = listOf(BlockArgument.Sound("cry", SoundValue.Fixed("files/sounds/hit.wav"))))))))
        assertEquals(PropertyDefinition.Sound("cry", "files/sounds/bang.wav"), game.withNames(renamingResources(mapOf("files/sounds/hit.wav" to "files/sounds/bang.wav"))).events.single().parameters.last())
        assertEquals(
            BlockArgument.Sound("cry", SoundValue.Fixed("files/sounds/bang.wav")),
            (withSound.withNames(renamingResources(mapOf("files/sounds/hit.wav" to "files/sounds/bang.wav"))).events.single().blocks.single() as BlockDefinition.CallBlock).arguments.single(),
        )
    }

    @Test
    fun anArgumentPlayingASoundThatIsNotThereIsRefused() {
        val scope = BlockScope.of(cave, listOf(game, bat, cave), audioFiles = AudioFiles(sounds = listOf("files/sounds/hit.wav")))
        val event = cave.events.single()
        assertNull(problemOf(call.copy(arguments = listOf(BlockArgument.Sound("cry", SoundValue.Fixed("files/sounds/hit.wav")))), event, scope))
        assertEquals(
            Rejection(LookupProblem.SOUND_MISSING, "files/sounds/gone.wav"),
            problemOf(call.copy(arguments = listOf(BlockArgument.Sound("cry", SoundValue.Fixed("files/sounds/gone.wav")))), event, scope),
        )
    }

    @Test
    fun aScenesRenameReachesTheSceneParametersAndArgumentsNamingItAndOnlyAParameterCanBeASceneOrAKey() = runTest {
        val travel = EventDefinition(
            EventType.CUSTOM_BLOCK,
            name = "travel",
            parameters = listOf(PropertyDefinition.Scene("to", "cave"), PropertyDefinition.Key("key", KeyChoice.ENTER)),
            blocks = listOf(BlockDefinition.If(ConditionDefinition.KeyHeld(KeyValue.Property("key"))), BlockDefinition.GoToScene(SceneValue.Property("to")), BlockDefinition.End),
        )
        val walker = ActorTypeDefinition(
            name = "Walker",
            events = listOf(travel, EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.CallBlock("travel", arguments = listOf(BlockArgument.Scene("to", SceneValue.Fixed("cave"))))))),
        )
        val renamed = walker.withNames(renaming(NamedKind.SCENE, mapOf("cave" to "grotto")))
        assertEquals(PropertyDefinition.Scene("to", "grotto"), renamed.events.first().parameters.first())
        assertEquals(BlockArgument.Scene("to", SceneValue.Fixed("grotto")), (renamed.events.last().blocks.single() as BlockDefinition.CallBlock).arguments.single())
        val context = commandContext(walker)
        assertEquals(Rejection(CommandProblem.PROPERTY_KIND_NOT_ALLOWED), AddProperty.validate(context, AddProperty.Input("Walker", PropertyDefinition.Scene("home"))))
        assertEquals(Rejection(CommandProblem.LOCAL_KIND_NOT_ALLOWED), SetLocalValue.validate(context, SetLocalValue.Input("Walker", 1, value = PropertyDefinition.Key("held"))))
    }
}

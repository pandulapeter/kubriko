/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.scenes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneMarkerCode
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneSettingsCodeGenerator
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.managerTypes.CreateManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.ActorStateEdits
import com.pandulapeter.kubrikoCreator.scenes.HandWrittenActorTypes
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class HandWrittenPlacementTest {
    private val ball = ActorTypeDefinition(name = "Ball", width = 30f, height = 40f)
    private val score = ManagerTypeDefinition("Score")
    private val loaded = object : HandWrittenActorTypes {
        override val typeIds = setOf("Ball", "Spawner", "Broken", SceneSettingsCodeGenerator.SETTINGS_NAME)

        override fun newState(typeId: String, x: Float, y: Float) = when (typeId) {
            "Spawner" -> """{"body":{"position":{"x":$x,"y":$y}},"rate":2.0}"""
            else -> null
        }
    }

    @OptIn(EditorMutation::class)
    private fun TestScope.context(handWritten: HandWrittenActorTypes = loaded) = commandContext(ball, score, handWrittenActorTypes = handWritten).apply {
        scenes.write("main", "[]")
        scenes.takeChanges()
    }

    @Test
    fun anActorOfATypeWrittenByHandIsPlacedAsItsClassCreatesIt() = runTest {
        val context = context()
        val input = PlaceActor.Input("main", "Spawner", 3f, 4f, actorId = "spawner")
        assertNull(PlaceActor.validate(context, input))
        val actors = context.assertRoundTrip(Invocation(PlaceActor, input)) { context.scenes.read("main")?.let(SceneDocument::parse) }!!
        assertEquals("""{"body":{"position":{"x":3.0,"y":4.0}},"rate":2.0}""", actors.single().state)
        assertEquals(3f to 4f, SceneDocument.positionOf(actors.single().state))
    }

    @Test
    fun aMarkerIsPlacedAsAPointAndOnlyItsPositionAndNameChange() = runTest {
        val context = context()
        val input = PlaceActor.Input("main", SceneMarkerCode.NAME, 3f, 4f, actorId = "m")
        assertNull(PlaceActor.validate(context, input))
        val actors = context.assertRoundTrip(Invocation(PlaceActor, input)) { context.scenes.read("main")?.let(SceneDocument::parse) }!!
        assertEquals(SceneDocument.markerState(3f, 4f), actors.single().state)
        assertNull(SetActorValues.validate(context, SetActorValues.Input("main", "m", x = 1f, name = "exit")))
        listOf(
            SetActorValues.Input("main", "m", width = 2f),
            SetActorValues.Input("main", "m", rotation = 2f),
            SetActorValues.Input("main", "m", color = 0xFF000000),
        ).forEach { assertEquals(Rejection(CommandProblem.SCENE_MARKER_ONLY_POSITION_AND_NAME), SetActorValues.validate(context, it), "$it") }
        @OptIn(EditorMutation::class)
        val withoutGeneratedCode = commandContext(blockTypes = null, handWrittenActorTypes = loaded).apply { scenes.write("main", "[]") }
        assertEquals(Rejection(CommandProblem.SCENE_MARKER_WITHOUT_GENERATED_CODE), PlaceActor.validate(withoutGeneratedCode, input), "Its game has no Marker class.")
        SetActorValues.apply(context, SetActorValues.Input("main", "m", name = "exit"))
        assertEquals("exit", ActorStateEdits.nameOf(context.scenes.read("main")!!.let(SceneDocument::parse).single().state))
    }

    @Test
    fun blockBuiltTypesAreStillPlacedAtTheirSizeAndOthersThatCantBePlacedAreRefused() = runTest {
        val context = context()
        PlaceActors.apply(context, PlaceActors.Input("main", listOf(PlaceActors.Placement("Ball", 1f, 2f, "ball"))))
        assertEquals(SceneDocument.blockBuiltState(1f, 2f, 30f, 40f), context.scenes.read("main")?.let(SceneDocument::parse)?.single()?.state)
        assertNotNull(PlaceActor.validate(context, PlaceActor.Input("main", SceneSettingsCodeGenerator.SETTINGS_NAME, 0f, 0f)))
        assertNotNull(PlaceActor.validate(context(HandWrittenActorTypes.None), PlaceActor.Input("main", "Spawner", 0f, 0f)))
        assertEquals(Rejection(CommandProblem.SCENE_ACTOR_NOT_CREATED, "Broken"), PlaceActor.apply(context, PlaceActor.Input("main", "Broken", 0f, 0f)).failure)
        assertEquals("[]", context.scenes.read("main")?.let(SceneDocument::parse)?.drop(1)?.let(SceneDocument::format))
    }

    @Test
    fun noBlockBuiltTypeTakesTheTypeIdOfOneWrittenByHand() = runTest {
        val context = context()
        val taken = Rejection(NameProblem.TYPE_TAKEN)
        assertEquals(taken, Invocation(CreateActorType, ActorTypeDefinition(name = "Spawner")).validate(context))
        assertEquals(taken, Invocation(CreateManagerType, ManagerTypeDefinition("SPAWNER")).validate(context))
        assertEquals(taken, Invocation(RenameActorType, RenameActorType.Input("Ball", "SPAWNER")).validate(context))
        assertEquals(taken, Invocation(RenameManagerType, RenameManagerType.Input("Score", "Spawner")).validate(context))
        assertNull(Invocation(RenameActorType, RenameActorType.Input("Ball", "Spawner")).validate(context(HandWrittenActorTypes.None)))
    }

    @Test
    fun redoingAPlacementBringsBackTheStateItWasPlacedWithEvenOnceTheClassesAreGone() = runTest {
        var handWritten: HandWrittenActorTypes = loaded
        val context = commandContext(ball, handWrittenActorTypes = object : HandWrittenActorTypes {
            override val typeIds get() = handWritten.typeIds

            override fun newState(typeId: String, x: Float, y: Float) = handWritten.newState(typeId, x, y)
        }).apply {
            @OptIn(EditorMutation::class)
            scenes.write("main", "[]")
        }
        val executor = CommandExecutor(context, testScope())
        assertIs<CommandOutcome.Success>(executor.execute(Invocation(PlaceActor, PlaceActor.Input("main", "Spawner", 3f, 4f, actorId = "spawner"))))
        val placed = context.scenes.read("main")
        executor.undo()
        handWritten = HandWrittenActorTypes.None
        executor.redo()
        assertEquals(placed, context.scenes.read("main"))
    }
}

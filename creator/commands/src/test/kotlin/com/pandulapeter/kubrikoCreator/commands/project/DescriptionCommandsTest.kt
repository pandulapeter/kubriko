/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.project

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.scenes.DeleteScene
import com.pandulapeter.kubrikoCreator.commands.scenes.RenameScene
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.commands.withoutStepsTouchingPaths
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.SceneDescriptions
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

@OptIn(EditorMutation::class)
class DescriptionCommandsTest {

    @Test
    fun typesAndScenesAreDescribedAndTheChangeCanBeUndone() = runTest {
        val context = commandContext(ActorTypeDefinition("Ball"), ManagerTypeDefinition("Game"))
        context.scenes.write("level", "[]")
        val type = context.assertRoundTrip(Invocation(SetDescription, SetDescription.Input(type = "Ball", description = "the ball"))) { context.blockTypes!!["Ball"]!!.description }
        assertEquals("the ball", type)
        val scene = context.assertRoundTrip(Invocation(SetDescription, SetDescription.Input(scene = "level", description = "the first level"))) { context.scenes.descriptions.of("level") }
        assertEquals("the first level", scene)
        assertEquals(mapOf("level" to "the first level"), context.scenes.descriptions.current.value)
        SetDescription.apply(context, SetDescription.Input(scene = "level", description = " "))
        assertNull(context.scenes.descriptions.of("level"))
    }

    @Test
    fun aDescriptionIsOneShortLineOfSomethingThatExists() = runTest {
        val context = commandContext(ActorTypeDefinition("Ball"))
        listOf(
            SetDescription.Input(description = "nothing"),
            SetDescription.Input(type = "Ball", scene = "level", description = "both"),
            SetDescription.Input(type = "Wall", description = "missing"),
            SetDescription.Input(scene = "level", description = "missing"),
            SetDescription.Input(type = "Ball", description = "two\nlines"),
            SetDescription.Input(type = "Ball", description = "two\rlines"),
            SetDescription.Input(type = "Ball", description = "x".repeat(SetDescription.MAXIMUM_LENGTH + 1)),
        ).forEach { input -> assertIs<Rejection>(SetDescription.validate(context, input), input.toString()) }
    }

    @Test
    fun everySavedDescriptionIsAStepOfItsOwn() = runTest {
        val context = commandContext(ActorTypeDefinition("Ball"))
        val executor = CommandExecutor(context, testScope())
        listOf("Bounces", "Bounces off the paddle").forEach { executor.execute(Invocation(SetDescription, SetDescription.Input(type = "Ball", description = it))) }
        assertEquals(2, executor.history.value.undoable.size)
        executor.step(isUndo = true)
        assertEquals("Bounces", context.blockTypes!!["Ball"]!!.description)
        executor.step(isUndo = true)
        assertNull(context.blockTypes!!["Ball"]!!.description)
    }

    @Test
    fun aScenesDescriptionMovesWithItAndComesBackWithIt() = runTest {
        val context = commandContext()
        context.scenes.write("level", "[]")
        context.scenes.descriptions.set("level", "the first level")
        val executor = CommandExecutor(context, testScope())
        executor.call("rename_scene", buildJsonObject { put("scene", "level"); put("newName", "levels/1") })
        assertEquals(mapOf("levels/1" to "the first level"), context.scenes.descriptions.all())
        executor.call("delete_scene", buildJsonObject { put("scene", "levels/1") })
        assertEquals(emptyMap(), context.scenes.descriptions.all())
        executor.step(isUndo = true)
        assertEquals(mapOf("levels/1" to "the first level"), context.scenes.descriptions.all())
    }

    @Test
    fun undoingAStepAboutASceneMindsOnlyTheDescriptionOfThatScene() = runTest {
        val context = commandContext()
        listOf("level", "other").forEach { context.scenes.write(it, "[]") }
        val executor = CommandExecutor(context, testScope())
        val changes = listOf(
            Invocation(SetDescription, SetDescription.Input(scene = "level", description = "the first level")),
            Invocation(RenameScene, RenameScene.Input("level", "start")),
            Invocation(DeleteScene, DeleteScene.Input("start")),
        )
        changes.forEach { assertIs<CommandOutcome.Success>(executor.execute(it)) }
        context.scenes.descriptions.set("other", "changed outside")
        repeat(changes.size) { assertIs<CommandOutcome.Success>(executor.step(isUndo = true)) }
        assertEquals(mapOf("other" to "changed outside"), context.scenes.descriptions.all())
        assertIs<CommandOutcome.Success>(executor.step(isUndo = false))
        context.scenes.descriptions.set("level", "changed outside too")
        assertEquals(CommandOutcome.Rejected(Rejection(CommandProblem.CHANGED_OUTSIDE, "level")), executor.step(isUndo = true))
        assertEquals("changed outside too", context.scenes.descriptions.of("level"))
    }

    @Test
    fun discardingTheDescriptionsForgetsOnlyTheStepsWhoseSceneIsDescribedOtherwiseNow() = runTest {
        val context = commandContext()
        listOf("level", "other").forEach { context.scenes.write(it, "[]") }
        val executor = CommandExecutor(context, testScope())
        listOf("level", "other").forEach { executor.execute(Invocation(SetDescription, SetDescription.Input(scene = it, description = "the $it"))) }
        val history = executor.history.value
        assertEquals(history, history.withoutStepsTouchingPaths(context, setOf(SceneDescriptions.FILE)))
        context.scenes.descriptions.set("level", null)
        val kept = history.withoutStepsTouchingPaths(context, setOf(SceneDescriptions.FILE))
        assertEquals(listOf(SetDescription.Input(scene = "other", description = "")), kept.undoable.map { it.revert.input })
    }

    @Test
    fun aDescriptionCreatorWouldntTakeComesBackWhenItsChangeIsUndone() = runTest {
        val context = commandContext(ActorTypeDefinition("Ball", description = "x".repeat(SetDescription.MAXIMUM_LENGTH + 1)))
        context.scenes.write("level", "[]")
        context.scenes.descriptions.set("level", "two\nlines")
        context.assertRoundTrip(Invocation(SetDescription, SetDescription.Input(type = "Ball", description = "the ball"))) { context.blockTypes!!["Ball"]!!.description }
        assertEquals(
            "the first level",
            context.assertRoundTrip(Invocation(SetDescription, SetDescription.Input(scene = "level", description = "the first level"))) { context.scenes.descriptions.of("level") },
        )
    }
}

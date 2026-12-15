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
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(EditorMutation::class)
class SetActorsValuesTest {
    private val actors = listOf(
        SceneActorEntry("Brick", SceneDocument.blockBuiltState(0f, 0f, 10f, 10f), "a"),
        SceneActorEntry("Brick", SceneDocument.blockBuiltState(50f, 0f, 30f, 10f), "b"),
    )

    private fun TestScope.brickContext() = commandContext(ActorTypeDefinition("Brick", properties = listOf(PropertyDefinition.NumberList("route", listOf(1f, 2f)), PropertyDefinition.Toggle("isGold")))).also { it.scenes.write("level", actors) }

    private fun change(isTyped: Boolean, change: ActorValueChanges.() -> ActorValueChanges) =
        Invocation(SetActorsValues, SetActorsValues.Input("level", listOf("a", "b").map { ActorValueChanges(it).change() }, isTyped))

    private fun CommandContext.states() = SceneDocument.parse(scenes.read("level")!!).map { it.state }

    /**
     * How many steps to undo [changes] are, the undoing of which leaves the Scene as it was.
     */
    private fun assertSteps(expected: Int, vararg changes: Invocation<*>) = runTest {
        val context = brickContext()
        val before = context.states()
        val executor = CommandExecutor(context, testScope())
        changes.forEach { executor.execute(it) }
        assertEquals(expected, executor.history.value.undoable.size)
        repeat(expected) { executor.undo() }
        assertEquals(before, context.states())
    }

    private fun route(vararg items: Float) = change(isTyped = true) { copy(properties = listOf(ActorValueChanges.PropertyValue("route", numberList = items.toList()))) }

    @Test
    fun typedChangesOfTheSameFieldsMerge() = assertSteps(1, change(isTyped = true) { copy(width = 4f) }, change(isTyped = true) { copy(width = 45f) })

    @Test
    fun typedChangesOfAnotherFieldDoNot() = assertSteps(2, change(isTyped = true) { copy(width = 45f) }, change(isTyped = true) { copy(height = 45f) })

    @Test
    fun typedChangesOfAnotherItemOfAListPropertyDoNot() = assertSteps(2, route(5f, 2f), route(55f, 2f), route(55f, 7f), route(55f, 77f))

    @Test
    fun untypedChangesNeverMerge() = assertSteps(
        2,
        change(isTyped = false) { copy(properties = listOf(ActorValueChanges.PropertyValue("isGold", toggle = true))) },
        change(isTyped = false) { copy(properties = listOf(ActorValueChanges.PropertyValue("isGold", toggle = false))) },
    )

    @Test
    fun choicesOfOneActorsValueDontMergeEitherButWhatIsTypedDoes() = runTest {
        val executor = CommandExecutor(brickContext(), testScope())
        fun toggle(isOn: Boolean) = Invocation(SetActorValues, SetActorValues.Input("level", "a", properties = listOf(ActorValueChanges.PropertyValue("isGold", toggle = isOn)), isTyped = false))
        listOf(true, false, true).forEach { executor.execute(toggle(it)) }
        assertEquals(3, executor.history.value.undoable.size)
        listOf(4f, 45f).forEach { executor.execute(Invocation(SetActorValues, SetActorValues.Input("level", "a", width = it, isTyped = true))) }
        assertEquals(4, executor.history.value.undoable.size)
    }
}

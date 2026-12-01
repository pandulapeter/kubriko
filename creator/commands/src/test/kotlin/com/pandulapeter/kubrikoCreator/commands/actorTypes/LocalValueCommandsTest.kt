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
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class LocalValueCommandsTest {
    private val count = PropertyDefinition.Number("count", 2f)
    private val enemy = ActorTypeDefinition(
        name = "Enemy",
        properties = listOf(PropertyDefinition.Number("health")),
        events = listOf(
            EventDefinition(EventType.EVERY_FRAME, locals = listOf(count), blocks = listOf(BlockDefinition.ChangeNumber("health", NumberValue.Property("count")))),
            EventDefinition(EventType.CUSTOM_BLOCK, name = "hit", parameters = listOf(PropertyDefinition.Number("damage"))),
        ),
    )
    private val bat = ActorTypeDefinition(name = "Bat", parent = "Enemy", properties = listOf(PropertyDefinition.Text("cry")))

    @Test
    fun aLocalValueIsAddedEditedAndRemovedAsOneUndoStepEach() = runTest {
        val context = commandContext(enemy, bat)
        context.assertRoundTrip(Invocation(SetLocalValue, SetLocalValue.Input("Enemy", 0, value = PropertyDefinition.Text("label")))) { context.blockTypes!!.types.value }
        context.assertRoundTrip(Invocation(SetLocalValue, SetLocalValue.Input("Enemy", 0, "count", PropertyDefinition.Number("total", 3f)))) { context.blockTypes!!.types.value }
        assertEquals(BlockDefinition.ChangeNumber("health", NumberValue.Property("total")), context.blockTypes!!["Enemy"]!!.events[0].blocks.single())
        context.assertRoundTrip(Invocation(SetLocalValue, SetLocalValue.Input("Enemy", 0, "total"))) { context.blockTypes!!.types.value }
        assertEquals(BlockDefinition.ChangeNumber("health", NumberValue.Fixed(3f)), context.blockTypes["Enemy"]!!.events[0].blocks.single())
    }

    @Test
    fun aLocalValuesNameAndKindAreChecked() = runTest {
        val context = commandContext(enemy, bat)
        fun added(eventIndex: Int, local: PropertyDefinition) = SetLocalValue.validate(context, SetLocalValue.Input("Enemy", eventIndex, value = local))
        assertNull(added(1, PropertyDefinition.Toggle("isDone")))
        assertEquals(Rejection(CommandProblem.LOCAL_KIND_NOT_ALLOWED), added(0, PropertyDefinition.Color("tint")))
        assertEquals(Rejection(CommandProblem.LOCAL_TAKEN, "Count"), added(0, PropertyDefinition.Number("Count")))
        assertEquals(Rejection(CommandProblem.LOCAL_TAKEN, "damage"), added(1, PropertyDefinition.Number("damage")))
        assertEquals(Rejection(CommandProblem.LOCAL_IS_PROPERTY, "Enemy", "cry"), added(0, PropertyDefinition.Text("cry")))
        assertEquals(Rejection(CommandProblem.PROPERTY_KIND_CHANGED), SetLocalValue.validate(context, SetLocalValue.Input("Enemy", 0, "count", PropertyDefinition.Text("count"))))
        assertEquals(Rejection(CommandProblem.LOCAL_NOTHING_TO_SET), SetLocalValue.validate(context, SetLocalValue.Input("Enemy", 0)))
        assertEquals(Rejection(LookupProblem.LOCAL_UNKNOWN, "0", "missing"), SetLocalValue.validate(context, SetLocalValue.Input("Enemy", 0, "missing")))
    }

    @Test
    fun aLocalValueAnIfBlockChecksStaysAndNoPropertyMayHideIt() = runTest {
        val checked = enemy.copy(events = listOf(enemy.events[0].copy(blocks = listOf(BlockDefinition.If(ConditionDefinition.Number("count")), BlockDefinition.End))))
        val context = commandContext(checked, bat)
        assertEquals(Rejection(CommandProblem.LOCAL_STILL_CHECKED, "count"), SetLocalValue.validate(context, SetLocalValue.Input("Enemy", 0, "count")))
        assertEquals(Rejection(CommandProblem.PROPERTY_IS_LOCAL, "Enemy", "count"), AddProperty.validate(context, AddProperty.Input("Bat", PropertyDefinition.Number("count"))))
    }

    @Test
    fun aParameterCantTakeTheNameOfALocalValueOfItsCustomBlock() = runTest {
        val withLocal = enemy.copy(events = listOf(enemy.events[0], enemy.events[1].copy(locals = listOf(PropertyDefinition.Number("power")))))
        val context = commandContext(withLocal, bat)
        assertEquals(Rejection(CommandProblem.LOCAL_TAKEN, "power"), AddParameter.validate(context, AddParameter.Input("Enemy", "hit", PropertyDefinition.Number("power"))))
        assertEquals(
            Rejection(CommandProblem.LOCAL_TAKEN, "power"),
            EditParameter.validate(context, EditParameter.Input("Enemy", "hit", "damage", PropertyDefinition.Number("power"))),
        )
    }

    @Test
    fun removingTwoLocalValuesIsTwoUndoStepsButTypingIntoOneIsOne() {
        val removeA = SetLocalValue.mergeKey(SetLocalValue.Input("Enemy", 0, "a"))
        assertNotEquals(removeA, SetLocalValue.mergeKey(SetLocalValue.Input("Enemy", 0, "b")))
        assertEquals(
            SetLocalValue.mergeKey(SetLocalValue.Input("Enemy", 0, "a", PropertyDefinition.Number("a", 1f))),
            SetLocalValue.mergeKey(SetLocalValue.Input("Enemy", 0, "a", PropertyDefinition.Number("a", 12f))),
        )
        assertNotEquals(removeA, SetLocalValue.mergeKey(SetLocalValue.Input("Enemy", 0, "a", PropertyDefinition.Number("a", 1f))))
    }
}

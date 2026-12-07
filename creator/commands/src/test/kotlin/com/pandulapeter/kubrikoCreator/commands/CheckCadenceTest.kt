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
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SceneEdge
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveProperty
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CheckCadenceTest {
    private val speed = ConditionDefinition.Number("speed")
    private val paused = ConditionDefinition.Paused()
    private val checked = BlockDefinition.If(ConditionDefinition.Combined(listOf(speed, paused), isAll = false), checkedEvery = NumberValue.Property("speed"))
    private val ball = ActorTypeDefinition(
        name = "Ball",
        properties = listOf(PropertyDefinition.Number("speed", 3f)),
        events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(checked, BlockDefinition.End))),
    )

    @Test
    fun aConditionIsCheckedAfterATimeOnly() = runTest {
        val context = commandContext(ball)
        fun rejection(every: NumberValue) = AddBlock.validate(context, AddBlock.Input("Ball", 0, BlockDefinition.If(paused, checkedEvery = every)))?.reason
        assertNull(rejection(NumberValue.Fixed(0f)))
        assertEquals(CommandProblem.NUMBER_INVALID, rejection(NumberValue.Fixed(-1f)))
        assertEquals(CommandProblem.NUMBER_EDGE_NOT_TAKEN, rejection(NumberValue.Edge(SceneEdge.LEFT)))
    }

    @Test
    fun aDeletedPropertyLeavesItsValueAsTheTimeAndOnlyItsPartOfTheCondition() = runTest {
        val context = commandContext(ball)
        RemoveProperty.apply(context, RemoveProperty.Input("Ball", "speed"))
        val left = context.blockTypes!!.types.value.single().events.single().blocks.first() as BlockDefinition.If
        assertEquals(NumberValue.Fixed(3f), left.checkedEvery)
        assertEquals<ConditionDefinition>(ConditionDefinition.Combined(listOf(paused), isAll = false), left.condition)
    }

    @Test
    fun theTimeFollowsARenamedProperty() = runTest {
        val context = commandContext(ball)
        EditProperty.apply(context, EditProperty.Input("Ball", "speed", PropertyDefinition.Number("pace", 3f)))
        val renamed = context.blockTypes!!.types.value.single().events.single().blocks.first() as BlockDefinition.If
        assertEquals<NumberValue?>(NumberValue.Property("pace"), renamed.checkedEvery)
    }

    @Test
    fun anIfBlockRunsAsItsConditionBecomesTrueOnlyWhereItsAnswerIsKeptFromFrameToFrame() = runTest {
        val watching = BlockDefinition.If(paused, whenBecomesTrue = true)
        val keyPressed = EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.LEFT)
        val repeat = EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Repeat(NumberValue.Fixed(2f)), BlockDefinition.End))
        val context = commandContext(ball.copy(events = ball.events + keyPressed + repeat))
        fun rejection(eventIndex: Int, index: Int = 0) = AddBlock.validate(context, AddBlock.Input("Ball", eventIndex, watching, index))?.reason
        assertNull(rejection(0))
        assertEquals(PlacementProblem.BECOMES_TRUE_WHERE_NOTHING_IS_WATCHED, rejection(1))
        assertEquals(PlacementProblem.BECOMES_TRUE_WHERE_NOTHING_IS_WATCHED, rejection(2, index = 1))
        assertNull(AddBlock.validate(context, AddBlock.Input("Ball", 1, watching.copy(whenBecomesTrue = false)))?.reason)
    }

    @Test
    fun noChangeMayPutAnIfBlockRunningAsItsConditionBecomesTrueWhereNothingIsWatched() = runTest {
        val watching = BlockDefinition.If(paused, whenBecomesTrue = true)
        val repeat = BlockDefinition.Repeat(NumberValue.Fixed(2f))
        val events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(repeat, BlockDefinition.End, watching, BlockDefinition.End)))
        val context = commandContext(ball.copy(events = events))
        val unwatched = PlacementProblem.BECOMES_TRUE_WHERE_NOTHING_IS_WATCHED
        assertEquals(unwatched, AddBlock.validate(context, AddBlock.Input("Ball", 0, repeat, index = 2))?.reason)
        assertEquals(unwatched, RemoveBlock.validate(context, RemoveBlock.Input("Ball", 0, 1))?.reason)
        assertEquals(unwatched, MoveBlock.validate(context, MoveBlock.Input("Ball", 0, 1, 3))?.reason)
        assertNull(AddBlock.validate(context, AddBlock.Input("Ball", 0, BlockDefinition.Log("Hi"), index = 2)))
    }

    @Test
    fun anIfBlockAlreadyWhereNothingIsWatchedKeepsNoOtherChangeFromBeingMade() = runTest {
        val unwatched = listOf(BlockDefinition.Repeat(NumberValue.Fixed(2f)), BlockDefinition.If(paused, whenBecomesTrue = true), BlockDefinition.End, BlockDefinition.End)
        val context = commandContext(ball.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = unwatched))))
        assertNull(AddBlock.validate(context, AddBlock.Input("Ball", 0, BlockDefinition.Log("Hi"), index = 0)))
        assertNull(RemoveBlock.validate(context, RemoveBlock.Input("Ball", 0, 3)))
    }
}

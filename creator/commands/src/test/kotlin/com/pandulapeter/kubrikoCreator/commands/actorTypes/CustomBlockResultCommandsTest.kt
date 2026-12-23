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
import com.pandulapeter.kubrikoCreator.actors.CameraBlock
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.MINIMUM_ZOOM
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.ToggleValue
import com.pandulapeter.kubrikoCreator.actors.customBlockCalls
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CustomBlockResultCommandsTest {
    private val distance = EventDefinition(
        EventType.CUSTOM_BLOCK,
        name = "distance",
        result = CustomBlockResult.NUMBER,
        blocks = listOf(BlockDefinition.ResultNumber(NumberValue.Property("health"))),
    )
    private val isNear = EventDefinition(EventType.CUSTOM_BLOCK, name = "near", result = CustomBlockResult.TOGGLE, blocks = listOf(BlockDefinition.ResultToggle(ToggleValue.Fixed(true))))
    private val reader = EventDefinition(
        EventType.EVERY_FRAME,
        blocks = listOf(
            BlockDefinition.SetNumber("health", NumberValue.Result("distance")),
            BlockDefinition.If(ConditionDefinition.Result("near")),
            BlockDefinition.Log("Near"),
            BlockDefinition.End,
        ),
    )
    private val enemy = ActorTypeDefinition(name = "Enemy", properties = listOf(PropertyDefinition.Number("health")), events = listOf(distance, isNear, reader))
    private val game = ManagerTypeDefinition(name = "Game", properties = listOf(PropertyDefinition.Text("title")))

    @Test
    fun aResultBlockBelongsInACustomBlockWithAResultOfItsKind() = runTest {
        val context = commandContext(enemy, game)
        fun added(eventIndex: Int, block: BlockDefinition) = AddBlock.validate(context, AddBlock.Input("Enemy", eventIndex, block))
        assertNull(added(0, BlockDefinition.ResultNumber(NumberValue.Fixed(1f))))
        assertEquals(Rejection(PlacementProblem.BLOCK_RESULT_OUTSIDE_CUSTOM_BLOCK), added(0, BlockDefinition.ResultText(TextValue.Fixed("no"))))
        assertEquals(Rejection(PlacementProblem.BLOCK_RESULT_OUTSIDE_CUSTOM_BLOCK), added(2, BlockDefinition.ResultToggle()))
    }

    @Test
    fun aValueReadsOnlyAResultTheCustomBlockGivesAndNeverItsOwnCustomBlock() = runTest {
        val context = commandContext(enemy, game)
        fun added(eventIndex: Int, block: BlockDefinition) = AddBlock.validate(context, AddBlock.Input("Enemy", eventIndex, block))
        assertNull(added(2, BlockDefinition.SetNumber("health", NumberValue.Result())))
        assertEquals(Rejection(CommandProblem.RESULT_NOT_GIVEN, "near", "number"), added(2, BlockDefinition.SetNumber("health", NumberValue.Result("near"))))
        assertEquals(Rejection(CommandProblem.RESULT_NOT_GIVEN, "distance", "toggle"), added(2, BlockDefinition.If(ConditionDefinition.Result("distance"))))
        assertEquals(Rejection(CommandProblem.CUSTOM_BLOCK_RECURSION, "distance"), added(0, BlockDefinition.ResultNumber(NumberValue.Result("distance"))))
    }

    @Test
    fun theResultChangesOnlyOnceNothingNeedsItAndItsUndoBringsItBack() = runTest {
        val context = commandContext(enemy, game)
        fun changed(name: String, result: SetCustomBlockDetails.ResultChoice) = SetCustomBlockDetails.validate(context, SetCustomBlockDetails.Input("Enemy", name, result = result))
        assertEquals(Rejection(CommandProblem.RESULT_BLOCKS_LEFT, "Enemy", "number"), changed("distance", SetCustomBlockDetails.ResultChoice.TEXT))
        val withoutResultBlocks = commandContext(enemy.copy(events = listOf(distance.copy(blocks = emptyList()), isNear, reader)), game)
        assertEquals(
            Rejection(CommandProblem.RESULT_STILL_READ, "Enemy", "distance"),
            SetCustomBlockDetails.validate(withoutResultBlocks, SetCustomBlockDetails.Input("Enemy", "distance", result = SetCustomBlockDetails.ResultChoice.NONE)),
        )
        val unread = commandContext(enemy.copy(events = listOf(distance.copy(blocks = emptyList()))), game)
        unread.assertRoundTrip(Invocation(SetCustomBlockDetails, SetCustomBlockDetails.Input("Enemy", "distance", result = SetCustomBlockDetails.ResultChoice.TEXT))) { unread.blockTypes!!.types.value }
        assertEquals(CustomBlockResult.TEXT, unread.blockTypes!!["Enemy"]!!.events.single().result)
    }

    @Test
    fun deletingACustomBlockTurnsTheValuesReadingItIntoDefaultsAndRemovesTheIfBlocksCheckingIt() = runTest {
        val context = commandContext(enemy, game)
        context.assertRoundTrip(Invocation(DeleteCustomBlock, DeleteCustomBlock.Input("Enemy", "distance"))) { context.blockTypes!!.types.value }
        assertEquals(BlockDefinition.SetNumber("health", NumberValue.Fixed(0f)), context.blockTypes!!["Enemy"]!!.events.last().blocks.first())
        DeleteCustomBlock.apply(context, DeleteCustomBlock.Input("Enemy", "near"))
        assertEquals(listOf<BlockDefinition>(BlockDefinition.SetNumber("health", NumberValue.Fixed(0f))), context.blockTypes["Enemy"]!!.events.single().blocks)
    }

    @Test
    fun renamingACustomBlockRenamesTheValuesReadingIt() = runTest {
        val context = commandContext(enemy, game)
        context.assertRoundTrip(Invocation(RenameCustomBlock, RenameCustomBlock.Input("Enemy", "distance", "gap"))) { context.blockTypes!!.types.value }
        assertEquals(listOf("gap", "near"), context.blockTypes!!["Enemy"]!!.events.last().blocks.flatMap { block -> block.customBlockCalls.map { it.block } })
    }

    @Test
    fun theResultDoesNotChangeUnderKotlinReturningFromItOrCallingIt() = runTest {
        val returning = commandContext(enemy.copy(events = listOf(distance.copy(blocks = listOf(BlockDefinition.Kotlin("if (health < 0f) return"))))), game)
        assertEquals(
            Rejection(CommandProblem.RESULT_RETURNED_IN_KOTLIN, "Enemy", "distance"),
            SetCustomBlockDetails.validate(returning, SetCustomBlockDetails.Input("Enemy", "distance", result = SetCustomBlockDetails.ResultChoice.TEXT)),
        )
        val calling = enemy.copy(events = listOf(distance.copy(blocks = emptyList()), EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Kotlin("health = distance()")))))
        val context = commandContext(calling, game)
        assertEquals(
            Rejection(CommandProblem.RESULT_CALLED_IN_KOTLIN, "Enemy", "distance"),
            SetCustomBlockDetails.validate(context, SetCustomBlockDetails.Input("Enemy", "distance", result = SetCustomBlockDetails.ResultChoice.NONE)),
        )
        val withoutResult = commandContext(calling.copy(events = listOf(distance.copy(blocks = emptyList(), result = null), calling.events[1])), game)
        assertNull(SetCustomBlockDetails.validate(withoutResult, SetCustomBlockDetails.Input("Enemy", "distance", result = SetCustomBlockDetails.ResultChoice.NUMBER)))
    }

    @Test
    fun aNumberADeleteFixesStaysWithinWhatItsFieldTakes() = runTest {
        val zoomer = enemy.copy(events = listOf(distance, EventDefinition(EventType.EVERY_FRAME, blocks = listOf(CameraBlock.ZoomCamera(NumberValue.Result("distance"))))))
        val context = commandContext(zoomer, game)
        DeleteCustomBlock.apply(context, DeleteCustomBlock.Input("Enemy", "distance"))
        assertEquals(CameraBlock.ZoomCamera(NumberValue.Fixed(MINIMUM_ZOOM)), context.blockTypes!!["Enemy"]!!.events.single().blocks.single())
    }

    @Test
    fun onlyAReturnEndingTheFunctionCounts() {
        assertTrue(returnsFromFunction("if (health < 0f) return", "half"))
        assertTrue(returnsFromFunction("return 5f // done", "half"))
        assertFalse(returnsFromFunction("list.forEach { if (it < 0) return@forEach }", "half"))
        assertTrue(returnsFromFunction("list.forEach { if (it > 0) return@half }", "half"))
        assertFalse(returnsFromFunction("// return early\nprintln(\"return\")", "half"))
        assertFalse(returnsFromFunction("/* return */ val text = \"\"\"return\"\"\"", "half"))
        assertFalse(returnsFromFunction("/* a /* b */ return */ println()", "half"))
        assertFalse(returnsFromFunction("println(\"${'$'}{names[\"a\"]} return\")", "half"))
        assertTrue(returnsFromFunction("println(\"${'$'}{name ?: return}\")", "half"))
        assertFalse(returnsFromFunction("list.halfway { return@halfway }", "half"))
        assertFalse(returnsFromFunction("`return`()", "half"))
    }
}

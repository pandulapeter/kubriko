/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class RoutineUiTest {
    private val guard = ActorTypeDefinition(name = "Guard", states = listOf("patrolling", "resting"))

    @Test
    fun theBlocksThatTakeTimeShowWhatTheyWaitFor() = uiTest(width = 520, height = 260) {
        val routine = EventDefinition(EventType.STATE_ROUTINE, state = "patrolling")
        val scope = BlockScope.of(guard, listOf(guard)).forEvent(routine)
        val changed = mutableListOf<BlockDefinition>()
        val blocks = listOf(TimeBlock.RepeatForever, TimeBlock.Wait(NumberValue.Fixed(1.5f)), TimeBlock.WaitUntil(ConditionDefinition.InState("resting")), BlockDefinition.End)
        val nesting = BlockNesting.of(blocks).first
        showing {
            Column {
                blocks.forEachIndexed { index, block ->
                    BlockRow(block = block, nesting = nesting[index], scope = scope, index = index, dragState = BlockDragState(onDrop = { _, _ -> }), onBlockChange = { changed += it }, onRemove = {})
                }
            }
        }
        onNodeWithText("Repeat forever").assertExists()
        onNodeWithText("Wait until").assertExists()
        saveSnapshot("routine-blocks")
        onNodeWithText("resting").performClick()
        onNodeWithText("patrolling").performClick()
        assertEquals(listOf<BlockDefinition>(TimeBlock.WaitUntil(ConditionDefinition.InState("patrolling"))), changed)
    }

    @Test
    fun aRoutineIsRenamedFromItsNameAndItsBlocksChooseOneOfTheFamilysRoutines() = uiTest(width = 520, height = 220) {
        val routines = guard.copy(events = listOf(EventDefinition(EventType.ROUTINE, routine = "patrol"), EventDefinition(EventType.ROUTINE, routine = "nap")))
        val scope = BlockScope.of(routines, listOf(routines))
        val changed = mutableListOf<BlockDefinition>()
        val renamed = mutableListOf<String>()
        val blocks = listOf(RoutineBlock.StartRoutine("patrol"), RoutineBlock.StopRoutine())
        showing {
            Column {
                RoutineName("patrol", scope.routineNames, scope.typeName, onRename = { renamed += it })
                blocks.forEachIndexed { index, block ->
                    BlockRow(block = block, nesting = BlockNesting.of(blocks).first[index], scope = scope, index = index, dragState = BlockDragState(onDrop = { _, _ -> }), onBlockChange = { changed += it }, onRemove = {})
                }
            }
        }
        onNodeWithText("Start a routine").assertExists()
        onNodeWithText("From the start if running").assertExists()
        saveSnapshot("routine-start-stop")
        onNodeWithText("Choose a routine").performClick()
        onNodeWithText("nap").performClick()
        assertEquals(listOf<BlockDefinition>(RoutineBlock.StopRoutine("nap")), changed)
        onAllNodesWithText("patrol", useUnmergedTree = true)[0].performClick()
        onNodeWithText("Rename this routine…").performClick()
        onNode(hasSetTextAction() and hasText("patrol")).performTextReplacement("wander")
        onNodeWithContentDescription("Rename").performClick()
        assertEquals(listOf("wander"), renamed)
    }

    @Test
    fun aRoutineCantBeRenamedToAnotherOfTheFamilysOrANameItCantHave() {
        assertEquals(CommandProblem.ROUTINE_NAME_TAKEN, routineNameError("nap", "patrol", listOf("patrol", "nap")))
        assertNull(routineNameError("patrol", "patrol", listOf("patrol", "nap")), "Keeping its name is no clash.")
        assertEquals(NameProblem.ROUTINE_CHARACTERS, routineNameError("pa trol", "patrol", listOf("patrol")))
    }

    @Test
    fun aRoutineEventNamingNoneIsGivenAName() = uiTest(width = 520, height = 120) {
        val renamed = mutableListOf<String>()
        showing { RoutineName("", listOf("nap"), "Guard", onRename = { renamed += it }) }
        onNodeWithText("Unnamed routine").performClick()
        onNodeWithText("Rename this routine…").performClick()
        onNode(hasSetTextAction()).performTextReplacement("patrol")
        onNodeWithContentDescription("Rename").performClick()
        assertEquals(listOf("patrol"), renamed)
    }

    @Test
    fun whatTakesTimeIsOfferedOnlyWhereSomethingCanWaitForIt() {
        val walk = EventDefinition(EventType.CUSTOM_BLOCK, name = "walk", blocks = listOf(TimeBlock.Wait()))
        val everyFrame = EventDefinition(EventType.EVERY_FRAME)
        val patrol = EventDefinition(EventType.ROUTINE, routine = "patrol")
        val walking = guard.copy(events = listOf(walk, everyFrame, patrol))
        val scope = BlockScope.of(walking, listOf(walking))
        val callable = callableCustomBlocks(scope).single()
        assertFalse(scope.forEvent(everyFrame).canWaitFor(callable))
        assertTrue(scope.forEvent(patrol).canWaitFor(callable))
        val timers = PaletteTab.BuiltIn(BlockCategory.TIMERS)
        assertTrue(TimeBlock.Wait() in paletteEntriesOf(timers, EventType.CUSTOM_BLOCK, BlockTypeKind.ACTOR, emptyList()))
        assertFalse(TimeBlock.Wait() in paletteEntriesOf(timers, EventType.CUSTOM_BLOCK, BlockTypeKind.ACTOR, emptyList(), result = CustomBlockResult.NUMBER, canWait = false))
    }
}

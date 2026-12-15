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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.CarriedActor
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class StatesUiTest {

    @Test
    fun theSectionListsTheParentsStatesFirstAndAddsANewOneUnlikeTheFamilys() = uiTest(width = 360, height = 320) {
        val added = mutableListOf<String>()
        showing {
            StatesSection(
                own = listOf("sitting", "begging"),
                inherited = listOf("idle", "fleeing"),
                familyStates = listOf("idle", "fleeing", "sitting", "begging", "hiding"),
                onAdded = { added += it },
                onRenamed = { _, _ -> },
                onMoved = { _, _ -> },
                onDeleted = {},
                onFindUsages = {},
            )
        }
        onNodeWithText("idle (from its parent)").assertExists()
        onNodeWithText("sitting").assertExists()
        saveSnapshot("states-section")
        onNodeWithContentDescription("Add a state").performClick()
        onNode(hasSetTextAction()).performTextInput("hiding")
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
        onNodeWithText("This Actor type's family already has a state with that name", substring = true).assertExists()
        saveSnapshot("states-section-name-taken")
        assertEquals(emptyList(), added)
    }

    @Test
    fun aStateIsRenamedInItsRowByAClickOnItOrFromItsMenu() = uiTest(width = 360, height = 260) {
        var states by mutableStateOf(listOf("idle", "fleeing"))
        showing {
            StatesSection(
                own = states,
                inherited = emptyList(),
                familyStates = states,
                onAdded = {},
                onRenamed = { oldName, newName -> states = states.map { if (it == oldName) newName else it } },
                onMoved = { _, _ -> },
                onDeleted = {},
                onFindUsages = {},
            )
        }
        onNodeWithText("fleeing").performClick()
        onNode(hasSetTextAction()).performTextReplacement("idle")
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
        onNodeWithText("This Actor type's family already has a state with that name", substring = true).assertExists()
        saveSnapshot("states-section-renaming")
        onNode(hasSetTextAction()).performTextReplacement("running")
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        onNodeWithText("running").assertIsFocused()
        onNodeWithText("idle").performMouseInput { rightClick() }
        waitForIdle()
        onNodeWithText("Rename").performClick()
        onNode(hasSetTextAction() and hasText("idle")).performTextReplacement("resting")
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(listOf("resting", "running"), states)
    }

    @Test
    fun eachStateOpensItsEvents() = uiTest(width = 420, height = 260) {
        val dog = ActorTypeDefinition(
            name = "Dog",
            states = listOf("idle", "fleeing"),
            events = listOf(
                EventDefinition(EventType.EVERY_FRAME),
                EventDefinition(EventType.STATE_STARTED, state = "fleeing"),
                EventDefinition(EventType.COLLISION, otherActorType = "Cat", state = "fleeing"),
                EventDefinition(EventType.EVERY_FRAME, state = "idle"),
            ),
        )
        val selected = mutableListOf<Int>()
        showing {
            StatesSection(
                own = dog.states,
                inherited = emptyList(),
                familyStates = dog.states,
                onAdded = {},
                onRenamed = { _, _ -> },
                onMoved = { _, _ -> },
                onDeleted = {},
                onFindUsages = null,
                eventLinks = StateEventLinks(dog.events, BlockScope.of(dog, listOf(dog)), selectedEventIndex = 1, onEventSelected = { selected += it }),
            )
        }
        onNodeWithText("When it collides with (Cat)").assertExists()
        saveSnapshot("states-section-events")
        onNodeWithText("When it collides with (Cat)").performClick()
        onNodeWithText("Every frame").performClick()
        assertEquals(listOf(2, 3), selected)
    }

    @Test
    fun aTypeWithoutStatesSaysWhatTheyAreFor() = uiTest(width = 360, height = 200) {
        showing {
            StatesSection(own = emptyList(), inherited = emptyList(), familyStates = emptyList(), onAdded = {}, onRenamed = { _, _ -> }, onMoved = { _, _ -> }, onDeleted = {}, onFindUsages = null)
        }
        onNodeWithText("What an Actor is doing now", substring = true).assertExists()
    }

    @Test
    fun theSwitchBlockAndTheConditionChooseAmongTheTypesStates() = uiTest(width = 520, height = 360) {
        val dog = ActorTypeDefinition(name = "Dog", states = listOf("idle", "fleeing"))
        val scope = BlockScope.of(dog, listOf(dog))
        val changed = mutableListOf<BlockDefinition>()
        showing {
            Column {
                listOf(BlockDefinition.SwitchState(), BlockDefinition.If(ConditionDefinition.InState("fleeing")), BlockDefinition.SwitchState("gone")).forEachIndexed { index, block ->
                    BlockRow(block = block, nesting = BlockNesting(0, BlockNesting.Role.PLAIN), scope = scope, index = index, dragState = BlockDragState(onDrop = { _, _ -> }), onBlockChange = { changed += it }, onRemove = {})
                }
            }
        }
        onNodeWithText("gone no longer exists").assertExists()
        saveSnapshot("state-blocks")
        onNodeWithText("Choose a state").performClick()
        onNodeWithText("idle").performClick()
        assertEquals(listOf<BlockDefinition>(BlockDefinition.SwitchState("idle")), changed)
    }

    @Test
    fun theConditionChecksTheOtherActorsStateAsATypeItCanBe() = uiTest(width = 520, height = 320) {
        val animal = ActorTypeDefinition(name = "Animal", states = listOf("idle", "fleeing"))
        val dog = ActorTypeDefinition(name = "Dog", parent = "Animal", states = listOf("sitting"))
        val cat = ActorTypeDefinition(name = "Cat", states = listOf("purring"))
        val hunter = ActorTypeDefinition(name = "Hunter")
        val scope = BlockScope.of(hunter, listOf(hunter, animal, dog, cat)).forEvent(EventDefinition(EventType.COLLISION, otherActorType = "Animal"))
        assertEquals(listOf(null, "Animal", "Dog"), stateOwnersOf(scope), "The other Actor can only be an Animal, and the Actor itself has no states, but its own are offered still.")
        val changed = mutableListOf<BlockDefinition>()
        showing {
            BlockRow(
                block = BlockDefinition.If(ConditionDefinition.InState("fleeing", actorType = "Animal")),
                nesting = BlockNesting(0, BlockNesting.Role.PLAIN),
                scope = scope,
                index = 0,
                dragState = BlockDragState(onDrop = { _, _ -> }),
                onBlockChange = { changed += it },
                onRemove = {},
            )
        }
        onNodeWithText("The other Actor (Animal)").assertExists()
        saveSnapshot("state-condition-of-other")
        onNodeWithText("The other Actor (Animal)").performClick()
        onNodeWithText("The other Actor (Dog)").performClick()
        onNodeWithText("fleeing").performClick()
        onNodeWithText("idle").performClick()
        assertEquals(
            listOf<BlockDefinition>(
                BlockDefinition.If(ConditionDefinition.InState("fleeing", actorType = "Dog")),
                BlockDefinition.If(ConditionDefinition.InState("idle", actorType = "Animal")),
            ),
            changed,
            "A state the Dog's line has too is kept.",
        )
    }

    @Test
    fun aNumberReadsTheTimeInTheStateOfTheActorOrTheOtherOne() = uiTest(width = 520, height = 320) {
        val animal = ActorTypeDefinition(name = "Animal", states = listOf("idle", "fleeing"))
        val hunter = ActorTypeDefinition(name = "Hunter", states = listOf("searching"), properties = listOf(PropertyDefinition.Number("speed")))
        val game = ManagerTypeDefinition(name = "Game")
        val types = listOf(hunter, animal, game)
        val scope = BlockScope.of(hunter, types).forEvent(EventDefinition(EventType.COLLISION, otherActorType = "Animal"))
        assertEquals(emptyList(), timeOwnersOf(BlockScope.of(game, types)), "A Manager type without another Actor has no time in a state to read.")
        val stone = ActorTypeDefinition(name = "Stone")
        val stoneScope = BlockScope.of(stone, types + stone).forEvent(EventDefinition(EventType.COLLISION, otherActorType = "Animal"))
        assertEquals(listOf("Animal"), timeOwnersOf(stoneScope), "An Actor type without states has no time in one of its own, which would always read 0.")
        val changed = mutableListOf<BlockDefinition>()
        var block by mutableStateOf<BlockDefinition>(BlockDefinition.SetNumber("speed", NumberValue.Fixed(1f)))
        showing {
            BlockRow(
                block = block,
                nesting = BlockNesting(0, BlockNesting.Role.PLAIN),
                scope = scope,
                index = 0,
                dragState = BlockDragState(onDrop = { _, _ -> }),
                onBlockChange = {
                    changed += it
                    block = it
                },
                onRemove = {},
            )
        }
        onAllNodesWithContentDescription("Kind of number")[0].performClick()
        onNodeWithText("Seconds in its state").performClick()
        onNodeWithText("This Actor").performClick()
        onNodeWithText("The other Actor (Animal)").performClick()
        saveSnapshot("time-in-state-of-other")
        assertEquals(
            listOf<BlockDefinition>(BlockDefinition.SetNumber("speed", NumberValue.TimeInState()), BlockDefinition.SetNumber("speed", NumberValue.TimeInState("Animal"))),
            changed,
            "The Actor's own first, then the other Actor's.",
        )
    }

    @Test
    fun everyStateButTheFirstChoosesTheActorItCarries() = uiTest(width = 520, height = 260) {
        val changes = mutableListOf<Triple<String, String?, String>>()
        showing {
            StatesSection(
                own = listOf("idle", "fleeing", "chasing"),
                inherited = emptyList(),
                familyStates = listOf("idle", "fleeing", "chasing"),
                onAdded = {},
                onRenamed = { _, _ -> },
                onMoved = { _, _ -> },
                onDeleted = {},
                onFindUsages = null,
                carriedActors = mapOf("fleeing" to CarriedActor("fleeing", "scarer", "Cat")),
                actorTypeNames = listOf("Cat", "Mouse"),
                onCarriedChanged = { state, actorType, name -> changes += Triple(state, actorType, name) },
            )
        }
        onNodeWithText("Carries scarer (Cat)").assertExists()
        assertEquals(1, onAllNodesWithText("Carries nothing").fetchSemanticsNodes().size, "The first state carries nothing and offers no choice.")
        saveSnapshot("states-section-carried")
        onNodeWithText("Carries nothing").performClick()
        onNodeWithText("Mouse").performClick()
        onNodeWithText("Carries scarer (Cat)").performClick()
        onNodeWithText("Nothing").performClick()
        assertEquals(listOf(Triple("chasing", "Mouse", "mouse"), Triple("fleeing", null, "scarer")), changes)
    }

    @Test
    fun theBlocksOfACarryingStatesEventCallTheOtherActorByItsName() = uiTest(width = 520, height = 200) {
        val cat = ActorTypeDefinition(name = "Cat")
        val dog = ActorTypeDefinition(name = "Dog", states = listOf("idle", "fleeing"), carriedActors = listOf(CarriedActor("fleeing", "scarer", "Cat")))
        val scope = BlockScope.of(dog, listOf(dog, cat)).forEvent(EventDefinition(EventType.EVERY_FRAME, state = "fleeing"))
        showing {
            Column {
                BlockRow(block = BlockDefinition.RemoveOther, nesting = BlockNesting(0, BlockNesting.Role.PLAIN), scope = scope, index = 0, dragState = BlockDragState(onDrop = { _, _ -> }), onBlockChange = {}, onRemove = {})
                BlockRow(block = BlockDefinition.SetOpacity(onOther = true), nesting = BlockNesting(0, BlockNesting.Role.PLAIN), scope = scope, index = 1, dragState = BlockDragState(onDrop = { _, _ -> }), onBlockChange = {}, onRemove = {})
            }
        }
        onNodeWithText("Remove the scarer").assertExists()
        onNodeWithText("The scarer").assertExists()
        saveSnapshot("carried-actor-blocks")
    }
}

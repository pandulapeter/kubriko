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

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class BlocksElsewhereTest {
    private val added = EventDefinition(EventType.ADDED_TO_SCENE)
    private val ball = ActorTypeDefinition("Ball", events = listOf(added))

    private fun placesIn(
        eventType: EventType,
        kind: BlockTypeKind = BlockTypeKind.ACTOR,
        eventTypes: List<EventType> = EventType.entries.filter { it.isAvailableIn(kind) },
        result: CustomBlockResult? = null,
        hasOther: Boolean = false,
        canWait: Boolean = false,
    ) = blocksElsewhere(eventType, kind, eventTypes, emptyList(), result, hasOther, canWait).blocks.associate { BlockKind.of(it.found.block) to it.place }

    @Test
    fun aBlockOnlyAnotherEventTakesIsFoundWithThatEvent() {
        val places = placesIn(EventType.ADDED_TO_SCENE)
        assertEquals(BlockPlace.Event(EventType.EVERY_FRAME), places[BlockKind.MOVE_WITH_KEYS])
        assertEquals(BlockPlace.Event(EventType.EDGE_TOUCHED), places[BlockKind.BOUNCE_OFF_EDGE])
        assertEquals(BlockPlace.Event(EventType.COLLISION), places[BlockKind.BOUNCE_OFF_OTHER])
        assertEquals(BlockPlace.Event(EventType.ROUTINE), places[BlockKind.WAIT])
        assertEquals(BlockPlace.Event(EventType.CUSTOM_BLOCK, CustomBlockResult.TEXT), places[BlockKind.RESULT_TEXT])
        assertNull(places[BlockKind.STOP], "the Event itself can have it")
        assertNull(placesIn(EventType.EVERY_FRAME)[BlockKind.MOVE_WITH_KEYS])
        assertEquals(BlockPlace.Event(EventType.EVERY_FRAME), placesIn(EventType.ROUTINE, canWait = true)[BlockKind.RUN_PARENT_EVENT])
    }

    @Test
    fun aManagerTypeIsOfferedWhatActsOnAnotherActorAmongActorsAndNothingItCanNeverHave() {
        val places = placesIn(EventType.GAME_STARTED, BlockTypeKind.MANAGER)
        assertEquals(BlockPlace.AmongActors, places[BlockKind.SET_VELOCITY])
        assertEquals(BlockPlace.AmongActors, places[BlockKind.REMOVE_OTHER])
        assertNull(places[BlockKind.MOVE_WITH_KEYS])
        assertNull(places[BlockKind.RUN_PARENT_EVENT])
    }

    @Test
    fun theProjectsCustomBlocksAreOnlyOfferedWhatCustomBlocksTake() {
        val places = placesIn(EventType.CUSTOM_BLOCK, eventTypes = listOf(EventType.CUSTOM_BLOCK))
        assertEquals(
            setOf<BlockPlace>(BlockPlace.AmongActors) + CustomBlockResult.entries.map { BlockPlace.Event(EventType.CUSTOM_BLOCK, it) },
            places.values.toSet(),
        )
        assertNull(places[BlockKind.WAIT])
    }

    @Test
    fun everyBlockSomePlaceOfATypeTakesIsInTheEventOrElsewhere() = BlockTypeKind.entries.forEach { kind ->
        val eventTypes = EventType.entries.filter { it.isAvailableIn(kind) }
        val possible = BlockKind.entries.filter { it != BlockKind.CALL_BLOCK && eventTypes.any { type -> it.isAvailableIn(type, kind, hasOther = true) } }.toSet()
        eventTypes.forEach { type ->
            val here = BlockKind.entries.filter { it != BlockKind.CALL_BLOCK && it.isOfferedIn(type, kind, result = null, hasOther = false, canWait = type.isRoutine) }
            assertEquals(possible, here.toSet() + placesIn(type, kind, canWait = type.isRoutine).keys, "$kind, $type")
        }
    }

    private fun editing(definition: BlockTypeDefinition, theme: ThemeChoice = ThemeChoice.DARK, others: Array<BlockTypeDefinition> = emptyArray(), checks: ComposeUiTest.(EditedType) -> Unit) = uiTest(width = 1280, height = 720) {
        val edited = EditedType(definition, *others)
        showing(theme) { edited.Editor() }
        checks(edited)
    }

    private fun ComposeUiTest.search(query: String) {
        onNode(hasSetTextAction() and hasText("Find a Block")).performTextReplacement(query)
        waitForIdle()
    }

    private fun ComposeUiTest.click(text: String) {
        onAllNodesWithText(text).onFirst().performClick()
        waitForIdle()
    }

    @Test
    fun aClickAddsTheMissingEventWithTheBlockAsOneStepAndShowsIt() = editing(ball) { edited ->
        search("keys")
        saveSnapshot("block-palette-elsewhere-dark")
        onNodeWithText("Works in “Every frame”").assertExists()
        click("Move with keys")
        assertEquals(listOf(added, EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.MoveWithKeys()))), edited.current.events)
        assertEquals(1, edited.undoableSteps)
        onNodeWithText("No Blocks yet. Click one in the palette to add it.").assertDoesNotExist()
        saveSnapshot("block-palette-elsewhere-added")
    }

    @Test
    fun anEventAddedForABlockRunsTheParentsItReplacesFirst() {
        val parent = ActorTypeDefinition("Thing", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Stop()))))
        editing(ball.copy(parent = "Thing"), others = arrayOf(parent)) { edited ->
            search("keys")
            click("Move with keys")
            assertEquals(listOf(BlockDefinition.RunParentEvent, BlockDefinition.MoveWithKeys()), edited.current.events.last().blocks)
            assertEquals(1, edited.undoableSteps)
            onNodeWithText("Replaces the parent's").assertDoesNotExist()
            saveSnapshot("block-palette-elsewhere-added-to-child")
        }
        val replacing = ball.copy(parent = "Thing", events = listOf(added, EventDefinition(EventType.EVERY_FRAME)))
        editing(replacing, others = arrayOf(parent)) { edited ->
            onNodeWithText("Replaces the parent's").assertExists()
            saveSnapshot("event-list-replacing-the-parents")
            search("keys")
            click("Move with keys")
            assertEquals(listOf<BlockDefinition>(BlockDefinition.MoveWithKeys()), edited.current.events.last().blocks, "An Event the type has stays as it was made.")
        }
    }

    @Test
    fun aClickAddsToTheEventTheTypeHas() = editing(ball.copy(events = listOf(added, EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Stop())))), ThemeChoice.LIGHT) { edited ->
        search("keys")
        saveSnapshot("block-palette-elsewhere-light")
        click("Move with keys")
        assertEquals(listOf(emptyList(), listOf(BlockDefinition.Stop(), BlockDefinition.MoveWithKeys())), edited.current.events.map { it.blocks })
        onNodeWithText("No Blocks yet. Click one in the palette to add it.").assertDoesNotExist()
        assertEquals(1, edited.undoableSteps)
    }

    @Test
    fun aBlockThatTakesTimeGoesIntoARoutineWithItsEnd() = editing(ball) { edited ->
        search("forever")
        click("Repeat forever")
        assertEquals(listOf(EventType.ADDED_TO_SCENE, EventType.ROUTINE), edited.current.events.map { it.type })
        assertEquals(listOf(TimeBlock.RepeatForever, BlockDefinition.End), edited.current.events.last().blocks)
    }

    @Test
    fun aBlockAboutAnotherActorGoesIntoAWithActorsSectionOfAManagerType() = editing(ManagerTypeDefinition("Game", events = listOf(EventDefinition(EventType.GAME_STARTED))), others = arrayOf(ball)) { edited ->
        search("remove")
        click("Remove the other Actor")
        assertEquals(listOf(BlockDefinition.WithActors("Ball"), BlockDefinition.RemoveOther, BlockDefinition.End), edited.current.events.single().blocks)
        assertEquals(1, edited.undoableSteps)
    }

    @Test
    fun nothingIsOfferedAmongActorsWithoutAnActorType() = editing(ManagerTypeDefinition("Game", events = listOf(EventDefinition(EventType.GAME_STARTED)))) {
        search("remove")
        onNodeWithText("Remove the other Actor").assertDoesNotExist()
    }

    @Test
    fun anEventLimitedToAStateIsPassedOver() {
        val cat = ActorTypeDefinition("Cat", states = listOf("sleeping"))
        val scope = BlockScope.of(cat, listOf(cat))
        val always = EventDefinition(EventType.EVERY_FRAME)
        val sleeping = always.copy(state = "sleeping")
        val place = BlockPlace.Event(EventType.EVERY_FRAME)
        val blocks = listOf(BlockDefinition.MoveWithKeys())
        assertEquals(1, place.indexIn(listOf(sleeping, always), scope, blocks))
        assertEquals(0, place.indexIn(listOf(always, sleeping), scope, blocks))
        assertNull(place.indexIn(listOf(sleeping), scope, blocks))
    }

    @Test
    fun aBlockGoesIntoTheFirstEventThatTakesIt() {
        val scope = BlockScope.of(ball, listOf(ball))
        val events = listOf(added, EventDefinition(EventType.CUSTOM_BLOCK, name = "a"), EventDefinition(EventType.CUSTOM_BLOCK, name = "b", result = CustomBlockResult.NUMBER))
        val place = BlockPlace.Event(EventType.CUSTOM_BLOCK, CustomBlockResult.NUMBER)
        assertEquals(2, place.indexIn(events, scope, listOf(BlockDefinition.ResultNumber())))
        assertNull(place.indexIn(events.take(2), scope, listOf(BlockDefinition.ResultNumber())))
        val stateRoutine = EventDefinition(EventType.STATE_ROUTINE, state = "idle")
        assertEquals(1, BlockPlace.Event(EventType.ROUTINE).indexIn(listOf(added, stateRoutine), scope, listOf(TimeBlock.Wait())))
    }
}

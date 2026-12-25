/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BlockKindTest {

    @Test
    fun everyKindCreatesABlockOfItsOwnKind() = BlockKind.entries.forEach { kind ->
        assertEquals(kind, BlockKind.of(kind.createDefault()), kind.name)
    }

    @Test
    fun bouncingIsOnlyOfferedWhereAnEdgeWasTouched() {
        assertTrue(BlockKind.BOUNCE_OFF_EDGE.isAvailableIn(EventType.EDGE_TOUCHED, BlockTypeKind.ACTOR, hasOther = true))
        (EventType.entries - EventType.EDGE_TOUCHED).forEach { assertFalse(BlockKind.BOUNCE_OFF_EDGE.isAvailableIn(it, BlockTypeKind.ACTOR, hasOther = true), it.name) }
    }

    @Test
    fun blocksAboutTheOtherActorAreOnlyOfferedWhereThereIsOne() = listOf(BlockKind.BOUNCE_OFF_OTHER, BlockKind.REMOVE_OTHER).forEach { kind ->
        EventType.entries.forEach { eventType ->
            assertTrue(kind.isAvailableIn(eventType, BlockTypeKind.ACTOR, hasOther = true), "${kind.name} in ${eventType.name}")
            assertFalse(kind.isAvailableIn(eventType, BlockTypeKind.ACTOR, hasOther = false), "${kind.name} in ${eventType.name}")
        }
    }

    @Test
    fun movingWithKeysIsOnlyOfferedEveryFrame() {
        assertTrue(BlockKind.MOVE_WITH_KEYS.isAvailableIn(EventType.EVERY_FRAME, BlockTypeKind.ACTOR, hasOther = true))
        (EventType.entries - EventType.EVERY_FRAME).forEach { assertFalse(BlockKind.MOVE_WITH_KEYS.isAvailableIn(it, BlockTypeKind.ACTOR, hasOther = true), it.name) }
    }

    @Test
    fun everyOtherBlockIsOfferedInEveryEvent() = (BlockKind.entries.filter { it.onlyIn == null && it.routines == RoutinePlacement.ANYWHERE }).forEach { kind ->
        EventType.entries.forEach { assertTrue(kind.isAvailableIn(it, BlockTypeKind.ACTOR, hasOther = true), "${kind.name} in ${it.name}") }
    }

    @Test
    fun theBlocksThatTakeTimeAreOfferedOnlyInRoutinesAndCustomBlocksAndRunningTheParentsEventOnlyOutsideRoutines() {
        val routines = EventType.entries.filter { it.isRoutine }
        assertEquals(listOf(EventType.STATE_ROUTINE, EventType.ROUTINE, EventType.CONVERSATION, EventType.BEAT), routines)
        assertEquals(setOf(BlockKind.WAIT, BlockKind.WAIT_UNTIL, BlockKind.WAIT_FOR_EVENT, BlockKind.REPEAT_FOREVER, BlockKind.WALK_TO, BlockKind.FOLLOW, BlockKind.KEEP_AWAY, BlockKind.WANDER, BlockKind.TURN_TOWARDS, BlockKind.PATROL, BlockKind.SLOW_TO_STOP), BlockKind.entries.filter { it.routines == RoutinePlacement.ONLY_IN_ROUTINES }.toSet())
        assertEquals(setOf(BlockKind.RUN_PARENT_EVENT), BlockKind.entries.filter { it.routines == RoutinePlacement.OUTSIDE_ROUTINES }.toSet())
        EventType.entries.forEach { type ->
            listOf(BlockKind.WAIT, BlockKind.WAIT_UNTIL, BlockKind.WAIT_FOR_EVENT, BlockKind.REPEAT_FOREVER, BlockKind.WALK_TO, BlockKind.FOLLOW, BlockKind.KEEP_AWAY, BlockKind.WANDER, BlockKind.TURN_TOWARDS, BlockKind.PATROL, BlockKind.SLOW_TO_STOP).forEach { assertEquals((type.isRoutine || type.isCustomBlock) && !(it == BlockKind.WAIT_FOR_EVENT && type == EventType.CONVERSATION), it.isAvailableIn(type, BlockTypeKind.ACTOR, hasOther = true), "$it in $type") }
            assertEquals(!type.isRoutine, BlockKind.RUN_PARENT_EVENT.isAvailableIn(type, BlockTypeKind.ACTOR, hasOther = true), "RUN_PARENT_EVENT in $type")
        }
    }

    @Test
    fun theBlocksThatOnlyWorkInOneEventSayWhereAndWhy() {
        val expected = mapOf(
            BlockKind.BOUNCE_OFF_EDGE to (EventType.EDGE_TOUCHED to "// Bounce off the edge only works in an edge Event."),
            BlockKind.BOUNCE_OFF_OTHER to (null to "// Bounce off it only works where there is another Actor."),
            BlockKind.REMOVE_OTHER to (null to "// Remove the other Actor only works where there is another Actor."),
            BlockKind.MOVE_TOWARDS_OTHER to (null to "// Move towards it only works where there is another Actor."),
            BlockKind.MOVE_WITH_KEYS to (EventType.EVERY_FRAME to "// Move with keys only works in an every frame Event."),
            BlockKind.RESULT_NUMBER to (EventType.CUSTOM_BLOCK to "// A Result Block only works in a custom Block with a result of its kind."),
            BlockKind.RESULT_TEXT to (EventType.CUSTOM_BLOCK to "// A Result Block only works in a custom Block with a result of its kind."),
            BlockKind.RESULT_TOGGLE to (EventType.CUSTOM_BLOCK to "// A Result Block only works in a custom Block with a result of its kind."),
            BlockKind.RUN_PARENT_EVENT to (null to "// A child's routine replaces its parent's, so Run the parent's Event doesn't work in one."),
            BlockKind.WAIT to (null to "// This Block takes time, so it only works in a routine."),
            BlockKind.WAIT_UNTIL to (null to "// This Block takes time, so it only works in a routine."),
            BlockKind.WAIT_FOR_EVENT to (null to "// This Block takes time, so it only works in a routine."),
            BlockKind.GO_TO_BEAT to (EventType.BEAT to "// This Block only works in a beat of a storyline."),
            BlockKind.END_STORY to (EventType.BEAT to "// This Block only works in a beat of a storyline."),
            BlockKind.REPEAT_FOREVER to (null to "// This Block takes time, so it only works in a routine."),
            BlockKind.WALK_TO to (null to "// This Block takes time, so it only works in a routine."),
            BlockKind.FOLLOW to (null to "// This Block takes time, so it only works in a routine."),
            BlockKind.KEEP_AWAY to (null to "// This Block takes time, so it only works in a routine."),
            BlockKind.WANDER to (null to "// This Block takes time, so it only works in a routine."),
            BlockKind.TURN_TOWARDS to (null to "// This Block takes time, so it only works in a routine."),
            BlockKind.PATROL to (null to "// This Block takes time, so it only works in a routine."),
            BlockKind.SLOW_TO_STOP to (null to "// This Block takes time, so it only works in a routine."),
            BlockKind.SAY to (EventType.CONVERSATION to "// This Block only works in a conversation."),
            BlockKind.CHOICE to (EventType.CONVERSATION to "// This Block only works in a conversation."),
            BlockKind.SECTION to (EventType.CONVERSATION to "// This Block only works in a conversation."),
            BlockKind.GO_TO_SECTION to (EventType.CONVERSATION to "// This Block only works in a conversation."),
            BlockKind.OFFER_INTERACTION to (EventType.OFFER_INTERACTION to "// Offer only works in an Offer an interaction Event."),
        )
        BlockKind.entries.forEach { kind ->
            assertEquals(expected[kind]?.first, kind.onlyIn, kind.name)
            assertEquals(expected[kind]?.second, kind.misplacedComment, kind.name)
        }
    }

    @Test
    fun aBlockOutsideItsEventBecomesItsComment() {
        assertEquals(
            listOf("// Remove the other Actor only works where there is another Actor."),
            BlockCodeGenerator.blockCode(BlockDefinition.RemoveOther, EventType.EVERY_FRAME, BlockScope("Ball")).lines,
        )
        assertEquals(
            listOf("// This Block only works in an Actor type."),
            BlockCodeGenerator.blockCode(BlockDefinition.BounceOffOther, EventType.EVERY_FRAME, BlockScope("Game", BlockTypeKind.MANAGER)).lines,
        )
    }

    @Test
    fun aManagerIsOfferedEveryBlockThatDoesNotNeedAnActor() {
        val offered = BlockKind.entries.filter { kind -> EventType.entries.any { kind.isAvailableIn(it, BlockTypeKind.MANAGER, hasOther = false) } }
        assertEquals(BlockKind.entries.filter { !it.needsActor && !it.needsOther }, offered)
        listOf(BlockKind.SET_VELOCITY, BlockKind.JUMP_TO, BlockKind.REMOVE_SELF, BlockKind.MOVE_TOWARDS_NEAREST, BlockKind.BOUNCE_OFF_EDGE).forEach { assertTrue(it.needsActor, it.name) }
        listOf(BlockKind.ADD_ACTOR, BlockKind.CHANGE_NUMBER, BlockKind.IF, BlockKind.START_TIMER, BlockKind.LOG, BlockKind.KOTLIN).forEach { assertFalse(it.needsActor, it.name) }
    }

    @Test
    fun aManagerIsOfferedTheBlocksActingOnTheOtherActorWhereThereIsOne() {
        val offered = BlockKind.entries.filter { it.needsActor && it.isAvailableIn(EventType.EVERY_FRAME, BlockTypeKind.MANAGER, hasOther = true) }
        assertEquals(BlockKind.entries.filter { it.canActOnOther }, offered)
        offered.forEach { kind ->
            val block = kind.createDefaultIn(BlockTypeKind.MANAGER)
            assertTrue(block.needsOther, kind.name)
            assertTrue(block.isAvailableIn(EventType.EVERY_FRAME, BlockTypeKind.MANAGER, hasOther = true), kind.name)
            assertFalse(block.isAvailableIn(EventType.EVERY_FRAME, BlockTypeKind.MANAGER, hasOther = false), kind.name)
            assertFalse(kind.createDefault().isAvailableIn(EventType.EVERY_FRAME, BlockTypeKind.MANAGER, hasOther = true), kind.name)
            assertEquals(kind.createDefault(), kind.createDefaultIn(BlockTypeKind.ACTOR))
            assertEquals(kind.createDefault(), (block as ActingBlock).acting(onOther = false))
        }
    }

    @Test
    fun managersAndActorsHaveTheirOwnStartEvents() {
        val managerOnly = listOf(EventType.GAME_STARTED, EventType.ACTOR_ADDED, EventType.ACTOR_REMOVED, EventType.BEAT)
        assertEquals(
            listOf(EventType.GAME_STARTED, EventType.EVERY_FRAME, EventType.KEY_PRESSED, EventType.KEY_RELEASED, EventType.KEY_HELD, EventType.TIMER_FINISHED, EventType.ACTOR_ADDED, EventType.ACTOR_REMOVED, EventType.CUSTOM_BLOCK, EventType.CUSTOM_EVENT, EventType.ROUTINE, EventType.BEAT),
            EventType.entries.filter { it.isAvailableIn(BlockTypeKind.MANAGER) },
        )
        assertEquals(EventType.entries - managerOnly.toSet() - EventType.CONVERSATION, EventType.entries.filter { it.isAvailableIn(BlockTypeKind.ACTOR) })
    }

    @Test
    fun onlyActorsCheckTheirVelocityTheirDistanceToOthersWhatTheySeeWhatTheyWentAfterAndTheirState() {
        val actorOnly = setOf(ConditionKind.VELOCITY, ConditionKind.DISTANCE, ConditionKind.CAN_SEE, ConditionKind.LOST_ACTOR, ConditionKind.IN_STATE)
        actorOnly.forEach { assertFalse(it.isAvailableIn(BlockTypeKind.MANAGER), it.name) }
        (ConditionKind.entries - actorOnly).forEach { assertTrue(it.isAvailableIn(BlockTypeKind.MANAGER), it.name) }
    }
}

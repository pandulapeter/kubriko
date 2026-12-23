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
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.OfferInteraction
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddEvent
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.putProjectBlock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What an AI hears when it gives a type an Event or a Block that belongs elsewhere: the reason of that very Event or Block, which
 * says where it does.
 */
@OptIn(EditorMutation::class)
class MisplacedEventsAndBlocksTest {
    private val everyFrame = EventDefinition(EventType.EVERY_FRAME)

    @Test
    fun aManagerTypeGetsNoEventAboutBeingInASceneHavingStatesOrInteracting() = runTest {
        val context = commandContext(ManagerTypeDefinition("Game"))
        val problems = mapOf(
            EventType.LEFT_SCENE to PlacementProblem.EVENT_LEFT_SCENE_IN_MANAGER_TYPE,
            EventType.STATE_STARTED to PlacementProblem.EVENT_STATE_STARTED_IN_MANAGER_TYPE,
            EventType.STATE_ENDED to PlacementProblem.EVENT_STATE_ENDED_IN_MANAGER_TYPE,
            EventType.DECIDE_STATE to PlacementProblem.EVENT_DECIDE_STATE_IN_MANAGER_TYPE,
            EventType.OFFER_INTERACTION to PlacementProblem.EVENT_OFFER_INTERACTION_IN_MANAGER_TYPE,
            EventType.IN_REACH to PlacementProblem.EVENT_IN_REACH_IN_MANAGER_TYPE,
            EventType.OUT_OF_REACH to PlacementProblem.EVENT_OUT_OF_REACH_IN_MANAGER_TYPE,
            EventType.INTERACTED_WITH to PlacementProblem.EVENT_INTERACTED_WITH_IN_MANAGER_TYPE,
        )
        assertEquals(problems.mapValues { Rejection(it.value) }, problems.mapValues { (type, _) -> AddEvent.validate(context, AddEvent.Input("Game", type)) })
    }

    @Test
    fun aManagerTypeGetsNoBlockAboutASpriteOrStates() = runTest {
        val context = commandContext(ManagerTypeDefinition("Game", events = listOf(everyFrame)))
        fun rejectionOf(block: BlockDefinition) = AddBlock.validate(context, AddBlock.Input("Game", 0, block))
        assertEquals(Rejection(PlacementProblem.BLOCK_ANIMATION_IN_MANAGER_TYPE), rejectionOf(BlockDefinition.SetFrame()))
        assertEquals(Rejection(PlacementProblem.BLOCK_ANIMATION_IN_MANAGER_TYPE), rejectionOf(BlockDefinition.SetAnimation()))
        assertEquals(Rejection(PlacementProblem.BLOCK_SWITCH_STATE_IN_MANAGER_TYPE), rejectionOf(BlockDefinition.SwitchState()))
    }

    @Test
    fun anInteractionIsOfferedOnlyInItsOwnEvent() = runTest {
        val context = commandContext(ActorTypeDefinition("Door", events = listOf(everyFrame, EventDefinition(EventType.OFFER_INTERACTION))))
        assertEquals(
            listOf(Rejection(PlacementProblem.BLOCK_OFFER_INTERACTION_OUTSIDE_OFFER), null),
            listOf(0, 1).map { AddBlock.validate(context, AddBlock.Input("Door", it, OfferInteraction())) },
        )
    }

    @Test
    fun aSharedCustomBlockTakesNoTime() = runTest {
        val context = commandContext()
        context.blockTypes!!.putProjectBlock(EventDefinition(EventType.CUSTOM_BLOCK, name = "spin"))
        assertEquals(Rejection(PlacementProblem.BLOCK_TAKES_TIME_IN_PROJECT_BLOCK), AddBlock.validate(context, AddBlock.Input(ProjectCustomBlocks.TYPE_NAME, 0, TimeBlock.Wait())))
    }
}

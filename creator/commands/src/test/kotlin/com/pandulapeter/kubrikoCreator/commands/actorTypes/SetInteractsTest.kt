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
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.GamepadButtonChoice
import com.pandulapeter.kubrikoCreator.actors.Interactor
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.context.projectMistakes
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.foundation.englishWith
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(EditorMutation::class)
class SetInteractsTest {
    private val player = ActorTypeDefinition("Player")
    private val hero = ActorTypeDefinition("Hero", parent = "Player")
    private val door = ActorTypeDefinition("Door", events = listOf(EventDefinition(EventType.OFFER_INTERACTION)))

    private fun <I> CommandContext.rejection(command: WriteCommand<I>, input: I) = command.validate(this, input)

    @Test
    fun aTypeStartsInteractingByTheDefaultKeyChangesItAndIsUndoneTheSameWay() = runTest {
        val context = commandContext(player, door)
        val interacting = context.assertRoundTrip(Invocation(SetInteracts, SetInteracts.Input("Player", interacts = true))) { context.blockTypes!!.actorType("Player") }
        assertEquals(Interactor(KeyChoice("E")), interacting?.interacts)
        context.blockTypes!!.put(player.copy(interacts = Interactor()))
        val rebound = context.assertRoundTrip(Invocation(SetInteracts, SetInteracts.Input("Player", key = KeyChoice.SPACE))) { context.blockTypes!!.actorType("Player") }
        assertEquals(Interactor(KeyChoice.SPACE), rebound?.interacts)
        val withButton = context.assertRoundTrip(Invocation(SetInteracts, SetInteracts.Input("Player", button = GamepadButtonChoice.SOUTH))) { context.blockTypes!!.actorType("Player") }
        assertEquals(Interactor(KeyChoice.SPACE, GamepadButtonChoice.SOUTH), withButton?.interacts)
        context.blockTypes!!.put(player.copy(interacts = Interactor(KeyChoice.SPACE, GamepadButtonChoice.SOUTH)))
        val withoutButton = context.assertRoundTrip(Invocation(SetInteracts, SetInteracts.Input("Player", removesButton = true))) { context.blockTypes!!.actorType("Player") }
        assertEquals(Interactor(KeyChoice.SPACE), withoutButton?.interacts)
        val stopped = context.assertRoundTrip(Invocation(SetInteracts, SetInteracts.Input("Player", interacts = false))) { context.blockTypes!!.actorType("Player") }
        assertNull(stopped?.interacts)
    }

    @Test
    fun aGameHasOneTypeThatInteractsWhichItsChildrenInherit() = runTest {
        val context = commandContext(player.copy(interacts = Interactor()), hero, door)
        assertEquals(Rejection(CommandProblem.INTERACTOR_TAKEN, "Player", "Door"), context.rejection(SetInteracts, SetInteracts.Input("Door", interacts = true)))
        assertEquals(Rejection(CommandProblem.INTERACTOR_TAKEN, "Player", "Hero"), context.rejection(SetInteracts, SetInteracts.Input("Hero", interacts = true)))
        assertNull(context.rejection(SetInteracts, SetInteracts.Input("Player", key = KeyChoice.SPACE)))
        assertNull(context.rejection(SetInteracts, SetInteracts.Input("Door", interacts = false)))
        assertEquals(Rejection(CommandProblem.INTERACTOR_SETTING_WITHOUT_INTERACTING, "Door"), context.rejection(SetInteracts, SetInteracts.Input("Door", key = KeyChoice.SPACE)))
        assertEquals(Rejection(CommandProblem.INTERACTOR_SETTING_WITHOUT_INTERACTING, "Door"), context.rejection(SetInteracts, SetInteracts.Input("Door", button = GamepadButtonChoice.SOUTH)))
        assertEquals(Rejection(LookupProblem.ACTOR_TYPE_MISSING, "Ghost"), context.rejection(SetInteracts, SetInteracts.Input("Ghost", interacts = true)))
        assertEquals(LookupProblem.GAME_KEY_UNKNOWN, context.rejection(SetInteracts, SetInteracts.Input("Player", key = KeyChoice("Nope")))?.reason)
    }

    @Test
    fun theTypeThatInteractsKeepsInteractingWhileAnInteractionEventReachesItsActor() = runTest {
        val reaching = door.copy(events = door.events + EventDefinition(EventType.INTERACTED_WITH, blocks = listOf(BlockDefinition.RemoveOther)))
        val context = commandContext(player.copy(interacts = Interactor()), reaching)
        assertEquals(Rejection(CommandProblem.INTERACTOR_USED, "Door", "Player"), context.rejection(SetInteracts, SetInteracts.Input("Player", interacts = false)))
        assertNull(commandContext(player.copy(interacts = Interactor()), door).rejection(SetInteracts, SetInteracts.Input("Player", interacts = false)))
        val showing = hero.copy(properties = listOf(PropertyDefinition.Text("prompt")), events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SetText("prompt", TextValue.Offered)))))
        assertEquals(
            Rejection(CommandProblem.INTERACTOR_OFFER_READ, "Hero", "Player"),
            commandContext(player.copy(interacts = Interactor()), showing, door).rejection(SetInteracts, SetInteracts.Input("Player", interacts = false)),
        )
    }

    @Test
    fun aTypeReadingWhatItIsOfferedKeepsInteractingThroughParentsAndDeletes() = runTest {
        val showing = hero.copy(properties = listOf(PropertyDefinition.Text("prompt")), events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SetText("prompt", TextValue.Offered)))))
        val context = commandContext(player.copy(interacts = Interactor()), showing, door)
        assertEquals(Rejection(CommandProblem.INTERACTOR_OFFER_READ, "Hero", "Player"), context.rejection(SetParent, SetParent.Input("Hero", parent = "Door")))
        assertEquals(Rejection(CommandProblem.INTERACTOR_OFFER_READ, "Hero", "Player"), context.rejection(SetParent, SetParent.Input("Hero")))
        assertEquals(Rejection(CommandProblem.INTERACTOR_OFFER_READ, "Hero", "Player"), context.rejection(DeleteActorType, DeleteActorType.Input("Player")))
        val reaching = door.copy(events = door.events + EventDefinition(EventType.INTERACTED_WITH, blocks = listOf(BlockDefinition.RemoveOther)))
        assertEquals(Rejection(CommandProblem.INTERACTOR_USED, "Door", "Player"), commandContext(player.copy(interacts = Interactor()), reaching).rejection(DeleteActorType, DeleteActorType.Input("Player")))
        assertNull(commandContext(player.copy(interacts = Interactor()), hero, door).rejection(DeleteActorType, DeleteActorType.Input("Player")))
    }

    @Test
    fun onlyTheTypesThatInteractReadWhatTheyAreOffered() = runTest {
        val reading = BlockDefinition.SetText("prompt", TextValue.Offered)
        val everyFrame = listOf(EventDefinition(EventType.EVERY_FRAME))
        val withPrompt = listOf(PropertyDefinition.Text("prompt"))
        val context = commandContext(player.copy(interacts = Interactor()), hero.copy(properties = withPrompt, events = everyFrame), door.copy(properties = withPrompt, events = everyFrame))
        assertNull(context.rejection(AddBlock, AddBlock.Input("Hero", 0, reading)))
        assertEquals(Rejection(PlacementProblem.OFFERED_OUTSIDE_INTERACTOR), context.rejection(AddBlock, AddBlock.Input("Door", 0, reading)))
    }

    @Test
    fun aSecondTypeThatInteractsWrittenIntoTheFilesIsAMistake() = runTest {
        val context = commandContext(player.copy(interacts = Interactor()), door.copy(interacts = Interactor()))
        assertEquals(
            listOf(CommandProblem.INTERACTOR_TAKEN.englishWith(listOf("Player", "Door")), CommandProblem.INTERACTOR_TAKEN.englishWith(listOf("Door", "Player"))),
            context.projectMistakes().map { it.reason },
        )
    }
}

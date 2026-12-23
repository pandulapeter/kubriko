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
import com.pandulapeter.kubrikoCreator.actors.CustomBlockIcon
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class CustomBlockReadingTest {
    private val strength = PropertyDefinition.Number("strength", 3f)
    private val seconds = PropertyDefinition.Number("seconds", 1f)
    private val shake = EventDefinition(EventType.CUSTOM_BLOCK, name = "shake", description = "Shakes it", parameters = listOf(strength, seconds))
    private val enemy = ActorTypeDefinition(name = "Enemy", events = listOf(shake))
    private val bat = ActorTypeDefinition(name = "Bat", parent = "Enemy", events = listOf(shake))
    private val game = ManagerTypeDefinition(name = "Game", events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "reset", category = "Combat")))

    private fun declarationsOf(context: CommandContext) = listOf("Enemy", "Bat").map { context.blockTypes!![it]!!.events.single() }

    @Test
    fun theSentenceCategoryAndIconReachEveryDeclarationAndUndoTakesThemBack() = runTest {
        val context = commandContext(enemy, bat, game)
        val input = SetCustomBlockDetails.Input("Bat", "shake", sentence = " Shake by {strength} for {seconds} seconds ", category = "combat", icon = CustomBlockIcon.SHAKE)
        context.assertRoundTrip(Invocation(SetCustomBlockDetails, input)) { context.blockTypes!!.types.value }
        declarationsOf(context).forEach { declaration ->
            assertEquals("Shake by {strength} for {seconds} seconds", declaration.sentence)
            assertEquals("Combat", declaration.category)
            assertEquals(CustomBlockIcon.SHAKE, declaration.icon)
            assertEquals("Shakes it", declaration.description)
        }
    }

    @Test
    fun anEmptyTextTakesAPartAwayAndTheDefaultsAreNotKept() = runTest {
        val context = commandContext(enemy.copy(events = listOf(shake.copy(sentence = "Shake", category = "Combat", icon = CustomBlockIcon.SHAKE))), game)
        SetCustomBlockDetails.apply(context, SetCustomBlockDetails.Input("Enemy", "shake", description = "", sentence = "", category = "custom", icon = CustomBlockIcon.BLOCK))
        assertEquals(EventDefinition(EventType.CUSTOM_BLOCK, name = "shake", parameters = listOf(strength, seconds)), context.blockTypes!!["Enemy"]!!.events.single())
        SetCustomBlockDetails.apply(context, SetCustomBlockDetails.Input("Enemy", "shake", category = "Movement"))
        assertEquals("movement", context.blockTypes["Enemy"]!!.events.single().category)
    }

    @Test
    fun theSentenceNamesOnlyParametersOnceEach() = runTest {
        val context = commandContext(enemy, game)
        fun sentence(typeName: String, customBlock: String, text: String) = SetCustomBlockDetails.validate(context, SetCustomBlockDetails.Input(typeName, customBlock, sentence = text))
        assertNull(sentence("Enemy", "shake", "Shake by {strength}"))
        assertEquals(Rejection(CommandProblem.SENTENCE_PARAMETER_UNKNOWN, "power", "strength, seconds"), sentence("Enemy", "shake", "Shake by {power}"))
        assertEquals(Rejection(CommandProblem.SENTENCE_PARAMETER_UNKNOWN, "Game.score", "strength, seconds"), sentence("Enemy", "shake", "Shake by {Game.score}"))
        assertEquals(Rejection(CommandProblem.SENTENCE_PARAMETER_UNKNOWN_NO_PARAMETERS, "x"), sentence("Game", "reset", "Reset {x}"))
        assertEquals(Rejection(CommandProblem.SENTENCE_PARAMETER_REPEATED, "strength"), sentence("Enemy", "shake", "{strength} and {strength}"))
        assertEquals(Rejection(CommandProblem.DESCRIPTION_INVALID, "200"), AddEvent.validate(context, AddEvent.Input("Enemy", EventType.CUSTOM_BLOCK, name = "roar", customBlockDescription = "Two\nlines")))
        listOf("Two\nlines", "Two\rlines").forEach { assertEquals(Rejection(CommandProblem.SENTENCE_INVALID, "120"), sentence("Enemy", "shake", it)) }
        listOf("x".repeat(33), "Two\nlines", "Two\rlines").forEach { category ->
            assertEquals(Rejection(CommandProblem.CATEGORY_INVALID, "32"), SetCustomBlockDetails.validate(context, SetCustomBlockDetails.Input("Enemy", "shake", category = category)))
        }
    }

    @Test
    fun typingIntoOneFieldIsOneUndoStepButAnotherFieldIsNot() {
        val sentence = SetCustomBlockDetails.mergeKey(SetCustomBlockDetails.Input("Enemy", "shake", sentence = "S"))
        assertEquals(sentence, SetCustomBlockDetails.mergeKey(SetCustomBlockDetails.Input("Enemy", "shake", sentence = "Sh")))
        assertNotEquals(sentence, SetCustomBlockDetails.mergeKey(SetCustomBlockDetails.Input("Enemy", "shake", description = "S")))
    }

    @Test
    fun theSentenceFollowsAParametersRenameAndRemoval() = runTest {
        val context = commandContext(enemy.copy(events = listOf(shake.copy(sentence = "Shake by {strength} for {seconds} seconds"))))
        EditParameter.apply(context, EditParameter.Input("Enemy", "shake", "strength", PropertyDefinition.Number("power", 3f)))
        assertEquals("Shake by {power} for {seconds} seconds", context.blockTypes!!["Enemy"]!!.events.single().sentence)
        RemoveParameter.apply(context, RemoveParameter.Input("Enemy", "shake", "seconds"))
        assertEquals("Shake by {power} for seconds seconds", context.blockTypes["Enemy"]!!.events.single().sentence)
    }

    @Test
    fun theOnlyCustomBlockOfACategoryCanChangeItsSpellingButOthersShareTheirs() = runTest {
        val context = commandContext(enemy.copy(events = listOf(shake.copy(category = "Combat"))), game.copy(events = emptyList()))
        SetCustomBlockDetails.apply(context, SetCustomBlockDetails.Input("Enemy", "shake", category = "combat"))
        assertEquals("combat", context.blockTypes!!["Enemy"]!!.events.single().category)
        val shared = commandContext(enemy.copy(events = listOf(shake.copy(category = "Combat"))), game)
        SetCustomBlockDetails.apply(shared, SetCustomBlockDetails.Input("Enemy", "shake", category = "combat"))
        assertEquals("Combat", shared.blockTypes!!["Enemy"]!!.events.single().category)
    }
}

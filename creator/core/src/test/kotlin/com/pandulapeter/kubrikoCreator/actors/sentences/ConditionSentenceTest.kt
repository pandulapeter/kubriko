/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.sentences

import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.Axis
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionKind
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.SceneEdge
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.ToggleValue
import com.pandulapeter.kubrikoCreator.foundation.english
import kotlin.test.Test
import kotlin.test.assertEquals

class ConditionSentenceTest {
    private val writer = SentenceWriter(BlockScope("Ball"))
    private val fifty = NumberValue.Fixed(50f)

    private val lines = mapOf(
        ConditionKind.NUMBER to (ConditionDefinition.Number("hp", Comparison.LESS_OR_EQUAL, NumberValue.Fixed(20f)) to "hp is at most 20"),
        ConditionKind.TEXT to (ConditionDefinition.Text("title", TextValue.Fixed("Boss"), isEqual = false) to "title isn't “Boss”"),
        ConditionKind.TOGGLE to (ConditionDefinition.Toggle("isOpen", ToggleValue.Fixed(false), manager = "Shop") to "isOpen of Shop is off"),
        ConditionKind.NUMBER_LIST to (ConditionDefinition.NumberList("scores", NumberValue.Fixed(1.5f)) to "scores holds 1.5"),
        ConditionKind.TEXT_LIST to (ConditionDefinition.TextList("items", TextValue.Fixed("key"), isHeld = false) to "items doesn't hold “key”"),
        ConditionKind.LIST_COUNT to (ConditionDefinition.ListCount("items", Comparison.GREATER_OR_EQUAL, NumberValue.Fixed(3f)) to "the number of items of items is at least 3"),
        ConditionKind.KEY_HELD to (ConditionDefinition.KeyHeld(KeyChoice.LEFT, isHeld = false) to "DirectionLeft isn't held"),
        ConditionKind.VELOCITY to (ConditionDefinition.Velocity(Axis.VERTICAL, Comparison.GREATER, NumberValue.Fixed(0f)) to "the vertical velocity is more than 0"),
        ConditionKind.ACTOR_COUNT to (ConditionDefinition.ActorCount("Brick") to "the number of Actors of Brick is 0"),
        ConditionKind.DISTANCE to (ConditionDefinition.Distance(ActorTypeValue.Fixed("Goblin")) to "the distance to the nearest Actor of Goblin is less than 100"),
        ConditionKind.CAN_SEE to (ConditionDefinition.CanSee("Goblin", angle = NumberValue.Fixed(90f), blockedBy = listOf("Wall", "Door", "Tree")) to
            "it can see an Actor of Goblin within 300 and an angle of 90, facing 0, with no Actor of Wall, Door, or Tree in between"),
        ConditionKind.COMPARE to (ConditionDefinition.Compare(NumberValue.Edge(SceneEdge.LEFT, -50f), Comparison.NOT_EQUAL, NumberValue.Random(1f, 6f, isWhole = true)) to
            "the left edge - 50 isn't a random whole number from 1 to 6"),
        ConditionKind.CHANCE to (ConditionDefinition.Chance(fifty) to "a chance of 50 percent comes up"),
        ConditionKind.PAUSED to (ConditionDefinition.Paused(isPaused = false) to "the game isn't paused"),
        ConditionKind.SAVED_GAME to (ConditionDefinition.SavedGame(isThere = false) to "there is no saved game"),
        ConditionKind.BEAT to (ConditionDefinition.Beat("Opening") to "the story is at Opening"),
        ConditionKind.LOST_ACTOR to (ConditionDefinition.LostActor() to "the last moving Block lost its Actor"),
        ConditionKind.RESULT to (ConditionDefinition.Result("com.game.isNear") to "the result of isNear is on"),
        ConditionKind.IN_STATE to (ConditionDefinition.InState("angry", actorType = "Goblin") to "the other Actor is of Goblin, in the state angry"),
        ConditionKind.CAST_MEMBER to (ConditionDefinition.CastMember("Smith") to "Smith is here"),
        ConditionKind.CONVERSATION to (ConditionDefinition.Conversation(conversation = "Greeting") to "the conversation Greeting is being held"),
        ConditionKind.BEAT to (ConditionDefinition.Beat("Opening") to "the story is at Opening"),
        ConditionKind.COMBINED to (
            ConditionDefinition.Combined(
                listOf(ConditionDefinition.InState("idle"), ConditionDefinition.Paused(), ConditionDefinition.Combined(listOf(ConditionDefinition.Chance(fifty), ConditionDefinition.Toggle("isOpen")), isAll = false)),
            ) to "it is in the state idle, the game is paused, and (a chance of 50 percent comes up or isOpen is on)"
        ),
    )

    @Test
    fun everyKindOfConditionReadsAsASentence() = ConditionKind.entries.forEach { kind ->
        val (condition, line) = lines[kind] ?: error("$kind has no line here.")
        assertEquals(kind, ConditionKind.of(condition))
        assertEquals(line, condition.sentence())
    }

    @Test
    fun everyKindReadsBeforeAnythingIsChosen() {
        assertEquals("… is more than 0", ConditionDefinition.Number().sentence())
        assertEquals("it can see an Actor of … within 300", ConditionDefinition.CanSee().sentence())
        assertEquals("nothing is checked", ConditionDefinition.Combined(emptyList()).sentence())
        ConditionKind.entries.forEach { it.createDefault().sentence() }
    }

    @Test
    fun aMovingBlockThatDidNotLoseItsActorMayHaveHadNone() =
        assertEquals("the last moving Block didn't lose its Actor", ConditionDefinition.LostActor(isLost = false).sentence())

    @Test
    fun aKeyIsCalledWhatItIsGiven() {
        val condition = ConditionDefinition.Combined(listOf(ConditionDefinition.KeyHeld(KeyChoice.SPACE), ConditionDefinition.KeyHeld(KeyChoice.UP)))
        assertEquals("Spacebar! is held and DirectionUp! is held", SentenceWriter(BlockScope("Ball")) { "${it.composeKeyName}!" }.sentenceOf(condition).english)
    }

    private fun ConditionDefinition.sentence() = writer.sentenceOf(this).english
}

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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CastCheck
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventReceivers
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import com.pandulapeter.kubrikoCreator.foundation.english
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * How Blocks naming a member of the cast read: by the name alone, where a type's would be an Actor of it.
 */
class CastSentenceTest {
    private val villager = ActorTypeDefinition("Villager", states = listOf("idle", "fleeing"))
    private val scope = WordedBlocks.scope.copy(
        family = ActorTypeFamily(listOf(villager, ActorTypeDefinition("Goblin"), ActorTypeDefinition("Coin")), cast = listOf(CastMemberDefinition("Smith", "Villager"), CastMemberDefinition("Baker", "Villager"))),
    )
    private val reader = SentenceReader(scope)
    private val writer = SentenceWriter(scope)
    private val two = NumberValue.Fixed(2f)
    private val smith = ActorTypeValue.Fixed("Smith")

    private val sentences: List<Pair<BlockDefinition, String>> = listOf(
        BlockDefinition.WithActors("Smith") to "With Smith",
        BlockDefinition.WithActors("Smith", WhichActors.NEAREST) to "With the nearest Actor of Smith",
        BlockDefinition.SendEvent("Hit", EventReceivers.ACTORS_OF_TYPE, "Smith") to "Send Hit to Smith",
        BlockDefinition.AddActor(smith, two, two, isRelative = false) to "Add Smith at x 2, y 2",
        BlockDefinition.AddActor(smith, two, two) to "Add Smith at x 2, y 2 from this Actor",
        BlockDefinition.MoveTowardsNearest(smith, two) to "Move towards Smith at a speed of 2",
        MovingBlock.WalkTo(PlaceValue.Nearest("Smith"), two) to "Walk to Smith at a speed of 2",
        BlockDefinition.SetNumber("hp", NumberValue.DistanceTo("Smith")) to "Set hp to the distance to Smith",
        BlockDefinition.SetNumber("hp", NumberValue.DirectionTo("Smith")) to "Set hp to the direction to Smith",
        BlockDefinition.SetNumber("hp", NumberValue.TimeInState("Smith")) to "Set hp to the time in the state of Smith",
        BlockDefinition.If(ConditionDefinition.InState("fleeing", actorType = "Smith")) to "If Smith is in the state fleeing",
        BlockDefinition.If(ConditionDefinition.InState("fleeing", isIn = false, actorType = "Smith")) to "If Smith is in another state than fleeing",
        BlockDefinition.If(ConditionDefinition.CanSee("Smith", two)) to "If it can see Smith within 2",
        BlockDefinition.If(ConditionDefinition.Distance(smith, Comparison.LESS, two)) to "If the distance to Smith is less than 2",
        BlockDefinition.If(ConditionDefinition.CastMember("Smith")) to "If Smith is here",
        BlockDefinition.If(ConditionDefinition.CastMember("Smith", isSo = false)) to "If Smith isn't here",
        BlockDefinition.If(ConditionDefinition.CastMember("Baker", CastCheck.GONE)) to "If Baker is gone for good",
        BlockDefinition.If(ConditionDefinition.CastMember("Baker", CastCheck.GONE, isSo = false)) to "If Baker isn't gone for good",
        BlockDefinition.If(ConditionDefinition.CastMember("Smith", CastCheck.THIS_ACTOR)) to "If this Actor is Smith",
        BlockDefinition.If(ConditionDefinition.CastMember("Smith", CastCheck.THIS_ACTOR, isSo = false)) to "If this Actor isn't Smith",
        BlockDefinition.If(ConditionDefinition.CastMember("Smith", CastCheck.OTHER_ACTOR)) to "If the other Actor is Smith",
        BlockDefinition.If(ConditionDefinition.CastMember("Smith", CastCheck.OTHER_ACTOR, isSo = false)) to "If the other Actor isn't Smith",
    )

    @Test
    fun aMemberIsToldByTheNameAlone() = sentences.forEach { (block, sentence) -> assertEquals(sentence, writer.sentenceOf(block).english) }

    @Test
    fun everySentenceAboutAMemberIsReadBackIntoItsBlock() {
        val misread = sentences.filterNot { (block, sentence) -> reader.read(sentence).firstOrNull() == block }.map { (block, sentence) -> "$sentence\n    is $block\n    read ${reader.read(sentence)}" }
        assertEquals(emptyList(), misread, misread.joinToString("\n"))
    }

    @Test
    fun aProjectWithoutACastReadsNothingAboutOne() {
        val castless = SentenceReader(WordedBlocks.scope)
        sentences.forEach { (_, sentence) -> assertEquals(emptyList(), castless.read(sentence), sentence) }
    }
}

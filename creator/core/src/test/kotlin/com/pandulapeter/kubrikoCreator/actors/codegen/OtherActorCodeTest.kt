/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition.WithActors
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import com.pandulapeter.kubrikoCreator.project.KubrikoArtifact
import kotlin.test.Test
import kotlin.test.assertEquals

class OtherActorCodeTest {
    private val enemy = ActorTypeDefinition(name = "Enemy", properties = listOf(PropertyDefinition.Number("hp"), PropertyDefinition.Sound("cry", "files/sounds/cry.wav")))
    private val boss = ActorTypeDefinition(name = "Boss", parent = "Enemy", properties = listOf(PropertyDefinition.Number("armor")))
    private val ball = ActorTypeDefinition(name = "Ball", properties = listOf(PropertyDefinition.Number("power")))
    private val game = ManagerTypeDefinition(name = "Game", properties = listOf(PropertyDefinition.Number("score")))
    private val types = listOf(enemy, boss, ball, game)

    private fun scope(definition: BlockTypeDefinition = ball, other: OtherActor? = null) = BlockScope.of(definition, types).copy(otherActor = other)

    private fun lines(scope: BlockScope, vararg blocks: BlockDefinition) = BlockCodeGenerator.eventCode(blocks.toList(), EventType.EVERY_FRAME, scope).lines

    private val hit = BlockDefinition.ChangeNumber("hp", NumberValue.Fixed(-1f), manager = "Enemy")

    @Test
    fun aPropertyTheOtherActorAlwaysHasIsReachedDirectly() {
        assertEquals(listOf("other.hp += -1f"), lines(scope(other = OtherActor("Enemy")), hit))
        assertEquals(listOf("other.hp += -1f"), lines(scope(other = OtherActor("Boss")), hit))
        assertEquals(listOf("other.armor = other.hp"), lines(scope(other = OtherActor("Boss")), BlockDefinition.SetNumber("armor", NumberValue.Property("hp", "Enemy"), manager = "Boss")))
    }

    @Test
    fun aPropertyOnlySomeOfTheOtherActorsHaveIsCheckedFirst() {
        assertEquals(listOf("if (other is EnemyBase) other.hp += -1f"), lines(scope(other = OtherActor()), hit))
        assertEquals(listOf("power = (if (other is Boss) other.armor else 0f)"), lines(scope(other = OtherActor("Enemy")), BlockDefinition.SetNumber("power", NumberValue.Property("armor", "Boss"))))
        val isWeak = ConditionDefinition.Number("hp", manager = "Enemy")
        assertEquals("if (other is EnemyBase && ", lines(scope(other = OtherActor()), BlockDefinition.If(isWeak)).first().substringBefore("other.hp"))
    }

    @Test
    fun aPropertyTheOtherActorNeverHasIsAComment() {
        listOf(null, OtherActor("Ball")).forEach { other ->
            assertEquals(listOf("// Choose a Property for this Block."), lines(scope(other = other), hit))
        }
    }

    @Test
    fun withActorsRunsItsSectionForTheActorsOfItsType() {
        assertEquals(
            listOf("GeneratedActorTypes.withEvery<EnemyBase>(_actorLists.of<EnemyBase>(\"EnemyBase\"), this, { it.isRemoved || GeneratedStarts.isIdle(it) }) { other ->", "    other.hp += -1f", "}", "// Choose a Property for this Block."),
            lines(scope(), WithActors("Enemy"), hit, BlockDefinition.End, hit),
        )
        assertEquals("GeneratedActorTypes.withNearest<Boss>(_actorLists.of<Boss>(\"Boss\"), this, { it.isRemoved || GeneratedStarts.isIdle(it) }) { other ->", lines(scope(), WithActors("Boss", WhichActors.NEAREST)).first())
        assertEquals("GeneratedActorTypes.withRandom<Boss>(_actorLists.of<Boss>(\"Boss\"), null, { it.isRemoved || GeneratedStarts.isIdle(it) }) { other ->", lines(scope(game), WithActors("Boss", WhichActors.RANDOM)).first())
    }

    @Test
    fun aSectionRunsForTheActorsOfAName() {
        fun firstLine(name: TextValue?) = lines(scope(), WithActors("Boss", WhichActors.NAMED, name)).first()
        assertEquals("GeneratedActorTypes.withNamed<Boss>(_actorLists.of<Boss>(\"Boss\"), this, { it.isRemoved || GeneratedStarts.isIdle(it) }, \"Gate\") { other ->", firstLine(TextValue.Fixed("Gate")))
        assertEquals(firstLine(TextValue.Fixed("")), firstLine(null), "A name that isn't given yet is nobody's.")
        assertEquals(firstLine(null), firstLine(TextValue.Property("missing")))
    }

    @Test
    fun aSectionInsideAnotherHidesItsOtherActorAndGivesItBackAfterwards() {
        val code = lines(scope(), WithActors("Enemy"), WithActors("Ball"), BlockDefinition.RemoveOther, hit, BlockDefinition.End, hit)
        assertEquals("    @Suppress(\"NAME_SHADOWING\")", code[1])
        assertEquals(listOf("        other.isRemoved = true", "        actorManager.remove(other)", "        // Choose a Property for this Block.", "    }", "    other.hp += -1f", "}"), code.drop(3))
    }

    @Test
    fun aSectionThatCantRunNeverDoesAndHasNoOtherActor() {
        listOf(scope() to WithActors(), scope() to WithActors("Deleted"), scope(game) to WithActors("Enemy", WhichActors.NEAREST)).forEach { (scope, block) ->
            val code = lines(scope, block, hit)
            assertEquals(listOf("if (false) {", "// Choose a Property for this Block.", "}"), listOf(code[0].substringBefore(" //"), code[1].trim(), code[2]))
        }
    }

    @Test
    fun theSenderOfACustomEventMayBeAnyActor() {
        assertEquals(listOf("GeneratedActorTypes.markRemoved(other)", "actorManager.remove(other)"), lines(scope(other = OtherActor()), BlockDefinition.RemoveOther))
        assertEquals(listOf("if (other is com.pandulapeter.kubriko.actor.traits.Visible) bounceOff(other)"), lines(scope(other = OtherActor()), BlockDefinition.BounceOffOther))
    }

    @Test
    fun aParentsActorMovingTowardsTheNearestChildNeverFindsItself() {
        val code = lines(BlockScope.of(enemy, types), BlockDefinition.MoveTowardsNearest(ActorTypeValue.Fixed("Boss"))).joinToString("\n")
        assertEquals(true, "_candidate === this" in code, code)
    }

    @Test
    fun playingTheOtherActorsSoundUsesTheAudioPlugin() {
        val playing = BlockDefinition.PlaySound(SoundValue.Property("cry", "Enemy"))
        fun usesOf(vararg blocks: BlockDefinition) = PluginUse.of(listOf(enemy, ball.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = blocks.toList()))))).map { it.artifact }
        assertEquals(listOf(KubrikoArtifact.AUDIO_PLAYBACK), usesOf(WithActors("Enemy"), playing))
        assertEquals(emptyList(), usesOf(playing))
    }

    @Test
    fun theFamilyIsKnownToEveryScope() = assertEquals(ActorTypeFamily(listOf(enemy, boss, ball)).propertiesOf("Boss"), scope(other = OtherActor("Boss")).propertiesOf("Boss"))
}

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
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CastCheck
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class CastCodeTest {
    private val villager = ActorTypeDefinition("Villager", properties = listOf(PropertyDefinition.Number("hp", 1f)))
    private val goblin = ActorTypeDefinition("Goblin")
    private val smith = CastMemberDefinition("Smith", "Villager", values = listOf(PropertyDefinition.Number("hp", 5f)))
    private val family = ActorTypeFamily(listOf(villager, goblin), cast = listOf(smith, CastMemberDefinition("Baker", "Villager")))
    private val scope = BlockScope("Goblin", actorTypeNames = listOf("Villager", "Goblin"), family = family)

    private fun code(condition: ConditionDefinition.CastMember, scope: BlockScope = this.scope) = ConditionCode.of(condition, scope).lines.single()

    private fun generate(definition: ActorTypeDefinition, family: ActorTypeFamily = this.family) = ActorTypeCodeGenerator.generateActorType(
        definition,
        "com.example.game",
        knownActorTypeNames = listOf("Villager", "Goblin"),
        families = GeneratedFamilies(listOf(villager, goblin), emptyList(), emptySet(), family),
    )

    @Test
    fun aMembersConditionsAskTheRegistry() {
        assertEquals("_cast.isHere(\"Smith\")", code(ConditionDefinition.CastMember("Smith")))
        assertEquals("!_cast.isGone(\"Smith\")", code(ConditionDefinition.CastMember("Smith", CastCheck.GONE, isSo = false)))
        assertEquals("_cast.isMember(this, \"Smith\")", code(ConditionDefinition.CastMember("Smith", CastCheck.THIS_ACTOR)))
        assertEquals("_cast.isMember(other, \"Smith\")", code(ConditionDefinition.CastMember("Smith", CastCheck.OTHER_ACTOR), scope.copy(otherActor = OtherActor())))
    }

    @Test
    fun aMemberIsMissedOnlyWhenItIsAwayAndByAManagerTypeOnlyInASettledScene() {
        val isNotHere = ConditionDefinition.CastMember("Smith", isSo = false)
        assertEquals("_cast.isAway(\"Smith\")", code(isNotHere))
        val inManager = ConditionCode.of(isNotHere, scope.copy(kind = BlockTypeKind.MANAGER))
        assertEquals(listOf("generatedScenes.isSceneSettled && _cast.isAway(\"Smith\")"), inManager.lines)
        assertEquals(setOf(BlockNeed.CAST, BlockNeed.SCENES), inManager.needs)
    }

    @Test
    fun whatCantBeAskedIsFalseWhicheverWayItIsAsked() = listOf(true, false).forEach { isSo ->
        assertEquals("false", code(ConditionDefinition.CastMember("Nobody", isSo = isSo)))
        assertEquals("false", code(ConditionDefinition.CastMember("Villager", isSo = isSo)))
        assertEquals("false", code(ConditionDefinition.CastMember("Smith", CastCheck.OTHER_ACTOR, isSo)))
        assertEquals("false", code(ConditionDefinition.CastMember("Smith", CastCheck.THIS_ACTOR, isSo), scope.copy(kind = BlockTypeKind.MANAGER)))
    }

    @Test
    fun aMembersActorsComeFromTheRegistryAndATypesFromItsList() {
        assertEquals("_cast.of<Villager>(\"Smith\")", CastCode.actorsOf("Smith", scope))
        assertFalse("_cast" in CastCode.actorsOf("Villager", scope))
        assertEquals(BlockNeed.CAST to BlockNeed.ACTOR_LISTS, CastCode.needOf("Smith", scope) to CastCode.needOf("Villager", scope))
    }

    @Test
    fun onlyATypeWithMembersKeepsWhichOneItsActorIs() {
        val code = generate(villager)
        assertContains(code, "override var castMember: String = state.castMember\n")
        assertContains(code, "\"Smith\" -> {\n                hp = 5f\n")
        assertContains(code, "\"Smith\" -> state.copy(hp = 5f)\n")
        assertContains(code, "override fun restore() = Villager(this)\n")
        assertFalse("\"Baker\" ->" in code, "Baker differs in nothing.")
        assertFalse("castMember" in generate(goblin))
        assertFalse("castMember" in generate(villager, ActorTypeFamily(listOf(villager, goblin))))
    }

    @Test
    fun aTypeActingOnAMemberFindsTheRegistry() {
        val hunter = goblin.copy(
            events = listOf(
                EventDefinition(
                    EventType.EVERY_FRAME,
                    blocks = listOf(BlockDefinition.WithActors("Smith", WhichActors.EVERY), BlockDefinition.RemoveOther, BlockDefinition.End),
                ),
            ),
        )
        val code = generate(hunter)
        assertContains(code, "GeneratedCast.of(kubriko)")
        assertContains(code, "_cast.of<Villager>(\"Smith\")")
    }
}

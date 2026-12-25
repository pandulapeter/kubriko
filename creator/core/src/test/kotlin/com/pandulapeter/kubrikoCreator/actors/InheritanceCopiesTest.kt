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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class InheritanceCopiesTest {
    private val run = BlockDefinition.RunParentEvent
    private val check = BlockDefinition.If(ConditionDefinition.Toggle("isAngry"))

    private fun everyFrame(vararg blocks: BlockDefinition, locals: List<PropertyDefinition> = emptyList()) = EventDefinition(EventType.EVERY_FRAME, blocks = blocks.toList(), locals = locals)

    private fun copied(parent: ActorTypeDefinition, child: ActorTypeDefinition, vararg others: ActorTypeDefinition) =
        ActorTypeFamily(listOf(parent, child) + others).withoutParent(child.name, emptyList())

    private fun copiedEvent(inherited: EventDefinition, own: EventDefinition) =
        copied(ActorTypeDefinition("Enemy", events = listOf(inherited)), ActorTypeDefinition("Bat", parent = "Enemy", events = listOf(own)))?.events?.single()

    @Test
    fun whatAChildInheritsIsWhatItHasWithoutItsParent() {
        val living = ActorTypeDefinition("Living", properties = listOf(PropertyDefinition.Text("cry")), color = 0xFF112233)
        val added = EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.Log("Enemy"), run))
        val enemy = ActorTypeDefinition("Enemy", parent = "Living", width = 5f, isSolid = true, sleepsFarAway = true, staysBetweenScenes = true, properties = listOf(PropertyDefinition.Number("hp"), PropertyDefinition.Number("armor")), events = listOf(added))
        val bat = ActorTypeDefinition("Bat", parent = "Enemy", properties = listOf(PropertyDefinition.Number("wings"), PropertyDefinition.Number("hp", 3f)), events = listOf(everyFrame(run)))
        val before = ActorTypeFamily(listOf(living, enemy, bat))
        val alone = assertNotNull(before.withoutParent("Bat", emptyList()))
        val after = ActorTypeFamily(listOf(living, alone))
        assertEquals("Living", alone.parent)
        assertEquals(before.propertiesOf("Bat"), after.propertiesOf("Bat"))
        assertEquals(before.eventsOf("Bat"), after.eventsOf("Bat"))
        assertEquals(before.appearanceOf("Bat"), after.appearanceOf("Bat"))
        assertEquals(true, alone.isSolid)
        assertEquals(true, alone.sleepsFarAway)
        assertEquals(true, alone.staysBetweenScenes)
        assertNull(alone.color, "what comes from further up is still inherited")
    }

    @Test
    fun theParentsBlocksTakeThePlaceOfTheBlockRunningThem() {
        val inherited = everyFrame(BlockDefinition.End, check, BlockDefinition.Log("parent"), run)
        assertEquals(
            everyFrame(BlockDefinition.Log("before"), check, BlockDefinition.Log("parent"), BlockDefinition.End, BlockDefinition.Log("after")),
            copiedEvent(inherited, everyFrame(BlockDefinition.Log("before"), run, BlockDefinition.Log("after"))),
        )
    }

    @Test
    fun theParentsLocalValuesKeepApartFromTheChilds() {
        val local = PropertyDefinition.Number("step")
        val change = BlockDefinition.ChangeNumber("step")
        assertEquals(
            everyFrame(change, BlockDefinition.ChangeNumber("step2"), locals = listOf(local, local.copy(name = "step2"))),
            copiedEvent(everyFrame(change, locals = listOf(local)), everyFrame(change, run, locals = listOf(local))),
        )
    }

    @Test
    fun anEventThatWouldDoSomethingElseWhereItIsRunIsNotCopied() {
        val log = everyFrame(BlockDefinition.Log("parent"))
        val local = everyFrame(BlockDefinition.Log("parent"), locals = listOf(PropertyDefinition.Number("step")))
        assertNull(copiedEvent(log, everyFrame(BlockDefinition.WithActors("Ball"), run)))
        assertNotNull(copiedEvent(log, everyFrame(BlockDefinition.WithActors("Ball"), BlockDefinition.End, run)))
        assertNull(copiedEvent(local, everyFrame(BlockDefinition.Repeat(), run)))
        assertNull(copiedEvent(local, everyFrame(TimeBlock.RepeatForever, run)))
        assertNull(copiedEvent(local, everyFrame(run, run)))
        assertNotNull(copiedEvent(log, everyFrame(BlockDefinition.Repeat(), run)))
        assertNull(copiedEvent(everyFrame(BlockDefinition.Kotlin("if (isAngry) return")), everyFrame(run)))
    }

    @Test
    fun severalParentEventsOfOneKindAreNotRunAsOne() {
        val enemy = ActorTypeDefinition("Enemy", events = listOf(everyFrame(BlockDefinition.Log("first")), everyFrame(BlockDefinition.Log("second"))))
        assertNull(copied(enemy, ActorTypeDefinition("Bat", parent = "Enemy", events = listOf(everyFrame(run)))))
        assertEquals(enemy.events, copied(enemy, ActorTypeDefinition("Bat", parent = "Enemy"))?.events)
    }

    @Test
    fun aParameterTheParentChangesIsNotReadChangedByTheChild() {
        val hurt = EventDefinition(EventType.CUSTOM_BLOCK, name = "hurt", parameters = listOf(PropertyDefinition.Number("amount")))
        val halves = hurt.copy(blocks = listOf(BlockDefinition.ChangeNumber("amount")))
        assertNull(copiedEvent(halves, hurt.copy(blocks = listOf(run, BlockDefinition.Log("{amount}")))))
        assertEquals(hurt.copy(blocks = listOf(BlockDefinition.Log("{amount}")) + halves.blocks), copiedEvent(halves, hurt.copy(blocks = listOf(BlockDefinition.Log("{amount}"), run))))
    }

    @Test
    fun theRulesAreReadInTheSameOrderWithoutTheParent() {
        fun rules(group: String?, vararg states: String) = EventDefinition(EventType.DECIDE_STATE, group = group, blocks = states.map { BlockDefinition.SwitchState(it) })
        val enemy = ActorTypeDefinition("Enemy", states = listOf("fleeing", "idle", "playing"), events = listOf(rules("danger", "fleeing"), everyFrame(), rules("calm", "idle")))
        val bat = ActorTypeDefinition("Bat", parent = "Enemy", events = listOf(rules("play", "playing"), rules("danger", "idle").copy(blocks = listOf(run, BlockDefinition.SwitchState("idle")))))
        val before = ActorTypeFamily(listOf(enemy, bat))
        val alone = assertNotNull(before.withoutParent("Bat", emptyList()))
        assertEquals(before.ruleGroupsOf("Bat"), ActorTypeFamily(listOf(alone)).ruleGroupsOf("Bat"))
        assertEquals(
            listOf(everyFrame(), rules("danger", "fleeing", "idle"), rules("calm", "idle"), rules("play", "playing")),
            alone.events,
        )
    }
}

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

/**
 * Holds the types whose generated code is compiled ([EveryBlockTypes]) to using every kind of everything that code is
 * generated from, so that what is added compiles in a game too.
 */
class EveryBlockTypesTest {
    private val events = EveryBlockTypes.all.flatMap { it.events } + EveryBlockTypes.conversations
    private val blocks = events.flatMap { it.blocks }
    private val conditions = blocks.filterIsInstance<BlockDefinition.If>().map { it.condition } + blocks.filterIsInstance<TimeBlock.WaitUntil>().map { it.condition }

    @Test
    fun everyKindOfBlockConditionAndEventIsUsed() {
        assertEquals(BlockKind.entries.toSet(), blocks.mapTo(HashSet(), BlockKind::of))
        assertEquals(ConditionKind.entries.toSet(), conditions.mapTo(HashSet(), ConditionKind::of))
        assertEquals(PauseAction.entries.toSet(), blocks.filterIsInstance<BlockDefinition.PauseGame>().mapTo(HashSet()) { it.action })
        assertEquals(EventType.entries.toSet(), events.mapTo(HashSet()) { it.type })
    }

    @Test
    fun everyKindOfValueIsUsed() {
        val values = blocks.map { it.values }
        assertUsesEvery(NumberValue::class.java, values.flatMap { it.numbers })
        assertUsesEvery(TextValue::class.java, values.flatMap { it.texts })
        assertUsesEvery(PlaceValue::class.java, values.flatMap { it.places })
        assertUsesEvery(AnimatedValue::class.java, blocks.filterIsInstance<BlockDefinition.Animate>().map { it.value })
        assertUsesEvery(
            BlockArgument::class.java,
            blocks.flatMap { block ->
                block.customBlockCalls.flatMap { it.arguments } + (block as? BlockDefinition.SendEvent)?.arguments.orEmpty() + (block as? BlockDefinition.AddActor)?.arguments.orEmpty()
            },
        )
    }

    private fun assertUsesEvery(family: Class<*>, values: List<Any>) =
        assertEquals(kindsOf(family).mapTo(sortedSetOf()) { it.simpleName }, values.mapTo(sortedSetOf()) { it.javaClass.simpleName }, family.simpleName)

    private fun kindsOf(family: Class<*>): List<Class<*>> = family.permittedSubclasses?.flatMap(::kindsOf) ?: listOf(family)
}

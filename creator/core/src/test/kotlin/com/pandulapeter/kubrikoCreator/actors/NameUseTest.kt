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
import kotlin.test.assertTrue

/**
 * Holds the one traversal of names ([withNames]) to the functions written for each place, over the types that use every
 * Block, condition, and value.
 */
class NameUseTest {
    private val types: List<BlockTypeDefinition> = EveryBlockTypes.all + PlayableTypes.all
    private val blocks = types.flatMap { it.events }.flatMap { it.blocks }

    @Test
    fun namingEverythingAsItIsChangesNothing() {
        types.forEach { type -> assertEquals(type, type.withNames { it.name }) }
        PlayableTypes.customEvents.forEach { event -> assertEquals(event, event.withNames { it.name }) }
    }

    @Test
    fun everyKindIsNamed() {
        assertEquals(NamedKind.entries.toSet(), types.flatMap { it.nameUses }.mapTo(HashSet()) { it.kind })
    }

    @Test
    fun noUseHasAnEmptyName() {
        assertTrue(types.flatMap { it.nameUses }.none { it.name.isEmpty() })
    }

    @Test
    fun aBlockNamesTheActorTypesTheFunctionsOfEachPlaceFind() = blocks.forEach { block ->
        val roles = setOf(NameRole.IS_OWNER, NameRole.CALLS)
        assertEquals(block.actorTypeReferences.sorted(), block.nameUses.filter { it.kind == NamedKind.TYPE && it.role !in roles }.map { it.name }.sorted(), block.toString())
    }

    @Test
    fun aBlockNamesTheTimersAndStatesTheFunctionsOfEachPlaceFind() = blocks.forEach { block ->
        val uses = block.nameUses
        assertEquals(listOfNotNull(block.timerName), uses.filter { it.kind == NamedKind.TIMER }.map { it.name })
        assertEquals(block.stateNames.filter { it.isNotEmpty() }, uses.filter { it.kind == NamedKind.STATE && it.owner == null }.map { it.name })
        assertEquals(block.otherStateChecks.map { it.actorType to it.state }, uses.filter { it.kind == NamedKind.STATE && it.owner != null }.map { it.owner to it.name })
    }

    @Test
    fun renamingATypeRenamesItAsTheFunctionsOfEachPlaceDo() {
        val withoutKotlin = types.map { it.withoutKotlin() }
        types.forEach { renamed ->
            withoutKotlin.forEach { type ->
                val expected = type.withOtherActorTypeRenamed(renamed.name, NEW_NAME).withManagerRenamed(renamed.name, NEW_NAME)
                assertEquals(expected, type.withNames { if (it.kind == NamedKind.TYPE && it.name == renamed.name) NEW_NAME else it.name }, "${renamed.name} in ${type.name}")
            }
        }
    }

    @Test
    fun renamingATimerOrAStateRenamesItAsTheFunctionsOfEachPlaceDo() = types.map { it.withoutKotlin() }.forEach { type ->
        type.timerNames.forEach { timer ->
            assertEquals(type.withTimerRenamed(timer, "renamed"), type.withNames { if (it.kind == NamedKind.TIMER && it.name == timer) "renamed" else it.name })
        }
        type.usedStateNames.filter { it.isNotEmpty() }.forEach { state ->
            assertEquals(
                type.withStateRenamed(state, "renamed"),
                type.withNames { if (it.kind == NamedKind.STATE && it.name == state && (it.owner == null || it.owner == type.name)) "renamed" else it.name },
            )
        }
    }

    private fun BlockTypeDefinition.withoutKotlin() = withEvents(events.map { event -> event.copy(blocks = event.blocks.filter { it !is BlockDefinition.Kotlin }) })
        .let { if (it is ManagerTypeDefinition) it.copy(kotlinUi = null) else it }

    private companion object {
        const val NEW_NAME = "Renamed"
    }
}

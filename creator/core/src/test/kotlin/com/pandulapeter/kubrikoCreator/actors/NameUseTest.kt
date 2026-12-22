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
    fun aRenameLeavesNoUseOfTheOldNameAndIsUndoneByRenamingBack() = types.forEach { type ->
        type.nameUses.distinctBy { it.kind to it.name }.forEach { use ->
            val newName = if (use.kind == NamedKind.TYPE) NEW_NAME else NEW_NAME.lowercase()
            val renamed = type.withNames(renaming(use.kind, use.name, newName))
            assertTrue(renamed.nameUses.none { it.kind == use.kind && it.name == use.name }, "$use in ${type.name}")
            assertEquals(type.nameUses.size, renamed.nameUses.size)
            assertEquals(type, renamed.withNames(renaming(use.kind, newName, use.name)), "$use in ${type.name}")
        }
    }

    @Test
    fun aNameAFieldKeepsUnusedFollowsARenameButIsNoUse() {
        val block = BlockDefinition.SendEvent("shout", to = EventReceivers.EVERYONE, actorType = "Orc")
        assertTrue(block.nameUses.none { it.kind == NamedKind.TYPE })
        assertEquals(block.copy(actorType = NEW_NAME), block.withNames(renaming(NamedKind.TYPE, "Orc", NEW_NAME)))
    }

    private companion object {
        const val NEW_NAME = "Renamed"
    }
}

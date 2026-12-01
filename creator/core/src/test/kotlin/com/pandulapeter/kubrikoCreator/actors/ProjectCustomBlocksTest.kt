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

class ProjectCustomBlocksTest {
    private val wobble = EventDefinition(EventType.CUSTOM_BLOCK, name = "wobble", blocks = listOf(BlockDefinition.Log("wobble")))
    private val explode = EventDefinition(EventType.CUSTOM_BLOCK, name = "explode", blocks = listOf(BlockDefinition.CallBlock("wobble")))
    private val unused = EventDefinition(EventType.CUSTOM_BLOCK, name = "unused")
    private val blocks = listOf(explode, wobble, unused)
    private val callsExplode = EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.CallBlock("explode")))

    private fun customBlocksOf(types: List<BlockTypeDefinition>, name: String) = types.single { it.name == name }.customBlocks.map { it.name }

    @Test
    fun aTypeDeclaresWhatItCallsAndWhatThatCalls() {
        val types = ProjectCustomBlocks.mergedInto(listOf(ActorTypeDefinition("Enemy", events = listOf(callsExplode)), ActorTypeDefinition("Wall"), ManagerTypeDefinition("Game", events = listOf(callsExplode))), blocks)
        assertEquals(listOf("explode", "wobble"), customBlocksOf(types, "Enemy"))
        assertEquals(emptyList(), customBlocksOf(types, "Wall"))
        assertEquals(emptyList(), customBlocksOf(types, "Game"), "Manager types don't take them.")
    }

    @Test
    fun aTypesOwnOrInheritedCustomBlockOfTheSameNameIsKeptAndAChildUsesItsParentsCopy() {
        val ownWobble = wobble.copy(blocks = listOf(BlockDefinition.Log("mine")))
        val types = ProjectCustomBlocks.mergedInto(
            listOf(
                ActorTypeDefinition("Enemy", events = listOf(callsExplode, ownWobble)),
                ActorTypeDefinition("Bat", parent = "Enemy", events = listOf(callsExplode)),
                ActorTypeDefinition("Owl", parent = "Bat", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.CallBlock("wobble"))))),
            ),
            blocks,
        )
        assertEquals(listOf("wobble", "explode"), customBlocksOf(types, "Enemy"))
        assertEquals(ownWobble, types.single { it.name == "Enemy" }.customBlocks.first())
        assertEquals(emptyList(), customBlocksOf(types, "Bat"))
        assertEquals(emptyList(), customBlocksOf(types, "Owl"))
    }
}

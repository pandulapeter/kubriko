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
import kotlin.test.assertNull

class BlockSectionsTest {
    private val scope = BlockScope("Bomb", actorTypeNames = listOf("Bomb", "Enemy", "Wall"), otherActor = OtherActor("Wall"))
    private val withEnemies = BlockDefinition.WithActors("Enemy")

    private fun othersOf(vararg blocks: BlockDefinition) = scope.scopesOf(blocks.toList()).map { it.otherActor?.actorType }

    @Test
    fun theBlocksOfASectionHaveTheActorItRunsForAsTheirOtherOne() {
        assertEquals(listOf("Wall", "Wall", "Enemy", "Wall", "Wall"), othersOf(BlockDefinition.Stop(), withEnemies, BlockDefinition.Stop(), BlockDefinition.End, BlockDefinition.Stop()))
    }

    @Test
    fun anIfInASectionKeepsItsOtherActorAndASectionInItHasItsOwn() {
        assertEquals(
            listOf("Wall", "Enemy", "Enemy", "Enemy", "Bomb", "Enemy", "Enemy", "Wall"),
            othersOf(withEnemies, BlockDefinition.If(), BlockDefinition.Else, BlockDefinition.WithActors("Bomb"), BlockDefinition.Stop(), BlockDefinition.End, BlockDefinition.End, BlockDefinition.End),
        )
    }

    @Test
    fun aSectionWithoutAnActorTypeHasNoOtherActor() {
        assertEquals(listOf("Wall", null, "Wall"), othersOf(BlockDefinition.WithActors(), BlockDefinition.Stop(), BlockDefinition.End))
    }

    @Test
    fun aBlockAboutTheOtherActorGoesLastWhereThereIsOneOrIntoTheLastSectionWithOne() {
        val blocks = listOf(withEnemies, BlockDefinition.End, BlockDefinition.WithActors("Wall"), BlockDefinition.Stop(), BlockDefinition.End, BlockDefinition.WithActors(), BlockDefinition.End)
        assertEquals(blocks.size, scope.indexWithOther(blocks))
        val withoutOther = scope.copy(otherActor = null)
        assertEquals(4, withoutOther.indexWithOther(blocks))
        assertEquals(2, withoutOther.indexWithOther(listOf(withEnemies, BlockDefinition.Stop())), "A section without an end Block runs to the end.")
        assertNull(withoutOther.indexWithOther(listOf(BlockDefinition.Stop())))
    }
}

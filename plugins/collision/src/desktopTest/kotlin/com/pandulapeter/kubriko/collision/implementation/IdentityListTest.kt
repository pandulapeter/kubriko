/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.collision.implementation

import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class IdentityListTest {

    private data class Coin(val column: Int)

    @Test
    fun equalsAnotherOneOnlyWithTheSameInstances() {
        val coin = Coin(1)

        assertEquals(IdentityList(persistentListOf(coin)), IdentityList(persistentListOf(coin)))
        assertNotEquals(IdentityList(persistentListOf(coin)), IdentityList(persistentListOf(Coin(1))))
        assertNotEquals(IdentityList(persistentListOf(coin)), IdentityList(persistentListOf(coin, coin)))
    }

    @Test
    fun isLikeAnyListToOtherLists() {
        val list = IdentityList(persistentListOf(Coin(1), Coin(2)))
        val other = listOf(Coin(1), Coin(2))

        assertEquals<List<Coin>>(other, list)
        assertEquals<List<Coin>>(list, other)
        assertEquals(other.hashCode(), list.hashCode())
        assertEquals(other.toString(), list.toString())
    }
}

/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.persistence.implementation

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class SharedStorageNamesTest {

    @Test
    fun everyValueOfEveryFileHasANameOfItsOwn() {
        val random = Random(1)
        val values = buildSet {
            add("game" to "level_score")
            add("game_level" to "score")
            add("a/b" to "c")
            add("a" to "b/c")
            repeat(20_000) { add(random.nextStorageName() to random.nextStorageName()) }
        }

        val names = values.mapTo(mutableSetOf()) { (fileName, key) -> sharedStorageName(fileName, key) }

        assertEquals(values.size, names.size)
        values.forEach { (fileName, key) ->
            assertEquals(false, legacySharedStorageName(fileName, key) in names)
            assertEquals(false, key.unlessSharedStorageName() in names)
        }
    }

    @Test
    fun theOlderNameIsTheOneOlderVersionsUsed() {
        assertEquals("game_level_score", legacySharedStorageName("game", "level_score"))
        assertNotEquals(sharedStorageName("game", "level_score"), legacySharedStorageName("game", "level_score"))
    }
}

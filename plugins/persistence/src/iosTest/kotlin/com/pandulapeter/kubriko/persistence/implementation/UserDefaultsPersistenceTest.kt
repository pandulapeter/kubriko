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

import platform.Foundation.NSUserDefaults
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Writes to the simulator's real user defaults and reads them back through a manager made anew, as after a restart of the game. */
class UserDefaultsPersistenceTest {
    private val preferences = NSUserDefaults.standardUserDefaults
    private val namesBefore = preferences.dictionaryRepresentation().keys

    @AfterTest
    fun clearStorage() = (preferences.dictionaryRepresentation().keys - namesBefore).forEach { preferences.removeObjectForKey(it as String) }

    @Test
    fun filesWhoseNamesOverlapAreApart() {
        composedKeyValuePersistenceManager("game").putInt("level_score", 1)
        composedKeyValuePersistenceManager("game_level").putInt("score", 2)

        assertEquals(1, composedKeyValuePersistenceManager("game").getInt("level_score", 0))
        assertEquals(2, composedKeyValuePersistenceManager("game_level").getInt("score", 0))
    }

    @Test
    fun filesAreApart() = repeat(20) { seed ->
        checkFilesAreApart(seed, areBareKeysRead = true) { name, value ->
            when (value) {
                is Boolean -> preferences.setBool(value, name)
                is Int -> preferences.setInteger(value.toLong(), name)
                is Float -> preferences.setFloat(value, name)
                else -> preferences.setObject(value, forKey = name)
            }
        }
        clearStorage()
    }

    @Test
    fun whatAnOlderVersionSavedIsReadUntilItIsSavedAgain() {
        preferences.setBool(true, "game_boolean")
        preferences.setInteger(7, "game_int")
        preferences.setFloat(0.1f, "game_float")
        preferences.setObject("saved", forKey = "game_string")
        preferences.setObject("3,4", forKey = "game_generic")

        checkOlderVersionIsUpgraded("game")

        assertEquals(true, preferences.boolForKey("game_boolean"))
        assertEquals(7L, preferences.integerForKey("game_int"))
        assertEquals(0.1f, preferences.floatForKey("game_float"))
        assertEquals("saved", preferences.stringForKey("game_string"))
        assertEquals("3,4", preferences.stringForKey("game_generic"))
    }

    @Test
    fun aStringOfTheOldestVersionsIsReadUnderItsBareKey() {
        preferences.setObject("bare", forKey = "playerName")

        assertEquals("bare", composedKeyValuePersistenceManager("game").getStringOrNull("playerName"))

        composedKeyValuePersistenceManager("game").putString("playerName", "")

        assertEquals("", composedKeyValuePersistenceManager("game").getStringOrNull("playerName"))
        assertEquals("bare", preferences.stringForKey("playerName"))
    }

    @Test
    fun aDefaultIsNotLeftBehindAsAValue() {
        assertEquals(5, composedKeyValuePersistenceManager("game").getInt("missing", 5))

        assertEquals(6, composedKeyValuePersistenceManager("game").getInt("missing", 6))
        assertNull(preferences.objectForKey("game_missing"))
    }
}

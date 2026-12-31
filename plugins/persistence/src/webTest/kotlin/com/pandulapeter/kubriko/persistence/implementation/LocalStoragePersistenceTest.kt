/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(org.jetbrains.skiko.InternalSkikoApi::class, kotlin.wasm.unsafe.UnsafeWasmMemoryApi::class, kotlin.js.ExperimentalWasmJsInterop::class)

package com.pandulapeter.kubriko.persistence.implementation

import kotlinx.browser.localStorage
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Writes to the browser's real storage and reads it back through a manager made anew, as after a reload of the page. */
class LocalStoragePersistenceTest {

    @AfterTest
    fun clearStorage() = localStorage.clear()

    @Test
    fun numbersComeBackExactly() {
        val random = Random(3)
        val special = listOf(0f, -0f, Float.NaN, Float.MIN_VALUE, Float.MAX_VALUE, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)
        val floats = special + List(5_000) { Float.fromBits(random.nextInt()) }
        val ints = listOf(0, Int.MIN_VALUE, Int.MAX_VALUE) + List(5_000) { random.nextInt() }
        val saved = composedKeyValuePersistenceManager("numbers")
        val loaded = composedKeyValuePersistenceManager("numbers")

        floats.forEach { value ->
            saved.putFloat("float", value)
            // NaN has many bit patterns, which toBits() treats as one.
            assertEquals(value.toBits(), loaded.getFloat("float", 123f).toBits(), "$value")
        }
        ints.forEach { value ->
            saved.putInt("int", value)
            assertEquals(value, loaded.getInt("int", 123))
        }
    }

    @Test
    fun textsAndBooleansComeBackExactly() {
        val saved = composedKeyValuePersistenceManager("texts")
        val loaded = composedKeyValuePersistenceManager("texts")

        listOf("", "true", "0", "Árvíztűrő 😀\u0000\n\r\t\"\\", "\uD83D", "x".repeat(1_000_000)).forEach { value ->
            saved.putString("text", value)
            assertTrue(loaded.getString("text", "default") == value, "A text of ${value.length} characters came back differently.")
        }
        listOf(true, false).forEach { value ->
            saved.putBoolean("boolean", value)
            assertEquals(value, loaded.getBoolean("boolean", !value))
        }
    }

    @Test
    fun whatWasNeverSavedIsTheDefault() {
        val manager = composedKeyValuePersistenceManager("empty")

        assertEquals(4, manager.getInt("missing", 4))
        assertEquals(0.5f, manager.getFloat("missing", 0.5f))
        assertEquals("default", manager.getString("missing", "default"))
        assertTrue(manager.getBoolean("missing", true))
        assertNull(manager.getStringOrNull("missing"))
    }

    @Test
    fun filesWhoseNamesOverlapAreApart() {
        composedKeyValuePersistenceManager("game").putInt("level_score", 1)
        composedKeyValuePersistenceManager("game_level").putInt("score", 2)

        assertEquals(1, composedKeyValuePersistenceManager("game").getInt("level_score", 0))
        assertEquals(2, composedKeyValuePersistenceManager("game_level").getInt("score", 0))
    }

    @Test
    fun filesAreApart() = repeat(20) { seed ->
        checkFilesAreApart(seed, areBareKeysRead = false) { name, value -> localStorage.setItem(name, value.toString()) }
        localStorage.clear()
    }

    @Test
    fun whatAnOlderVersionSavedIsReadUntilItIsSavedAgain() {
        val olderEntries = mapOf(
            "game_boolean" to "true",
            "game_int" to "7",
            "game_float" to "0.1",
            "game_string" to "saved",
            "game_generic" to "3,4",
        )
        olderEntries.forEach { (name, value) -> localStorage.setItem(name, value) }

        checkOlderVersionIsUpgraded("game")

        olderEntries.forEach { (name, value) -> assertEquals(value, localStorage.getItem(name)) }
    }

    @Test
    fun anOlderEntryTheQuotaHasNoRoomBesideMakesWay() {
        localStorage.setItem("game_world", "a".repeat(3_000_000))
        val changed = "b".repeat(3_000_000)

        composedKeyValuePersistenceManager("game").putString("world", changed)

        assertTrue(composedKeyValuePersistenceManager("game").getStringOrNull("world") == changed, "The new value was not saved.")
        assertTrue(localStorage.getItem("game_world") == null, "The older entry is still there.")
    }

    @Test
    fun anotherValuesReplacedOlderEntryMakesWayToo() {
        val world = "a".repeat(2_400_000)
        val changed = "b".repeat(1_000_000)
        localStorage.setItem("game_world", world)
        localStorage.setItem("game_notLoadedYet", "older")
        localStorage.setItem("other_world", "other")
        composedKeyValuePersistenceManager("game").putString("world", world)
        composedKeyValuePersistenceManager("other").putString("world", "other")

        composedKeyValuePersistenceManager("game").putString("notes", changed)

        assertTrue(composedKeyValuePersistenceManager("game").getStringOrNull("notes") == changed, "The new value was not saved.")
        assertTrue(localStorage.getItem("game_world") == null, "The older entry is still there.")
        assertTrue(composedKeyValuePersistenceManager("game").getStringOrNull("world") == world, "The other value is lost.")
        assertEquals("older", composedKeyValuePersistenceManager("game").getStringOrNull("notLoadedYet"))
        assertEquals("other", localStorage.getItem("other_world"))
    }

    @Test
    fun olderEntriesAreKeptIfTheNewValueNeverFits() {
        localStorage.setItem("game_world", "saved")
        localStorage.setItem("game_notes", "older")
        composedKeyValuePersistenceManager("game").putString("notes", "newer")

        assertFails { composedKeyValuePersistenceManager("game").putString("world", "b".repeat(20_000_000)) }

        assertEquals("saved", composedKeyValuePersistenceManager("game").getStringOrNull("world"))
        assertEquals("older", localStorage.getItem("game_notes"))
        assertEquals("newer", composedKeyValuePersistenceManager("game").getStringOrNull("notes"))
    }
}

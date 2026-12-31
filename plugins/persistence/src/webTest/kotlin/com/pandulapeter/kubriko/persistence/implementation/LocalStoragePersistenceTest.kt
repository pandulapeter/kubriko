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

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import kotlinx.browser.localStorage
import kotlinx.coroutines.Dispatchers
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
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
        val saved = managerOf("numbers")
        val loaded = managerOf("numbers")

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
        val saved = managerOf("texts")
        val loaded = managerOf("texts")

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
        val manager = managerOf("empty")

        assertEquals(4, manager.getInt("missing", 4))
        assertEquals(0.5f, manager.getFloat("missing", 0.5f))
        assertEquals("default", manager.getString("missing", "default"))
        assertTrue(manager.getBoolean("missing", true))
        assertNull(manager.getStringOrNull("missing"))
    }

    private fun managerOf(fileName: String): KeyValuePersistenceManager {
        var manager: KeyValuePersistenceManager? = null
        val composition = Composition(NodelessApplier(), Recomposer(Dispatchers.Default))
        composition.setContent { manager = createKeyValuePersistenceManager(fileName) }
        composition.dispose()
        return checkNotNull(manager)
    }

    private class NodelessApplier : AbstractApplier<Unit>(Unit) {
        override fun insertBottomUp(index: Int, instance: Unit) = Unit

        override fun insertTopDown(index: Int, instance: Unit) = Unit

        override fun move(from: Int, to: Int, count: Int) = Unit

        override fun remove(index: Int, count: Int) = Unit

        override fun onClear() = Unit
    }
}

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
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val nameParts = listOf("_", "/", "a", "game", "level", "1", "1/a/", "kubriko/")

/** A file name or key of up to four parts, an empty one included. */
internal fun Random.nextStorageName() = List(nextInt(5)) { nameParts.random(this) }.joinToString("")

/**
 * What only the web and iOS can run, whose files all share one storage: random values of every type saved and read in random files, against
 * a map for each file. The storage has to be empty.
 */
internal fun checkFilesAreApart(seed: Int) {
    val random = Random(seed)
    val fileNames = (List(6) { random.nextStorageName() } + listOf("game", "game_level", "game/level")).distinct()
    val keys = (List(6) { random.nextStorageName() } + listOf("level_score", "level/score", "score")).distinct()
    val managers = fileNames.associateWith { composedKeyValuePersistenceManager(it) }
    val expected = fileNames.associateWith { mutableMapOf<String, Any>() }

    repeat(200) {
        val fileName = fileNames.random(random)
        val key = keys.random(random)
        expected.getValue(fileName)[key] = managers.getValue(fileName).putRandomValue(key, random)
    }

    fileNames.forEach { fileName ->
        val manager = composedKeyValuePersistenceManager(fileName)
        keys.forEach { key ->
            manager.assertHolds(key, expected.getValue(fileName)[key], "Seed $seed, file \"$fileName\", key \"$key\"")
        }
    }
}

/** Expects a file with one value of each type, under the older version's names, and that each is saved again apart from them. */
internal fun checkOlderVersionIsUpgraded(fileName: String) {
    fun wrappers() = listOf(
        PersistedPropertyWrapper.Boolean("boolean", false) to true,
        PersistedPropertyWrapper.Int("int", 0) to 7,
        PersistedPropertyWrapper.Float("float", 0f) to 0.1f,
        PersistedPropertyWrapper.String("string", "default") to "saved",
        PersistedPropertyWrapper.Generic("generic", emptyList(), { it.joinToString(",") }, { it.split(",").map(String::toInt) }) to listOf(3, 4),
    )
    repeat(2) {
        val storage = composedKeyValuePersistenceManager(fileName)
        wrappers().forEach { (wrapper, saved) ->
            assertTrue(wrapper.load(storage), wrapper.key)
            assertEquals<Any?>(saved, wrapper.flow.value, wrapper.key)
            assertTrue(wrapper.save(storage), wrapper.key)
        }
    }
    composedKeyValuePersistenceManager(fileName).run {
        putBoolean("boolean", false)
        putInt("int", 0)
        putFloat("float", 0f)
        putString("string", "")
        putString("generic", "")
    }
    composedKeyValuePersistenceManager(fileName).run {
        assertHolds("boolean", false, "boolean")
        assertHolds("int", 0, "int")
        assertHolds("float", 0f, "float")
        assertHolds("string", "", "string")
        assertHolds("generic", "", "generic")
    }
}

private fun KeyValuePersistenceManager.putRandomValue(key: String, random: Random): Any = when (random.nextInt(4)) {
    0 -> random.nextBoolean().also { putBoolean(key, it) }
    1 -> random.nextInt().also { putInt(key, it) }
    2 -> random.nextFloat().also { putFloat(key, it) }
    else -> random.nextStorageName().also { putString(key, it) }
}

private fun KeyValuePersistenceManager.assertHolds(key: String, value: Any?, message: String) = when (value) {
    is Boolean -> assertEquals(value, getBoolean(key, !value), message)

    is Int -> assertEquals(value, getInt(key, value + 1), message)

    is Float -> assertEquals(value, getFloat(key, value + 1f), message)

    is String -> {
        assertEquals(value, getString(key, "$value default"), message)
        assertEquals(value, getStringOrNull(key), message)
    }

    else -> {
        assertEquals(listOf(true, false), listOf(getBoolean(key, true), getBoolean(key, false)), message)
        assertEquals(5, getInt(key, 5), message)
        assertEquals(0.5f, getFloat(key, 0.5f), message)
        assertEquals("default", getString(key, "default"), message)
        assertNull(getStringOrNull(key), message)
    }
}

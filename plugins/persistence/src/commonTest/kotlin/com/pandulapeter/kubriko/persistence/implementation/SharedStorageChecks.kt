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
import kotlin.test.assertTrue

private val nameParts = listOf("_", "/", "a", "game", "level", "1", "1/a/", "kubriko/")

/** A file name or key of up to four parts, an empty one included. */
internal fun Random.nextStorageName() = List(nextInt(5)) { nameParts.random(this) }.joinToString("")

/** File names, some of which overlap with others through [nextStorageKeys] in the names of older versions. */
internal fun Random.nextStorageFileNames() = (List(6) { nextStorageName() } + listOf("game", "game_level", "game/level")).distinct()

internal fun Random.nextStorageKeys() = (List(6) { nextStorageName() } + listOf("level_score", "level/score", "score")).distinct()

/**
 * What only the web and iOS can run, whose files all share one storage: random values of every type loaded and saved in random files. Each
 * file has to load what it saved last, or, before it saved the key itself, what an older version would have loaded from the entries it left
 * behind. The storage has to be empty.
 *
 * @param areBareKeysRead Whether a string is looked up under its bare key at last.
 * @param saveAsOlderVersion Stores a value under exactly this name.
 */
internal fun checkFilesAreApart(seed: Int, areBareKeysRead: Boolean, saveAsOlderVersion: (name: String, value: Any) -> Unit) {
    val random = Random(seed)
    val fileNames = random.nextStorageFileNames()
    val keys = random.nextStorageKeys()

    // Values that share an older name are of one type, and those named like a key are strings, the only type looked up under it.
    fun nextValueOf(olderName: String): Any = when (if (olderName in keys) 3 else olderName.hashCode().mod(4)) {
        0 -> random.nextBoolean()
        1 -> random.nextInt()
        2 -> random.nextFloat()
        else -> random.nextStorageName()
    }

    val olderNames = fileNames.flatMap { fileName -> keys.map { "${fileName}_$it" } } + if (areBareKeysRead) keys else emptyList()
    // An older name that starts like a current one, which takes a file name with a slash, is not read.
    val olderValues = olderNames.distinct()
        .filter { it.isNotEmpty() && !it.startsWith("kubriko/") && random.nextBoolean() }
        .associateWith { nextValueOf(it) }
    olderValues.forEach { (name, value) -> saveAsOlderVersion(name, value) }
    val savedValues = fileNames.associateWith { mutableMapOf<String, Any>() }

    fun load(fileName: String, key: String): Any {
        val olderName = "${fileName}_$key"
        val default = nextValueOf(olderName)
        val expected = savedValues.getValue(fileName)[key]
            ?: olderValues[olderName]
            ?: olderValues[key].takeIf { areBareKeysRead && default is String }
        val message = "Seed $seed, file \"$fileName\", key \"$key\""
        val storage = composedKeyValuePersistenceManager(fileName)
        if (default is String) assertEquals(expected, storage.getStringOrNull(key), message)
        return storage.get(key, default).also { assertEquals(expected ?: default, it, message) }
    }

    repeat(200) {
        val fileName = fileNames.random(random)
        val key = keys.random(random)
        val loadedValue = load(fileName, key)
        val savedValue = if (random.nextBoolean()) loadedValue else nextValueOf("${fileName}_$key")
        composedKeyValuePersistenceManager(fileName).put(key, savedValue)
        savedValues.getValue(fileName)[key] = savedValue
    }
    fileNames.forEach { fileName -> keys.forEach { load(fileName, it) } }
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
        assertEquals(false, getBoolean("boolean", true))
        assertEquals(0, getInt("int", 1))
        assertEquals(0f, getFloat("float", 1f))
        assertEquals("", getString("string", "default"))
        assertEquals("", getStringOrNull("generic"))
    }
}

private fun KeyValuePersistenceManager.get(key: String, defaultValue: Any): Any = when (defaultValue) {
    is Boolean -> getBoolean(key, defaultValue)
    is Int -> getInt(key, defaultValue)
    is Float -> getFloat(key, defaultValue)
    else -> getString(key, defaultValue as String)
}

private fun KeyValuePersistenceManager.put(key: String, value: Any) = when (value) {
    is Boolean -> putBoolean(key, value)
    is Int -> putInt(key, value)
    is Float -> putFloat(key, value)
    else -> putString(key, value as String)
}

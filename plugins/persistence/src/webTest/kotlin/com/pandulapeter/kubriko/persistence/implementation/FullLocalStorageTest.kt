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

import kotlinx.browser.localStorage
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Loads and saves large values at random in a storage older versions left nearly full. Only a write that doesn't fit may remove older
 * entries, only those its file has replaced, and those another file may still need only if nothing else is left.
 */
class FullLocalStorageTest {
    private var makingWayCount = 0
    private var refusalCount = 0

    @AfterTest
    fun clearStorage() = localStorage.clear()

    @Test
    fun onlyWhatAFileHasReplacedMakesWay() {
        repeat(15) { seed ->
            checkFullStorage(seed)
            localStorage.clear()
        }

        assertTrue(makingWayCount > 0 && refusalCount > 0, "Older entries made way $makingWayCount times, and $refusalCount values were refused.")
    }

    private fun checkFullStorage(seed: Int) {
        val random = Random(seed)
        val fileNames = random.nextStorageFileNames()
        val keys = random.nextStorageKeys()
        val olderValues = mutableMapOf<String, String>()
        val savedValues = fileNames.associateWith { mutableMapOf<String, String>() }
        fileNames.flatMap { fileName -> keys.map { "${fileName}_$it" } }.distinct().filterNot { it.startsWith("kubriko/") }.shuffled(random).forEach { name ->
            val value = random.nextLargeValue()
            if (sizeOf(olderValues) + name.length + value.length < CERTAIN_ROOM) {
                localStorage.setItem(name, value)
                olderValues[name] = value
            }
        }

        fun load(fileName: String, key: String): String? {
            val value = composedKeyValuePersistenceManager(fileName).getStringOrNull(key)
            val expected = savedValues.getValue(fileName)[key] ?: olderValues["${fileName}_$key"]
            assertTrue(value == expected, "Seed $seed, file \"$fileName\", key \"$key\": loaded ${value.summary()} instead of ${expected.summary()}.")
            return value
        }

        repeat(60) {
            val fileName = fileNames.random(random)
            val key = keys.random(random)
            val loadedValue = load(fileName, key)
            val value = loadedValue?.takeIf { random.nextBoolean() } ?: random.nextLargeValue()
            val fileValues = savedValues.getValue(fileName)
            val currentName = sharedStorageName(fileName, key)
            val currentSize = savedValues.entries.sumOf { (name, values) -> sizeOf(values.mapKeys { sharedStorageName(name, it.key) }) }
            val sizeOfRest = currentSize - (fileValues[key]?.let { currentName.length + it.length } ?: 0) + currentName.length + value.length
            val replacedNames = (fileValues.keys + key).map { "${fileName}_$it" }.filter { it in olderValues }

            val isSaved = runCatching { composedKeyValuePersistenceManager(fileName).putString(key, value) }.isSuccess

            val storedNames = List(localStorage.length) { localStorage.key(it) }.filterNotNull().toSet()
            val removedNames = olderValues.keys - storedNames
            val message = "Seed $seed, file \"$fileName\", key \"$key\", removed $removedNames"
            if (isSaved) {
                fileValues[key] = value
                assertTrue(replacedNames.containsAll(removedNames), message)
                if (removedNames.isNotEmpty()) {
                    makingWayCount++
                    assertTrue(sizeOfRest + sizeOf(olderValues) > CERTAIN_ROOM, message)
                }
                if (removedNames.any { it.canBeAnotherFiles() }) assertTrue((replacedNames - removedNames).all { it.canBeAnotherFiles() }, message)
                olderValues -= removedNames
            } else {
                refusalCount++
                assertEquals(emptySet(), removedNames, message)
                assertTrue(sizeOfRest + sizeOf(olderValues - replacedNames.toSet()) > CERTAIN_ROOM, message)
            }
        }
        fileNames.forEach { fileName -> keys.forEach { load(fileName, it) } }
    }

    private fun Random.nextLargeValue() = "${nextInt()}".padEnd(nextInt(400_000), 'x')

    private fun String.canBeAnotherFiles() = indexOf('_') != lastIndexOf('_')

    private fun String?.summary() = this?.let { "${it.length} characters from \"${it.take(12)}\"" }

    private fun sizeOf(entries: Map<String, String>) = entries.entries.sumOf { (name, value) -> name.length + value.length }

    private companion object {
        /** Somewhat less than the 5,242,880 characters Chrome allows an origin. */
        const val CERTAIN_ROOM = 5_200_000
    }
}

/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.persistence.implementation

import androidx.compose.runtime.Composable
import kotlinx.browser.localStorage

@Composable
internal actual fun createKeyValuePersistenceManager(fileName: String) = object : KeyValuePersistenceManager {

    private val preferences by lazy { localStorage }

    override fun getBoolean(key: String, defaultValue: Boolean) = when (read(key)) {
        null, "" -> defaultValue
        "true", "TRUE", "True", "1" -> true
        else -> false
    }

    override fun putBoolean(key: String, value: Boolean) = write(key, if (value) "true" else "false")

    override fun getInt(key: String, defaultValue: Int) = read(key)?.toIntOrNull() ?: defaultValue

    override fun putInt(key: String, value: Int) = write(key, value.toString())

    override fun getFloat(key: String, defaultValue: Float) = read(key)?.toFloatOrNull() ?: defaultValue

    override fun putFloat(key: String, value: Float) = write(key, value.toString())

    override fun getString(key: String, defaultValue: String) = read(key) ?: defaultValue

    override fun getStringOrNull(key: String): String? = read(key)

    override fun putString(key: String, value: String) = write(key, value)

    private fun read(key: String) = preferences.getItem(sharedStorageName(fileName, key))
        ?: legacySharedStorageName(fileName, key)?.let { preferences.getItem(it) }

    /**
     * Older entries stay, since they may be another file's, unless the quota has no room beside them: then they make way one by one, and are
     * all put back if the value never fits.
     */
    private fun write(key: String, value: String) {
        val replacedNames by lazy { replacedLegacyNames(key).iterator() }
        val removedEntries = mutableListOf<Pair<String, String>>()
        while (true) {
            try {
                return preferences.setItem(sharedStorageName(fileName, key), value)
            } catch (throwable: Throwable) {
                if (!replacedNames.hasNext()) {
                    removedEntries.forEach { (name, removedValue) -> preferences.setItem(name, removedValue) }
                    throw throwable
                }
                val name = replacedNames.next()
                preferences.getItem(name)?.let { removedEntries.add(name to it) }
                preferences.removeItem(name)
            }
        }
    }

    /**
     * The older versions' names of [key], which is being written, and of the keys of this file that already have a current entry. Those with
     * several underscores come last, since only they can be another file's, which may not have loaded its value yet.
     */
    private fun replacedLegacyNames(key: String): List<String> {
        val prefix = sharedStorageName(fileName, "")
        val storedKeys = List(preferences.length) { preferences.key(it) }.mapNotNull { name -> name?.takeIf { it.startsWith(prefix) }?.removePrefix(prefix) }
        return (listOf(key) + storedKeys).distinct()
            .mapNotNull { legacySharedStorageName(fileName, it) }
            .filter { preferences.getItem(it) != null }
            .sortedBy { name -> name.count { it == '_' } > 1 }
    }
}

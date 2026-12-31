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
     * The older version's entry stays, since it may be another file's, unless the quota has no room for both. It is put back if the value
     * doesn't fit without it either.
     */
    private fun write(key: String, value: String) {
        val name = sharedStorageName(fileName, key)
        try {
            preferences.setItem(name, value)
        } catch (throwable: Throwable) {
            val legacyName = legacySharedStorageName(fileName, key) ?: throw throwable
            val legacyValue = preferences.getItem(legacyName) ?: throw throwable
            preferences.removeItem(legacyName)
            try {
                preferences.setItem(name, value)
            } catch (secondThrowable: Throwable) {
                preferences.setItem(legacyName, legacyValue)
                throw secondThrowable
            }
        }
    }
}

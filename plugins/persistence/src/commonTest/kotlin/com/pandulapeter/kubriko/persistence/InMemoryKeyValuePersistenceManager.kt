/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.persistence

import com.pandulapeter.kubriko.persistence.implementation.KeyValuePersistenceManager

/**
 * A storage that lasts as long as the test. [onGet] and [onPut] are called with the key before a value is read or stored,
 * so that a test can make something happen in the middle of a load or a save.
 */
internal class InMemoryKeyValuePersistenceManager(
    private val shouldThrowOnPut: Boolean = false,
    private val onGet: (key: String) -> Unit = {},
    private val onPut: (key: String) -> Unit = {},
) : KeyValuePersistenceManager {
    private val values = mutableMapOf<String, Any>()

    override fun getBoolean(key: String, defaultValue: Boolean) = get(key) as? Boolean ?: defaultValue

    override fun putBoolean(key: String, value: Boolean) = put(key, value)

    override fun getInt(key: String, defaultValue: Int) = get(key) as? Int ?: defaultValue

    override fun putInt(key: String, value: Int) = put(key, value)

    override fun getFloat(key: String, defaultValue: Float) = get(key) as? Float ?: defaultValue

    override fun putFloat(key: String, value: Float) = put(key, value)

    override fun getString(key: String, defaultValue: String) = getStringOrNull(key) ?: defaultValue

    override fun getStringOrNull(key: String) = get(key) as? String

    override fun putString(key: String, value: String) = put(key, value)

    private fun get(key: String): Any? {
        onGet(key)
        return values[key]
    }

    private fun put(key: String, value: Any) {
        if (shouldThrowOnPut) throw IllegalStateException("Storage refused \"$key\"")
        onPut(key)
        values[key] = value
    }
}

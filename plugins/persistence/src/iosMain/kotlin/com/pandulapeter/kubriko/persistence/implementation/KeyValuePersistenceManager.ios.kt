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
import platform.Foundation.NSUserDefaults

@Composable
internal actual fun createKeyValuePersistenceManager(fileName: String) = object : KeyValuePersistenceManager {

    private val preferences by lazy { NSUserDefaults.standardUserDefaults }

    override fun getBoolean(key: String, defaultValue: Boolean) = storedNameOf(key)?.let { preferences.boolForKey(it) } ?: defaultValue

    override fun putBoolean(key: String, value: Boolean) = preferences.setBool(value, sharedStorageName(fileName, key))

    override fun getInt(key: String, defaultValue: Int) = storedNameOf(key)?.let { preferences.integerForKey(it).toInt() } ?: defaultValue

    override fun putInt(key: String, value: Int) = preferences.setInteger(value.toLong(), sharedStorageName(fileName, key))

    override fun getFloat(key: String, defaultValue: Float) = storedNameOf(key)?.let { preferences.floatForKey(it) } ?: defaultValue

    override fun putFloat(key: String, value: Float) = preferences.setFloat(value, sharedStorageName(fileName, key))

    override fun getString(key: String, defaultValue: String) = getStringOrNull(key) ?: defaultValue

    /**
     * The oldest versions saved strings under the bare key. No older entry is ever deleted, since it may be another file's or the host
     * app's.
     */
    override fun getStringOrNull(key: String) = preferences.stringForKey(sharedStorageName(fileName, key))
        ?: legacySharedStorageName(fileName, key)?.let { preferences.stringForKey(it) }
        ?: key.unlessSharedStorageName()?.let { preferences.stringForKey(it) }

    override fun putString(key: String, value: String) = preferences.setObject(value, forKey = sharedStorageName(fileName, key))

    /** The name [key] has a value under, the older version's if there is no current one yet. */
    private fun storedNameOf(key: String) = sharedStorageName(fileName, key).takeIf { preferences.objectForKey(it) != null }
        ?: legacySharedStorageName(fileName, key)?.takeIf { preferences.objectForKey(it) != null }
}

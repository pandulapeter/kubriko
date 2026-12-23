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

import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.concurrent.Volatile
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

@OptIn(ExperimentalAtomicApi::class)
internal sealed class PersistedPropertyWrapper<T>(
    val key: kotlin.String,
    protected val defaultValue: T,
) {
    val flow = MutableStateFlow(defaultValue)
    private val claimedStorage = AtomicReference<KeyValuePersistenceManager?>(null)

    @Volatile
    private var loadedStorage: KeyValuePersistenceManager? = null

    @Volatile
    private var savedValue: Any? = NothingSaved

    /** Returns true to exactly one caller for each storage, which is the one to [load] the value and to [save] its changes from then on. */
    fun claimFor(keyValuePersistenceManager: KeyValuePersistenceManager): kotlin.Boolean {
        val previous = claimedStorage.load()
        return previous !== keyValuePersistenceManager && claimedStorage.compareAndSet(previous, keyValuePersistenceManager)
    }

    /** Whether the value was loaded from this storage and has changed since it was last saved. */
    fun hasUnsavedChange(keyValuePersistenceManager: KeyValuePersistenceManager) =
        loadedStorage === keyValuePersistenceManager && flow.value !== savedValue

    /**
     * Replaces the value with the stored one, unless it is changed while that is being read. Never throws: on failure the value is left
     * unchanged (initially [defaultValue]), [onFailure] is called and `false` is returned.
     */
    fun load(
        keyValuePersistenceManager: KeyValuePersistenceManager,
        onFailure: (Throwable) -> Unit = {},
    ) = try {
        val valueBeforeReading = flow.value
        flow.compareAndSet(valueBeforeReading, readValue(keyValuePersistenceManager))
        true
    } catch (throwable: Throwable) {
        onFailure(throwable)
        false
    } finally {
        loadedStorage = keyValuePersistenceManager
    }

    /**
     * Stores the current value, again if it changed meanwhile: saves running on several threads finish in any order, and the storage has
     * to end up with the latest value. Never throws: on failure the storage is left as it was, [onFailure] is called and `false` is
     * returned.
     */
    fun save(
        keyValuePersistenceManager: KeyValuePersistenceManager,
        onFailure: (Throwable) -> Unit = {},
    ) = try {
        do {
            val value = flow.value
            writeValue(keyValuePersistenceManager, value)
            savedValue = value
        } while (flow.value !== value)
        true
    } catch (throwable: Throwable) {
        onFailure(throwable)
        false
    }

    protected abstract fun readValue(keyValuePersistenceManager: KeyValuePersistenceManager): T

    protected abstract fun writeValue(keyValuePersistenceManager: KeyValuePersistenceManager, value: T)

    /** What [savedValue] holds before the first save, told apart from every value (null included). */
    private object NothingSaved

    class Boolean(
        key: kotlin.String,
        defaultValue: kotlin.Boolean,
    ) : PersistedPropertyWrapper<kotlin.Boolean>(key, defaultValue) {

        override fun readValue(keyValuePersistenceManager: KeyValuePersistenceManager) = keyValuePersistenceManager.getBoolean(key, defaultValue)

        override fun writeValue(keyValuePersistenceManager: KeyValuePersistenceManager, value: kotlin.Boolean) = keyValuePersistenceManager.putBoolean(key, value)
    }

    class Int(
        key: kotlin.String,
        defaultValue: kotlin.Int,
    ) : PersistedPropertyWrapper<kotlin.Int>(key, defaultValue) {

        override fun readValue(keyValuePersistenceManager: KeyValuePersistenceManager) = keyValuePersistenceManager.getInt(key, defaultValue)

        override fun writeValue(keyValuePersistenceManager: KeyValuePersistenceManager, value: kotlin.Int) = keyValuePersistenceManager.putInt(key, value)
    }

    class Float(
        key: kotlin.String,
        defaultValue: kotlin.Float,
    ) : PersistedPropertyWrapper<kotlin.Float>(key, defaultValue) {

        override fun readValue(keyValuePersistenceManager: KeyValuePersistenceManager) = keyValuePersistenceManager.getFloat(key, defaultValue)

        override fun writeValue(keyValuePersistenceManager: KeyValuePersistenceManager, value: kotlin.Float) = keyValuePersistenceManager.putFloat(key, value)
    }

    class String(
        key: kotlin.String,
        defaultValue: kotlin.String,
    ) : PersistedPropertyWrapper<kotlin.String>(key, defaultValue) {

        override fun readValue(keyValuePersistenceManager: KeyValuePersistenceManager) = keyValuePersistenceManager.getString(key, defaultValue)

        override fun writeValue(keyValuePersistenceManager: KeyValuePersistenceManager, value: kotlin.String) = keyValuePersistenceManager.putString(key, value)
    }

    class Generic<T>(
        key: kotlin.String,
        defaultValue: T,
        private val serializer: (T) -> kotlin.String,
        private val deserializer: (kotlin.String) -> T?,
    ) : PersistedPropertyWrapper<T>(key, defaultValue) {

        override fun readValue(keyValuePersistenceManager: KeyValuePersistenceManager) =
            keyValuePersistenceManager.getStringOrNull(key)?.let(deserializer) ?: defaultValue

        override fun writeValue(keyValuePersistenceManager: KeyValuePersistenceManager, value: T) = keyValuePersistenceManager.putString(key, serializer(value))
    }
}

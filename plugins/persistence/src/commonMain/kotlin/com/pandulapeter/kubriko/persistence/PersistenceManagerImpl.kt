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

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import com.pandulapeter.kubriko.logger.Logger
import com.pandulapeter.kubriko.persistence.implementation.KeyValuePersistenceManager
import com.pandulapeter.kubriko.persistence.implementation.PersistedPropertyWrapper
import com.pandulapeter.kubriko.persistence.implementation.createKeyValuePersistenceManager
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlin.concurrent.Volatile

internal class PersistenceManagerImpl(
    private val fileName: String,
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : PersistenceManager(isLoggingEnabled, instanceNameForLogging) {

    @Volatile
    private var keyValuePersistenceManager: KeyValuePersistenceManager? = null
    private val wrappers = MutableStateFlow(persistentMapOf<String, PersistedPropertyWrapper<*>>())

    @Composable
    override fun Composable(windowInsets: WindowInsets) {
        if (keyValuePersistenceManager == null && isInitialized.value) {
            connect(createKeyValuePersistenceManager(fileName = fileName))
        }
    }

    /** Loads every value registered so far from [keyValuePersistenceManager], and has those registered from now on do so by themselves. */
    internal fun connect(keyValuePersistenceManager: KeyValuePersistenceManager) {
        this.keyValuePersistenceManager = keyValuePersistenceManager
        scope.launch(dispatcher) {
            wrappers.value.values.forEach { wrapper -> wrapper.connect(keyValuePersistenceManager) }
        }
    }

    override fun boolean(
        key: String,
        defaultValue: Boolean,
    ) = wrapperOf(key) { PersistedPropertyWrapper.Boolean(key, defaultValue) }.flow

    override fun int(
        key: String,
        defaultValue: Int,
    ) = wrapperOf(key) { PersistedPropertyWrapper.Int(key, defaultValue) }.flow

    override fun float(
        key: String,
        defaultValue: Float,
    ) = wrapperOf(key) { PersistedPropertyWrapper.Float(key, defaultValue) }.flow

    override fun string(
        key: String,
        defaultValue: String,
    ) = wrapperOf(key) { PersistedPropertyWrapper.String(key, defaultValue) }.flow

    @Suppress("UNCHECKED_CAST")
    override fun <T> generic(
        key: String,
        defaultValue: T,
        serializer: (T) -> String,
        deserializer: (String) -> T,
    ) = wrapperOf<PersistedPropertyWrapper.Generic<*>>(key) {
        PersistedPropertyWrapper.Generic(key, defaultValue, serializer, deserializer)
    }.flow as MutableStateFlow<T>

    /** The wrapper registered for [key], or a new one if there is none of this type. */
    private inline fun <reified W : PersistedPropertyWrapper<*>> wrapperOf(key: String, create: () -> W): W {
        (wrappers.value[key] as? W)?.let { return it }
        val newWrapper = create()
        val wrapper = wrappers.updateAndGet { if (it[key] is W) it else it.putting(key, newWrapper) }[key] as W
        // Read only after the wrapper is registered, while connect() reads the wrappers only after setting it, so that a wrapper registered
        // at the same moment on another thread is found by at least one of the two.
        keyValuePersistenceManager?.let { keyValuePersistenceManager ->
            scope.launch(dispatcher) { wrapper.connect(keyValuePersistenceManager) }
        }
        return wrapper
    }

    private fun PersistedPropertyWrapper<*>.connect(keyValuePersistenceManager: KeyValuePersistenceManager) {
        if (!claimFor(keyValuePersistenceManager)) return
        load(keyValuePersistenceManager) { logFailure("load", it) }
        flow.onEach { save(keyValuePersistenceManager) { logFailure("save", it) } }.launchIn(scope + dispatcher)
    }

    private fun PersistedPropertyWrapper<*>.logFailure(operation: String, throwable: Throwable) = log(
        message = "Failed to $operation \"$key\"",
        details = throwable.message,
        importance = Logger.Importance.HIGH,
    )

    override fun onDispose() {
        keyValuePersistenceManager?.let { keyValuePersistenceManager ->
            wrappers.value.values.forEach { wrapper ->
                if (wrapper.hasUnsavedChange(keyValuePersistenceManager)) {
                    wrapper.save(keyValuePersistenceManager) { wrapper.logFailure("save", it) }
                }
            }
        }
        keyValuePersistenceManager = null
    }
}

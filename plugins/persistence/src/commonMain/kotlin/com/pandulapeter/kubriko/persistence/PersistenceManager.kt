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

import com.pandulapeter.kubriko.manager.Manager
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Manager responsible for persisting game data.
 *
 * It provides [MutableStateFlow]s for different data types that are automatically
 * synchronized with local storage.
 *
 * The storage is only opened once a `KubrikoViewport` shows the game, and is read in the background. Until then every flow
 * holds its default value, and a value set before the storage is opened is lost when the stored one (or the default)
 * replaces it. An instance that is never shown, such as one in a test, reads and writes nothing.
 */
sealed class PersistenceManager(
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
) : Manager(
    isLoggingEnabled = isLoggingEnabled,
    instanceNameForLogging = instanceNameForLogging,
    classNameForLogging = "PersistenceManager",
) {

    /**
     * Returns a [MutableStateFlow] for a boolean value.
     *
     * Changes to the flow's value will be automatically saved to local storage.
     *
     * @param key The unique key for this value.
     * @param defaultValue The value to return if no value is found in storage.
     */
    abstract fun boolean(
        key: String,
        defaultValue: Boolean = false,
    ): MutableStateFlow<Boolean>

    /**
     * Returns a [MutableStateFlow] for an integer value.
     *
     * Changes to the flow's value will be automatically saved to local storage.
     *
     * @param key The unique key for this value.
     * @param defaultValue The value to return if no value is found in storage.
     */
    abstract fun int(
        key: String,
        defaultValue: Int = 0,
    ): MutableStateFlow<Int>

    /**
     * Returns a [MutableStateFlow] for a float value.
     *
     * Changes to the flow's value will be automatically saved to local storage.
     *
     * @param key The unique key for this value.
     * @param defaultValue The value to return if no value is found in storage.
     */
    abstract fun float(
        key: String,
        defaultValue: Float = 0f,
    ): MutableStateFlow<Float>

    /**
     * Returns a [MutableStateFlow] for a string value.
     *
     * Changes to the flow's value will be automatically saved to local storage.
     *
     * @param key The unique key for this value.
     * @param defaultValue The value to return if no value is found in storage.
     */
    abstract fun string(
        key: String,
        defaultValue: String = "",
    ): MutableStateFlow<String>

    /**
     * Returns a [MutableStateFlow] for a generic value that can be serialized to a string.
     *
     * Changes to the flow's value will be automatically saved to local storage.
     *
     * The [deserializer] is only called with a previously stored string. [defaultValue] is used when nothing is stored
     * or when the [deserializer] throws. A value the backend refuses to store (for example one over the desktop
     * backend's 80-character key or 8192-character value limit, or one over the browser's storage quota) is not
     * persisted; later changes are still attempted.
     *
     * @param key The unique key for this value.
     * @param defaultValue The value to return if no value is found in storage, or if the stored one cannot be read.
     * @param serializer A function that converts the value to a string.
     * @param deserializer A function that converts a previously stored string back to the value.
     */
    abstract fun <T> generic(
        key: String,
        defaultValue: T,
        serializer: (T) -> String,
        deserializer: (String) -> T,
    ): MutableStateFlow<T>

    companion object {
        /**
         * Creates a new [PersistenceManager] instance.
         *
         * @param fileName The name of the storage namespace. On desktop (a `java.util.prefs` user node) and on the web
         * (a `localStorage` key prefix) this namespace is shared with every other program the user runs or every page of
         * the same origin, so it should be unique to the game, such as a reverse-domain name (`"com.example.mygame"`).
         * The default `"kubrikoPreferences"` is shared by every game that keeps it. Changing the name later loses the
         * previously saved values, as every platform looks them up only under the current name. It must not contain `/`
         * (a path separator for both `java.util.prefs` and Android's `getSharedPreferences`) and should be at most
         * 80 characters long (the longest node name `java.util.prefs` accepts).
         * @param isLoggingEnabled Whether to enable logging for this manager.
         * @param instanceNameForLogging Optional name for logging purposes.
         */
        fun newInstance(
            fileName: String = "kubrikoPreferences",
            isLoggingEnabled: Boolean = false,
            instanceNameForLogging: String? = null,
        ): PersistenceManager = PersistenceManagerImpl(
            fileName = fileName,
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = instanceNameForLogging,
        )
    }
}

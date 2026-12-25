/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.project.LocalProjectStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File

/**
 * Whether an offer made once for each project was taken or turned down, kept on this computer in `.kubriko/local/` under
 * [fileName], so that it isn't made again.
 */
internal class OfferAnswer(
    rootDirectory: File,
    fileName: String,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
) {
    private val store = LocalProjectStore(rootDirectory, fileName, LocalOfferAnswer.serializer())
    private val _isGiven = MutableStateFlow<Boolean?>(null)

    /**
     * Whether it was answered, or null until that is read.
     */
    val isGiven: StateFlow<Boolean?> = _isGiven.asStateFlow()

    init {
        scope.launch(ioDispatcher) { _isGiven.compareAndSet(null, runCatching { store.read()?.isAnswered }.getOrNull() ?: false) }
    }

    /**
     * Keeps that it was answered. One that can't be kept is made again the next time the project opens.
     */
    fun give() {
        _isGiven.value = true
        scope.launch(ioDispatcher) { runCatching { store.write(LocalOfferAnswer(isAnswered = true)) } }
    }
}

/**
 * The file of an [OfferAnswer].
 */
@Serializable
internal data class LocalOfferAnswer(
    @SerialName("isAnswered") val isAnswered: Boolean = false,
)

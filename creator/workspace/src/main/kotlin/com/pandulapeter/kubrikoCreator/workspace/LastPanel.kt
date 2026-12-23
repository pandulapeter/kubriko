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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File

/**
 * The name of the side panel left open, kept for the project on this computer in `.kubriko/local/panel.json`, so that the
 * project opens with it. It is no part of [LastPlace], which keeps a place that is gone until something else is shown.
 */
public class LastPanel(
    rootDirectory: File,
    scope: CoroutineScope,
    ioDispatcher: CoroutineDispatcher,
) {
    private val store = LocalProjectStore(rootDirectory, FILE_NAME, StoredPanel.serializer())
    private val kept = CompletableDeferred<String?>()
    private var written = StoredPanel()
    private val saves = LatestValueSaver<StoredPanel>(
        scope = scope,
        ioDispatcher = ioDispatcher,
        beforeFirstWrite = {
            written = store.read() ?: written
            kept.complete(written.name)
        },
    ) { panel ->
        if (panel != written && store.write(panel)) written = panel
    }

    /**
     * The panel kept when the project was opened, once that is read, or null for none.
     */
    public suspend fun awaitKept(): String? = kept.await()

    /**
     * Keeps the panel called [name] as the open one, or null for none.
     */
    public fun keep(name: String?): Unit = saves.save(StoredPanel(name))

    /**
     * Writes the panel not written yet, which closing the workspace does before it stops.
     */
    internal suspend fun flush() = saves.closeAndFlush()

    public companion object {
        public const val FILE_NAME: String = "panel.json"
    }
}

@Serializable
private data class StoredPanel(
    @SerialName("name") val name: String? = null,
)

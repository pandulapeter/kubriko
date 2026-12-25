/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import com.pandulapeter.kubrikoCreator.actors.SavedNames
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.foundation.JsonFileStore
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import java.io.File
import java.io.IOException

/**
 * Where a project keeps what its saved games call what was renamed since ([SavedNames]), `.kubriko/saves.json`, there only once
 * something was. Every call blocks.
 */
public class SavedNamesFile(rootDirectory: File, private val ownWrites: OwnWrites) {
    private val file = File(rootDirectory, FILE)
    private val store = JsonFileStore(file, SavedNames.serializer(), isEmpty = { it == SavedNames.EMPTY })
    private var lastRead = SavedNames.EMPTY

    /**
     * What the file holds, or while it can't be read, what it held when it last could.
     */
    @Synchronized
    internal fun read(): SavedNames {
        when (val read = store.read()) {
            is JsonFileStore.Read.Found -> lastRead = read.value
            JsonFileStore.Read.Missing -> lastRead = SavedNames.EMPTY
            is JsonFileStore.Read.Unreadable -> Unit
        }
        return lastRead
    }

    /**
     * Writes what [change] makes of what the file holds.
     *
     * @throws IOException If it can't be read or written, in which case it is left as it was.
     */
    @EditorMutation
    @Synchronized
    public fun change(change: (SavedNames) -> SavedNames) {
        // Written anew it would forget every rename before, and saved games with them.
        (store.read() as? JsonFileStore.Read.Unreadable)?.let { throw IOException("$FILE couldn't be read: ${it.reason}") }
        var isSame = false
        val isWritten = store.update { current ->
            val previous = current ?: SavedNames.EMPTY
            change(previous).takeIf { it != previous }.also { isSame = it == null }
        }
        if (isSame) return
        if (!isWritten) throw IOException("$FILE couldn't be written.")
        ownWrites.record(file)
    }

    public companion object {
        public const val FILE: String = ".kubriko/saves.json"
    }
}

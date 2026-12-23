/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.scenes

import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.foundation.JsonFileStore
import com.pandulapeter.kubrikoCreator.foundation.valueOrNull
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File
import java.io.IOException

/**
 * The one-line descriptions of a project's Scenes, which say what each is for (the first level, the menu), kept in
 * `.kubriko/scenes.json` by the Scene's name, since a Scene file holds nothing but its Actors. A file that can't be read
 * counts as holding none, but is never written over ([JsonFileStore]): a change sets one whose content is broken aside
 * first, and throws [IOException] for one that can't be read at all. Every call but [current] blocks, and is made off
 * the main thread.
 */
public class SceneDescriptions internal constructor(
    rootDirectory: File,
    private val ownWrites: OwnWrites,
    readText: (File) -> String,
) {
    public constructor(rootDirectory: File, ownWrites: OwnWrites) : this(rootDirectory, ownWrites, File::readText)

    private val file = File(rootDirectory, FILE)
    private val store = JsonFileStore(file, Contents.serializer(), readText = readText, isEmpty = { it.descriptions.isEmpty() })

    /**
     * Held from reading the file to publishing what it held, and from reading it to publishing what was written, so that
     * a read begun before a change never publishes after it.
     */
    private val lock = Any()
    private val _current = MutableStateFlow(read())

    /**
     * The descriptions as Kubriko Creator last read or wrote them, for the user interface.
     */
    public val current: StateFlow<Map<String, String>> = _current.asStateFlow()

    /**
     * The descriptions as the file has them now.
     */
    public fun all(): Map<String, String> = synchronized(lock) { read().also { _current.value = it } }

    /**
     * [all], or null while the file can't be read, for telling a description that is gone from one that can't be seen.
     */
    public fun allOrNull(): Map<String, String>? = synchronized(lock) {
        when (val read = store.read()) {
            is JsonFileStore.Read.Found -> read.value.descriptions
            JsonFileStore.Read.Missing -> emptyMap()
            is JsonFileStore.Read.Unreadable -> null
        }
    }

    private fun read(): Map<String, String> = store.read().valueOrNull()?.descriptions.orEmpty()

    public fun of(scene: String): String? = all()[scene]

    /**
     * Gives the Scene [scene] [description], or takes its description away if it is null or blank.
     */
    @EditorMutation
    public fun set(scene: String, description: String?): Unit = change { descriptions ->
        if (description.isNullOrBlank()) descriptions - scene else descriptions + (scene to description)
    }

    @EditorMutation
    internal fun move(oldName: String, newName: String) = change { descriptions ->
        descriptions[oldName]?.let { descriptions - oldName + (newName to it) } ?: descriptions
    }

    /**
     * Puts [descriptions] back, as they were before a change whose Scene file then couldn't follow it.
     */
    @EditorMutation
    internal fun restore(descriptions: Map<String, String>) {
        try {
            change { descriptions }
        } catch (_: IOException) {
            // The failure that led here is the one to report.
        }
    }

    private fun change(change: (Map<String, String>) -> Map<String, String>): Unit = synchronized(lock) {
        var isRead = false
        var next: Map<String, String>? = null
        val isWritten = store.update { current ->
            isRead = true
            val previous = current?.descriptions.orEmpty()
            change(previous).toSortedMap().takeIf { it != previous }?.also { next = it }?.let(::Contents)
        }
        if (!isRead) throw IOException("$FILE couldn't be read, so it isn't written over.")
        val written = next ?: return@synchronized
        if (!isWritten) throw IOException("$FILE couldn't be written.")
        ownWrites.record(file)
        _current.value = written
    }

    @Serializable
    private data class Contents(
        @SerialName("descriptions") val descriptions: Map<String, String> = emptyMap(),
    )

    public companion object {
        public const val FILE: String = ".kubriko/scenes.json"
    }
}

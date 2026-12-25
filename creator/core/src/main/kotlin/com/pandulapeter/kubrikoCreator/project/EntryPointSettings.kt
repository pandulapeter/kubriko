/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.project

import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.foundation.JsonFileStore
import com.pandulapeter.kubrikoCreator.foundation.valueOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File

/**
 * What the project says about what its build can start, in `.kubriko/entry-points.json`, which everyone working on it shares.
 * It is a file of its own rather than part of `project.json`, which only a project with types built from Blocks has. A project
 * keeping to what the build suggests has no file. An entry point is named by its kind and place (`desktop:app:desktop`).
 *
 * @param defaults The entry point played of each kind, where it isn't the first one of the game's.
 * @param tools Which desktop entry points are tools beside the game and which are the game, where the build suggests otherwise.
 */
@Serializable
public data class EntryPointSettings(
    @SerialName("defaults") val defaults: List<String> = emptyList(),
    @SerialName("tools") val tools: Map<String, Boolean> = emptyMap(),
) {
    /**
     * These settings with [id] played by default of the entry points of [kind], or for null, the first one of the game's.
     */
    public fun withDefault(kind: String, id: String?): EntryPointSettings = copy(defaults = (defaults.filterNot { kindOf(it) == kind } + listOfNotNull(id)).sorted())

    /**
     * The entry point played by default of those of [kind], or null for the first one of the game's.
     */
    public fun defaultOf(kind: String): String? = defaults.firstOrNull { kindOf(it) == kind }

    /**
     * These settings with [id] being a tool or not, or for null, what the build suggests.
     */
    public fun withTool(id: String, isTool: Boolean?): EntryPointSettings = copy(tools = (if (isTool == null) tools - id else tools + (id to isTool)).toSortedMap().toMap())

    public companion object {
        public const val FILE: String = "${DefinitionPaths.CREATOR_DIRECTORY}/entry-points.json"

        /**
         * The settings of the project in [rootDirectory]; the defaults when it has none, or they can't be read. Blocks.
         */
        public fun read(rootDirectory: File): EntryPointSettings = JsonFileStore(File(rootDirectory, FILE), serializer()).read().valueOrNull() ?: EntryPointSettings()

        /**
         * The part of an entry point's name that tells its kind.
         */
        public fun kindOf(id: String): String = id.substringBefore(':')
    }
}

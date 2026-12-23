/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import kotlinx.serialization.KSerializer

/**
 * A kind of project-wide definition kept one file each, named after it, in a folder of `.kubriko`. None of its facts has a
 * default, so that a new kind has to state each.
 *
 * @param id What a definition of the kind is called in messages and tests.
 * @param directory The folder, relative to the project's.
 * @param nameOf The name a definition holds, or null if it isn't one of the kind ([notOfKind] says so).
 * @param isValidName Whether a name can be one of the kind's.
 */
public class DefinitionKind<T : Any> internal constructor(
    public val id: String,
    public val directory: String,
    public val serializer: KSerializer<T>,
    internal val nameOf: (T) -> String?,
    internal val isValidName: (String) -> Boolean,
    internal val notOfKind: String,
) {
    private val pathPrefix = "$directory/"

    /**
     * Where the definition called [name] is saved, relative to the project's folder.
     */
    public fun pathOf(name: String): String = "$pathPrefix$name.json"

    /**
     * Whether the file at [path], relative to the project's folder, is in the kind's.
     */
    public fun holds(path: String): Boolean = path.startsWith(pathPrefix)

    override fun toString(): String = id
}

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
 * @param namedAs What the name of one is where something else names it.
 * @param withNames One with every name it uses replaced by what a [NameTransform] makes of it.
 * @param standInOf The type standing in for one while its names are looked for, whose Kotlin names things too, or null when
 *   [withNames] reaches all it names.
 * @param followed What gives a list of them the [Place]s of those it takes the place of, for a kind whose definitions are named by
 *   their indexes, or null for one that is sorted by name.
 * @param sharesNamesWithTypes Whether a type can't have the name of one, nor one a type's.
 * @param isReadByTypeCode Whether the code generated for a type reads them from the project, so that a change of one has every
 *   type's generated again. The project custom Blocks aren't: a type's code only reads those it calls, which are part of its
 *   own definition by then ([ProjectModel.typesAsGenerated]).
 */
public class DefinitionKind<T : Any> internal constructor(
    public val id: String,
    public val directory: String,
    public val serializer: KSerializer<T>,
    public val nameOf: (T) -> String?,
    internal val isValidName: (String) -> Boolean,
    internal val notOfKind: String,
    internal val namedAs: NamedKind,
    internal val withNames: (T, NameTransform) -> T,
    internal val standInOf: (T) -> BlockTypeDefinition?,
    internal val followed: ((definitions: List<T>, before: List<T>) -> List<T>)?,
    internal val sharesNamesWithTypes: Boolean,
    internal val isReadByTypeCode: Boolean,
) {
    private val pathPrefix = "$directory/"

    /**
     * Whether they stay in the order they were added and moved in, which a reload keeps for those that stay, rather than sorted
     * by name.
     */
    internal val keepsShownOrder get() = followed != null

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

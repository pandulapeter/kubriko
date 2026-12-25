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

/**
 * How the definitions of a [DefinitionKind] are listed.
 */
internal sealed interface DefinitionArrangement<T> {

    /**
     * Sorted by name.
     */
    class ByName<T> : DefinitionArrangement<T>

    /**
     * Sorted by name, in the folders the user files them in.
     *
     * @param folderOf The folder one is in, as a path of folder names (`combat/bosses`), empty for none.
     * @param withFolder One in another folder.
     */
    class InFolders<T>(val folderOf: (T) -> String, val withFolder: (T, folder: String) -> T) : DefinitionArrangement<T>

    /**
     * In the order they were added and moved in, since their indexes name them.
     *
     * @param followed What gives a list of them the [Place]s of those it takes the place of.
     */
    class InShownOrder<T>(val followed: (definitions: List<T>, before: List<T>) -> List<T>) : DefinitionArrangement<T>
}

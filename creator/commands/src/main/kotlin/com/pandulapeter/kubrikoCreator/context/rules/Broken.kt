/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context.rules

import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * A place in a project's files that breaks a rule.
 *
 * @param path The file, from the project's root.
 * @param place Where in the file it is, as its JSON has it, empty for the file as a whole.
 * @param rejection What a command making it says.
 */
internal data class Broken(
    val path: String,
    val place: String,
    val rejection: Rejection,
) {

    /**
     * What the file it is in is called, one of a folder the [path] names by the [place].
     */
    val fileName: String get() = (path + place.substringBefore(' ')).substringAfterLast('/').removeSuffix(".json")

    /**
     * Whether [other] is this mistake, whatever names each is told with: those can change with another type of the family.
     */
    fun isSameMistakeAs(other: Broken): Boolean = path == other.path && place == other.place && rejection.reason == other.rejection.reason
}

/**
 * Those of these that a change brought to what was broken [before] it: each earlier mistake accounts for one that is the same
 * ([Broken.isSameMistakeAs]), the one told alike first.
 */
internal fun List<Broken>.broughtTo(before: List<Broken>): List<Broken> {
    val unaccounted = before.toMutableList()
    return filterNot { broken -> unaccounted.remove(broken) }.filterNot { broken ->
        val index = unaccounted.indexOfFirst(broken::isSameMistakeAs)
        if (index >= 0) unaccounted.removeAt(index)
        index >= 0
    }
}

/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

/**
 * A mistake in one of the project's files.
 *
 * @param path The file, from the project's root.
 * @param place Where in the file it is, as its JSON has it, empty for the file as a whole.
 * @param isNameMissing Whether it names something there isn't, as what was renamed or deleted in the files alone leaves.
 */
internal data class ProjectMistake(
    val path: String,
    val place: String,
    val reason: String,
    val isNameMissing: Boolean = false,
) {
    override fun toString(): String = "$path$place: $reason"
}

/**
 * [this], each on a line of its own, and, if any names something there isn't, which tools would have kept it from
 * happening.
 */
internal fun List<ProjectMistake>.asLines(): List<String> = map { it.toString() } + listOfNotNull(NAMES_FOLLOWED.takeIf { any { it.isNameMissing } })

private const val NAMES_FOLLOWED = "If you renamed or deleted what is missing in the files, the rename and delete tools change everything that names it too; find_usages lists it."

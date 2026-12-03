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
 */
internal data class ProjectMistake(
    val path: String,
    val place: String,
    val reason: String,
) {
    override fun toString(): String = "$path$place: $reason"
}

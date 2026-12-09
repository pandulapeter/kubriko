/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

/**
 * Why renaming [oldName] to [newName] is refused before anything else about the new name is checked: it is the same
 * name, or, where [isCaseOnlyRefused] since the name is a file's or a folder's that renaming would trip over, one that
 * differs from it only in capital letters, which a disk ignoring them takes for the same file.
 */
internal fun validateRenamed(oldName: String, newName: String, isCaseOnlyRefused: Boolean = false): Rejection? = when {
    newName == oldName -> Rejection(CommandProblem.NAME_UNCHANGED, oldName)
    isCaseOnlyRefused && newName.equals(oldName, ignoreCase = true) -> Rejection(CommandProblem.NAME_DIFFERS_ONLY_IN_CASE, oldName, newName)
    else -> null
}

/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.runtime.staticCompositionLocalOf
import java.io.File

/**
 * How the user is asked for files and folders of theirs: in the system's own dialogs, over the window, or by a test's
 * answers. Each call waits for the answer, on the main thread.
 */
internal interface FileChoosing {

    /**
     * Asks for a folder, starting in [initialDirectory] or the closest folder above it that exists, returning null when
     * the user cancels.
     */
    fun folder(title: String, initialDirectory: File? = null): File?

    /**
     * Asks for a file, or several when [isMultiple], whose names end in one of [extensions] (lowercase, without the dot),
     * returning none when the user cancels. A system's dialog may let the user pick another kind of file all the same.
     */
    fun files(title: String, extensions: Set<String>, isMultiple: Boolean = false): List<File>
}

/**
 * The window's [FileChoosing]. Nothing is asked without one given, so that a test never opens a dialog.
 */
internal val LocalFileChoosing = staticCompositionLocalOf<FileChoosing> {
    object : FileChoosing {
        override fun folder(title: String, initialDirectory: File?) = error("No FileChoosing to ask \"$title\" with.")

        override fun files(title: String, extensions: Set<String>, isMultiple: Boolean) = error("No FileChoosing to ask \"$title\" with.")
    }
}

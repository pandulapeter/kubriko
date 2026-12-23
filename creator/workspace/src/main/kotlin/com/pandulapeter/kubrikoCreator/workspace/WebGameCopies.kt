/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import java.io.File

/**
 * The copies of the game's web [distribution] in [folder] that a browser plays, one served while the next is made, so that
 * what a build leaves in the distribution reaches no page before it may run. Its functions block.
 */
internal class WebGameCopies(
    private val distribution: File,
    private val folder: File,
) {
    private var served: File? = null

    /**
     * Copies the distribution as it is now, leaving the copy [onServed] named last alone.
     */
    fun copy(): File {
        val copy = listOf("a", "b").map { File(folder, it) }.first { it != served }
        copy.deleteRecursively()
        distribution.copyRecursively(copy, overwrite = true)
        return copy
    }

    fun onServed(copy: File) {
        served = copy
    }

    fun delete() {
        folder.deleteRecursively()
    }
}

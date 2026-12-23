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
 * what a build leaves in the distribution reaches no page before it may run. Its functions block, and [copy] is called while
 * no build runs.
 */
internal class WebGameCopies(
    private val distribution: File,
    private val folder: File,
) {
    private var served: File? = null

    /**
     * Copies the distribution as it is now, leaving the copy [onServed] named last alone. A file that has the size and time
     * the other copy has it with is as it was, since a build takes longer than two writes may be apart and still leave the
     * same time, so only what the last builds changed is copied.
     */
    fun copy(): File {
        val copy = listOf("a", "b").map { File(folder, it) }.first { it != served }
        copy.walkBottomUp().filter { it != copy }.forEach { old ->
            val source = File(distribution, old.toRelativeString(copy))
            if (!source.exists() || source.isDirectory != old.isDirectory) old.delete()
        }
        distribution.walkTopDown().forEach { source ->
            val target = File(copy, source.toRelativeString(distribution))
            if (source.isDirectory) target.mkdirs() else if (!target.isCopyOf(source)) copyWithTime(source, target)
        }
        return copy
    }

    private fun File.isCopyOf(source: File) = isFile && length() == source.length() && lastModified() == source.lastModified()

    private fun copyWithTime(source: File, target: File) {
        // Read first, so that a file changed meanwhile is copied again.
        val time = source.lastModified()
        source.copyTo(target, overwrite = true)
        target.setLastModified(time)
    }

    fun onServed(copy: File) {
        served = copy
    }

    /**
     * Deletes every copy, those of an earlier play included.
     */
    fun delete() {
        folder.deleteRecursively()
    }
}

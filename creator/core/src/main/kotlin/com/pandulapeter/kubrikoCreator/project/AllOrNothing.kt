/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.project

import com.pandulapeter.kubrikoCreator.foundation.observingAtomicWrites
import com.pandulapeter.kubrikoCreator.foundation.writeBytesAtomically
import java.io.File
import java.io.IOException

/**
 * Makes [change] to [files] wholly or not at all ([allOrNothing]), noting each file put back as Kubriko Creator's own write.
 */
public fun <T> OwnWrites.allOrNothing(files: Collection<File>, change: () -> T): T = allOrNothing(files, onPutBack = { record(it) }, change = change)

/**
 * Runs [change], blocking, which writes some of [files] (atomically, on this thread), moves, or deletes them, so that
 * either all of it is made or none: when it throws, every file holds what it did before again (one that wasn't there is
 * deleted), and what [change] threw is thrown on, with why any file couldn't be put back. What someone else wrote to one
 * meanwhile stays, which counts as such a reason if [change] had written it too. Keeps the files' contents in memory
 * meanwhile, so it is for small ones.
 *
 * @param onPutBack Called with each file right after it is put back.
 */
public fun <T> allOrNothing(files: Collection<File>, onPutBack: (File) -> Unit, change: () -> T): T {
    val before = files.associateWith { file -> file.takeIf { it.isFile }?.readBytes() }
    val written = HashMap<File, FileStamp>()
    try {
        return observingAtomicWrites(onWritten = { written[it.canonicalFile] = FileStamp.of(it) }, block = change)
    } catch (exception: Exception) {
        before.forEach { (file, bytes) ->
            try {
                if (file.putBack(bytes, written[file.canonicalFile], before.values)) onPutBack(file)
            } catch (notPutBack: IOException) {
                exception.addSuppressed(notPutBack)
            }
        }
        throw exception
    }
}

/**
 * Makes this file hold [bytes], or deletes it for null, unless it holds what someone else wrote: anything but what the
 * change left at [written], or one of the [contents] there were before it, which it may have moved here.
 *
 * @return Whether it was put back, rather than left as it is.
 */
private fun File.putBack(bytes: ByteArray?, written: FileStamp?, contents: Collection<ByteArray?>): Boolean {
    val current = if (isFile) readBytes() else null
    if (current.contentEquals(bytes)) return false
    if (current != null && FileStamp.of(this) != written && contents.none { it.contentEquals(current) }) {
        if (written == null) return false
        throw IOException("$path was changed by something else meanwhile, so it was left as it is.")
    }
    if (bytes != null) {
        writeBytesAtomically(bytes)
    } else if (!delete() && exists()) {
        throw IOException("$path couldn't be deleted.")
    }
    return true
}

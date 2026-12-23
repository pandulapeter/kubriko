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

import com.pandulapeter.kubrikoCreator.foundation.writeBytesAtomically
import java.io.File
import java.io.IOException

/**
 * Runs [change], blocking, which writes or deletes some of [files], so that either all of it is made or none: when it
 * throws, every file holds what it did before again (one that wasn't there is deleted), noted as Kubriko Creator's own
 * write, and what [change] threw is thrown on, with why any file couldn't be put back.
 */
public fun <T> OwnWrites.allOrNothing(files: Collection<File>, change: () -> T): T {
    val before = files.associateWith { file -> file.takeIf { it.isFile }?.readBytes() }
    try {
        return change()
    } catch (exception: Exception) {
        before.forEach { (file, bytes) ->
            try {
                if (file.putBack(bytes)) record(file)
            } catch (notPutBack: IOException) {
                exception.addSuppressed(notPutBack)
            }
        }
        throw exception
    }
}

/**
 * Makes this file hold [bytes], or deletes it for null.
 *
 * @return Whether it held anything else.
 */
private fun File.putBack(bytes: ByteArray?): Boolean {
    if (bytes == null) {
        if (!isFile) return false
        if (!delete() && exists()) throw IOException("$path couldn't be deleted.")
    } else {
        if (isFile && readBytes().contentEquals(bytes)) return false
        writeBytesAtomically(bytes)
    }
    return true
}

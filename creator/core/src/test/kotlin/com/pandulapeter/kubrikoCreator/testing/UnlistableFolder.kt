/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.testing

import org.junit.Assume.assumeTrue
import java.io.File

/**
 * Runs [test] while [folder], which is there, can't be listed. Skips the test where that can't be arranged (on Windows,
 * and for root).
 */
internal fun withoutListing(folder: File, test: () -> Unit) {
    try {
        assumeTrue(folder.setReadable(false) && folder.listFiles() == null)
        test()
    } finally {
        folder.setReadable(true)
    }
}

/**
 * Runs [test] while [folder], which holds a file called [fileName], can be listed, but nothing in it can be read. Skips the
 * test where that can't be arranged (on Windows, and for root).
 */
internal fun withoutSearching(folder: File, fileName: String, test: () -> Unit) {
    try {
        assumeTrue(folder.setExecutable(false) && fileName in folder.list().orEmpty() && !File(folder, fileName).exists())
        test()
    } finally {
        folder.setExecutable(true)
    }
}

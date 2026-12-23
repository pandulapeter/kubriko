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

import org.junit.Assume.assumeFalse
import java.io.File

/**
 * Runs [test] while [file], which is there, can't be opened, as while another program holds it on Windows. Skips the test
 * where that can't be arranged (on Windows itself, and for root).
 */
internal fun withoutOpening(file: File, test: () -> Unit) {
    try {
        file.setReadable(false)
        assumeFalse(file.canRead())
        test()
    } finally {
        file.setReadable(true)
    }
}

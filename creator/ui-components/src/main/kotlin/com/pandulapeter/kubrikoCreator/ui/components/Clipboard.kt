/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.components

import java.awt.HeadlessException
import java.awt.Toolkit
import java.awt.datatransfer.Clipboard
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.UnsupportedFlavorException
import java.io.IOException

/**
 * Puts [text] on the system clipboard, or leaves it as it is while another app holds it, which Windows allows for a moment.
 *
 * @return Whether it is on the clipboard now.
 */
public fun copyToClipboard(text: String): Boolean = Toolkit.getDefaultToolkit().systemClipboard.copy(text)

internal fun Clipboard.copy(text: String): Boolean = try {
    setContents(StringSelection(text), null)
    true
} catch (_: IllegalStateException) {
    // The clipboard is busy: copying again works, while the exception would take the window's UI down.
    false
}

/**
 * The text on the system clipboard, or null when it holds something else, another app holds it, or there is no screen. It
 * may wait for the app the text is from, so it isn't for the main thread.
 */
public fun readClipboard(): String? = try {
    Toolkit.getDefaultToolkit().systemClipboard.text()
} catch (_: HeadlessException) {
    null
}

internal fun Clipboard.text(): String? = try {
    getData(DataFlavor.stringFlavor) as? String
} catch (_: IllegalStateException) {
    null
} catch (_: UnsupportedFlavorException) {
    null
} catch (_: IOException) {
    null
}

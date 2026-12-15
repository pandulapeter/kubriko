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

import java.awt.Toolkit
import java.awt.datatransfer.Clipboard
import java.awt.datatransfer.StringSelection

/**
 * Puts [text] on the system clipboard, or leaves it as it is while another app holds it, which Windows allows for a moment.
 */
public fun copyToClipboard(text: String): Unit = Toolkit.getDefaultToolkit().systemClipboard.copy(text)

internal fun Clipboard.copy(text: String) {
    try {
        setContents(StringSelection(text), null)
    } catch (_: IllegalStateException) {
        // The clipboard is busy: copying again works, while the exception would take the window's UI down.
    }
}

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
import com.pandulapeter.kubrikoCreator.ui.components.copyToClipboard
import com.pandulapeter.kubrikoCreator.ui.components.readClipboard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The text on the clipboard, which what is copied in the editor's lists goes through.
 */
internal interface TextClipboard {

    /**
     * Puts [text] on it, returning false when another app holds it at the moment.
     */
    fun copy(text: String): Boolean

    /**
     * What is on it, or null when that isn't text or can't be read at the moment.
     */
    suspend fun read(): String?

    /**
     * The system's, read off the main thread, since the app that owns its content may take its time.
     */
    object System : TextClipboard {
        override fun copy(text: String) = copyToClipboard(text)

        override suspend fun read() = withContext(Dispatchers.IO) { readClipboard() }
    }
}

/**
 * The [TextClipboard] of the lists shown.
 */
internal val LocalTextClipboard = staticCompositionLocalOf<TextClipboard> { TextClipboard.System }

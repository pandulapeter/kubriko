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
     * What [parse] makes of the text on it, or null when there is none, or it can't be read at the moment.
     */
    suspend fun <T> read(parse: (String) -> T?): T?

    /**
     * The system's, read off the main thread, since the app that owns its content may take its time, and parsed there too, since
     * that may be anything, however long.
     */
    object System : TextClipboard {
        override fun copy(text: String) = copyToClipboard(text)

        override suspend fun <T> read(parse: (String) -> T?) = withContext(Dispatchers.IO) { readClipboard()?.let(parse) }
    }
}

/**
 * The [TextClipboard] of the lists shown.
 */
internal val LocalTextClipboard = staticCompositionLocalOf<TextClipboard> { TextClipboard.System }

/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.screenplay

import com.pandulapeter.kubrikoCreator.screenplay.utf8TextOrNull

/**
 * What was read of the page or document the workspace's center shows.
 */
internal sealed interface OpenMarkdown {
    /**
     * The text the page editor shows, or null when there is none to show.
     */
    val text: String?

    /**
     * @param isGone Whether the file is gone, and [text] is what it held last.
     */
    data class Text(
        override val text: String,
        val isGone: Boolean = false,
    ) : OpenMarkdown

    /**
     * The file is there, but isn't UTF-8 text, so it is neither shown nor edited.
     */
    data object NotUtf8 : OpenMarkdown {
        override val text: String? get() = null
    }
}

/**
 * What the [bytes] read from a page's or document's file are, or null for a file that is gone or couldn't be read.
 */
internal fun openMarkdownOf(bytes: ByteArray?): OpenMarkdown? = bytes?.let { it.utf8TextOrNull()?.let { text -> OpenMarkdown.Text(text) } ?: OpenMarkdown.NotUtf8 }

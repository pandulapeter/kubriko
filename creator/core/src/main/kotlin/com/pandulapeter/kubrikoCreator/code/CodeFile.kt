/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.code

/**
 * What the code editor found at a path.
 */
public sealed interface CodeFile {

    /**
     * @param text What the file holds, with `\n` line breaks, whichever it has.
     * @param hasWindowsLineBreaks Whether its line breaks are `\r\n` in the file, so that it can be created again as it was.
     */
    public data class Text(
        val text: String,
        val hasWindowsLineBreaks: Boolean = false,
    ) : CodeFile

    /**
     * The file is there but isn't UTF-8 text, so it is neither shown nor edited.
     */
    public data object NotText : CodeFile

    /**
     * The file is text longer than [CodeFiles.MAXIMUM_LENGTH].
     */
    public data object TooLong : CodeFile

    public data object Gone : CodeFile

    /**
     * The file can't be read right now, such as one another program holds open on Windows.
     */
    public data object Unreadable : CodeFile
}

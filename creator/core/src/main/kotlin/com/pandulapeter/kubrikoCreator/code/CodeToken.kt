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
 * A part of a file, from [start] to before [end], that the code editor shows in a color of its own.
 */
public data class CodeToken(
    val kind: Kind,
    val start: Int,
    val end: Int,
) {
    public enum class Kind {
        KEYWORD,
        COMMENT,
        TEXT,
        NUMBER,
        ANNOTATION,

        /**
         * What the lines of a file of settings or data are about: a key, a tag, or a table.
         */
        NAME,
    }
}

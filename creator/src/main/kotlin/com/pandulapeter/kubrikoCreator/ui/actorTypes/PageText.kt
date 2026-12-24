/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import com.pandulapeter.kubrikoCreator.foundation.english

/**
 * These Events as plain text, in the words `SentenceReader` reads back: each heading, and under it a line for each Block,
 * indented by the sections it is in.
 */
internal fun List<PagedEvent>.asText(): String = joinToString("\n\n") { event ->
    val lines = event.asText(event.event.blocks.indices).prependIndent(INDENT)
    if (lines.isBlank()) event.title.english else "${event.title.english}\n$lines"
}

/**
 * The Blocks at [range] as plain text, the outermost of them not indented.
 */
internal fun PagedEvent.asText(range: IntRange): String {
    val outermost = range.minOfOrNull { nesting[it].depth } ?: 0
    return range.joinToString("\n") { INDENT.repeat(nesting[it].depth - outermost) + sentences[it].english }
}

private const val INDENT = "    "

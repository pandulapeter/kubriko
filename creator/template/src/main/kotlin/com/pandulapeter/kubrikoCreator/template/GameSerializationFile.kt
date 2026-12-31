/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.template

import com.pandulapeter.kubrikoCreator.project.withEachLineBreakOf

/**
 * The template's `GameSerialization.kt`, which registers the Actor types a game's Scenes can hold: the block-built ones
 * through the generated registry, and those converted to code one by one after it.
 */
public object GameSerializationFile {
    public const val NAME: String = "GameSerialization.kt"
    private const val GENERATED_TYPES_LINE = "*GeneratedActorTypes.metadata.toTypedArray(),"

    /**
     * [text] registering the Actor type [name] too, after the generated types and the others registered there, or [text]
     * itself if it already does; null when it no longer has the template's line that lists the generated types, so the
     * user adds it by hand. Its line breaks are kept.
     */
    public fun withMetadataOf(text: String, name: String): String? {
        if (Regex("\\b${Regex.escape(name)}\\.metadata\\b").containsMatchIn(text)) return text
        val lines = text.replace("\r\n", "\n").split('\n')
        val entry = "$name.metadata,"
        val anchor = lines.indexOfFirst { it.trim().startsWith(GENERATED_TYPES_LINE) }
        if (anchor < 0) return null
        var insertAt = anchor + 1
        while (insertAt < lines.size && lines[insertAt].trim().endsWith(".metadata,")) insertAt++
        val indent = lines[anchor].takeWhile { it.isWhitespace() }
        return (lines.subList(0, insertAt) + (indent + entry) + lines.subList(insertAt, lines.size)).joinToString("\n").withEachLineBreakOf(text)
    }
}

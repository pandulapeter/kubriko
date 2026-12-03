/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

/**
 * The values of literals in Kotlin source, for what is read from it without compiling it.
 */
internal object KotlinLiterals {
    private val strings = Regex("\\s*(?:\"\"\"([\\s\\S]*?)\"\"\"|\"((?:\\\\.|[^\"\\\\\\n])*+)\")\\s*(?:\\+|$)")
    private val escape = Regex("\\\\(?:u([0-9a-fA-F]{4})|(.))")
    private val template = Regex("\\$[A-Za-z_{`]")
    private val number = Regex("-?(?:\\d[\\d_]*)?\\.?\\d[\\d_]*(?:[eE][+-]?\\d+)?")

    /**
     * The text [expression] stands for: a string, or several added together. Null when it is anything else, or takes
     * something only the running code knows.
     */
    fun textOf(expression: String): String? {
        val text = StringBuilder()
        var index = 0
        while (index < expression.length || index == 0) {
            val match = strings.matchAt(expression, index) ?: return null
            val raw = match.groups[1]?.value
            val value = raw ?: match.groupValues[2]
            if (template.containsMatchIn(if (raw == null) value.replace(escape, "") else value)) return null
            text.append(raw ?: value.replace(escape) { decoded(it) })
            index = match.range.last + 1
        }
        return text.toString()
    }

    private fun decoded(escape: MatchResult) = escape.groups[1]?.value?.toInt(radix = 16)?.toChar()?.toString() ?: when (val character = escape.groupValues[2]) {
        "n" -> "\n"
        "t" -> "\t"
        "r" -> "\r"
        "b" -> "\b"
        else -> character
    }

    /**
     * The number [expression] stands for, which may be in scene units, or null when it isn't a plain one.
     */
    fun numberOf(expression: String): Float? = expression.removeSuffix(".sceneUnit").removeSuffix("f").removeSuffix("F")
        .takeIf(number::matches)?.replace("_", "")?.toFloatOrNull()?.takeIf { it.isFinite() }
}

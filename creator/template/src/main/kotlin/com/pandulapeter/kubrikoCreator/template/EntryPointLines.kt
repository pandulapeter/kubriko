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

private val continuations = listOf("?:", "?.", ".", "{")

/**
 * Whether what is on [line] goes on after it, so that nothing can be added between: the next line that isn't blank is indented deeper,
 * or starts as only the rest of an expression or a function can.
 */
internal fun List<String>.isContinuedAfter(line: Int): Boolean {
    val next = subList(line + 1, size).firstOrNull { it.isNotBlank() } ?: return false
    return next.indentation > this[line].indentation || continuations.any { next.trimStart().startsWith(it) }
}

private val String.indentation get() = length - trimStart().length

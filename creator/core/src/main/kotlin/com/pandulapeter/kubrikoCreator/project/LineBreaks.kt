/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.project

import java.io.File
import java.io.IOException

/**
 * Whether [this] is more than one line, a line break of any system's counting.
 */
public fun String.hasLineBreak(): Boolean = '\n' in this || '\r' in this

/**
 * [this] with Unix line breaks, the only ones the build file editors write.
 */
public fun String.withUnixLineBreaks(): String = replace("\r\n", "\n")

/**
 * [this] (with Unix line breaks) with Windows ones if [original] has them, so that an edited file keeps its line breaks.
 */
public fun String.withLineBreaksOf(original: String): String = if ("\r\n" in original) withUnixLineBreaks().replace("\n", "\r\n") else this

/**
 * [this] (with Unix line breaks) with Windows ones if [file] has them now, so that a file written again keeps its line
 * breaks; as it is when [file] is missing or can't be read. Blocks.
 */
public fun String.withLineBreaksOf(file: File): String = try {
    if (file.isFile) withLineBreaksOf(file.readText()) else this
} catch (_: IOException) {
    this
}

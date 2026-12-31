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
 * [this], edited from [original], with the line breaks its lines have there, so that editing some lines of a text mixing Unix and
 * Windows line breaks leaves the others as they are. As many lines in place of others get theirs, and any other new one that of
 * the line before it.
 */
public fun String.withEachLineBreakOf(original: String): String {
    if (original == original.withLineBreaksOf(original)) return withLineBreaksOf(original)
    val lines = withUnixLineBreaks().split('\n')
    val oldLines = original.withUnixLineBreaks().split('\n')
    val oldBreaks = original.split('\n').dropLast(1).map { if (it.endsWith('\r')) "\r\n" else "\n" }
    val oldIndices = oldIndicesOf(lines, oldLines)
    var lineBreak = oldBreaks.first()
    return buildString(length + lines.size) {
        lines.forEachIndexed { index, line ->
            append(line)
            if (index < lines.lastIndex) {
                lineBreak = oldBreaks.getOrNull(oldIndices[index]) ?: lineBreak
                append(lineBreak)
            }
        }
    }
}

/**
 * Which of [oldLines] each of [lines] is, or is in place of, or -1 for one more.
 */
private fun oldIndicesOf(lines: List<String>, oldLines: List<String>): IntArray {
    val indices = IntArray(lines.size) { -1 }
    var next = 0
    var oldNext = 0
    fun fillGap(end: Int, oldEnd: Int) {
        if (end - next == oldEnd - oldNext) for (offset in 0 until end - next) indices[next + offset] = oldNext + offset
    }
    keptLines(oldLines, lines).forEachIndexed { oldIndex, index ->
        if (index < 0) return@forEachIndexed
        fillGap(index, oldIndex)
        indices[index] = oldIndex
        next = index + 1
        oldNext = oldIndex + 1
    }
    fillGap(lines.size, oldLines.size)
    return indices
}

/**
 * [this] (with Unix line breaks) with Windows ones if [file] has them now, so that a file written again keeps its line
 * breaks; as it is when [file] is missing or can't be read. Blocks.
 */
public fun String.withLineBreaksOf(file: File): String = try {
    if (file.isFile) withLineBreaksOf(file.readText()) else this
} catch (_: IOException) {
    this
}

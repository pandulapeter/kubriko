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

import com.pandulapeter.kubrikoCreator.screenplay.PageChunks
import com.pandulapeter.kubrikoCreator.template.LineDiff

/**
 * What a change made elsewhere left in the place of a part of a page.
 *
 * @param frame The page around that place.
 * @param text What is there now: the part as it was unless it changed, and empty if it is gone.
 */
internal data class PageRegion(
    val frame: PageChunks.Frame,
    val text: String,
    val isChanged: Boolean,
)

/**
 * Finds the part [region] that is between the [frame]'s texts on a page in that page as it was [changed] elsewhere: by the
 * lines both have, so changes above, below, and in the part itself can be told apart however many there are. Every text
 * has `\n` line breaks.
 *
 * @param region What is there on the page, empty when it was cleared: its place is still known then, by the text before it.
 */
internal fun regionAfterChange(frame: PageChunks.Frame, region: String, changed: String): PageRegion {
    val new = changed.split('\n')
    if (region.isBlank()) {
        val head = frame.before.trimEnd('\n').takeIf { it.isNotEmpty() }?.split('\n').orEmpty()
        val old = frame.compose("").split('\n')
        return PageRegion(emptyFrameAt(new, endOfKeptBefore(old, new, keptLines(old, new), head.size)), "", isChanged = false)
    }
    val old = (frame.before + region + frame.after).split('\n')
    val start = frame.before.count { it == '\n' }
    val lines = region.split('\n')
    val kept = keptLines(old, new)
    val first = lines.indexOfFirst { it.isNotBlank() }
    val moved = kept[start + first] - first
    if (kept[start + first] >= 0 && moved >= 0 && moved + lines.size <= new.size && new.subList(moved, moved + lines.size) == lines) {
        return PageRegion(frameAround(changed, moved until moved + lines.size), region, isChanged = false)
    }
    var from = endOfKeptBefore(old, new, kept, start)
    var until = (start + lines.size..<old.size).firstOrNull { kept[it] >= 0 && old[it].isNotBlank() }?.let { kept[it] } ?: new.size
    while (from < until && new[from].isBlank()) from++
    while (until > from && new[until - 1].isBlank()) until--
    if (from == until) return PageRegion(emptyFrameAt(new, endOfKeptBefore(old, new, kept, start)), "", isChanged = true)
    return PageRegion(frameAround(changed, from until until), new.subList(from, until).joinToString("\n"), isChanged = true)
}

private fun frameAround(page: String, lines: IntRange) = PageChunks.frameOf(page, PageChunks.Chunk(lines, ""))

/**
 * The frame of a chunk put before line [index] of the page made of [lines], a blank line away from what is around it.
 */
private fun emptyFrameAt(lines: List<String>, index: Int): PageChunks.Frame {
    val head = lines.take(index).joinToString("\n").trimEnd('\n')
    val tail = lines.drop(index).joinToString("\n").trimStart('\n')
    return PageChunks.Frame(if (head.isEmpty()) "" else head + "\n\n", if (tail.isEmpty()) "\n" else "\n\n" + tail)
}

/**
 * The line of [new] after the last one with a text that was kept of the first [count] of [old]. Blank lines tell no place,
 * since any two are alike.
 */
private fun endOfKeptBefore(old: List<String>, new: List<String>, kept: IntArray, count: Int): Int =
    ((minOf(count, old.size) - 1) downTo 0).firstOrNull { kept[it] >= 0 && old[it].isNotBlank() }?.let { minOf(kept[it] + 1, new.size) } ?: 0

/**
 * The line of [new] each line of [old] is, or -1 for one that is gone. Only the lines between what the two start and end
 * with alike are compared one by one, and none of them if they are too many to.
 */
private fun keptLines(old: List<String>, new: List<String>): IntArray {
    val shortest = minOf(old.size, new.size)
    var head = 0
    while (head < shortest && old[head] == new[head]) head++
    var tail = 0
    while (tail < shortest - head && old[old.size - 1 - tail] == new[new.size - 1 - tail]) tail++
    val kept = IntArray(old.size) { index ->
        when {
            index < head -> index
            index >= old.size - tail -> index - old.size + new.size
            else -> -1
        }
    }
    val before = old.subList(head, old.size - tail).joinToString("\n")
    val after = new.subList(head, new.size - tail).joinToString("\n")
    if (head + tail >= shortest || !LineDiff.isSmallEnough(before, after)) return kept
    var oldIndex = head
    var newIndex = head
    LineDiff.of(before, after).forEach { line ->
        when (line.kind) {
            LineDiff.Kind.SAME -> kept[oldIndex++] = newIndex++
            LineDiff.Kind.REMOVED -> oldIndex++
            LineDiff.Kind.ADDED -> newIndex++
        }
    }
    return kept
}

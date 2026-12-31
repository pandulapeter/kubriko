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

import com.pandulapeter.kubrikoCreator.project.keptLines
import com.pandulapeter.kubrikoCreator.screenplay.PageChunks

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
 * lines both have, so changes above, below, and in the part itself can be told apart however many there are, and between
 * those by its chunks ([chunksAfterChange]), so that the chunks next to it stay out of it even when they changed too. Every
 * text has `\n` line breaks.
 *
 * @param region What is there on the page, empty when it was cleared: its place is still known then, by the text before it.
 */
internal fun regionAfterChange(frame: PageChunks.Frame, region: String, changed: String): PageRegion {
    val new = changed.split('\n')
    if (region.isBlank()) {
        val head = frame.before.trimEnd('\n').takeIf { it.isNotEmpty() }?.split('\n').orEmpty()
        val old = frame.compose("").split('\n')
        val kept = keptLines(old, new)
        return PageRegion(emptyFrameAt(new, lastKeptBefore(old, kept, head.size)?.let { kept[it] + 1 } ?: 0), "", isChanged = false)
    }
    val old = (frame.before + region + frame.after).split('\n')
    val start = frame.before.count { it == '\n' }
    val lines = region.split('\n')
    val end = start + lines.size
    val kept = keptLines(old, new)
    val first = lines.indexOfFirst { it.isNotBlank() }
    val moved = kept[start + first] - first
    if (kept[start + first] >= 0 && moved >= 0 && moved + lines.size <= new.size && new.subList(moved, moved + lines.size) == lines) {
        return PageRegion(frameAround(changed, moved until moved + lines.size), region, isChanged = false)
    }
    val lastBefore = lastKeptBefore(old, kept, start)
    val firstAfter = (end until old.size).firstOrNull { kept[it] >= 0 && old[it].isNotBlank() }
    val from = lastBefore?.let { kept[it] + 1 } ?: 0
    val chunks = PageChunks.of(new.textOf(from until (firstAfter?.let(kept::get) ?: new.size)))
    val range = chunksAfterChange(
        before = chunkTextsOf(old.textOf((lastBefore ?: -1) + 1 until start)),
        region = chunkTextsOf(region),
        after = chunkTextsOf(old.textOf(end until (firstAfter ?: old.size))),
        changed = chunks.map { it.text },
    )
    if (range.isEmpty()) {
        val place = from + (chunks.getOrNull(range.first)?.lines?.first ?: chunks.lastOrNull()?.lines?.last?.plus(1) ?: 0)
        return PageRegion(emptyFrameAt(new, place), "", isChanged = true)
    }
    val firstLine = from + chunks[range.first].lines.first
    var lastLine = from + chunks[range.last].lines.last
    while (new[lastLine].isBlank()) lastLine--
    val text = new.textOf(firstLine..lastLine)
    return PageRegion(frameAround(changed, firstLine..lastLine), text, isChanged = text != region)
}

private fun List<String>.textOf(lines: IntRange) = subList(lines.first, lines.last + 1).joinToString("\n")

private fun chunkTextsOf(text: String) = PageChunks.of(text).map { it.text }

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
 * The last line with a text that was kept of the first [count] of [old]. Blank lines tell no place, since any two are alike.
 */
private fun lastKeptBefore(old: List<String>, kept: IntArray, count: Int): Int? =
    ((minOf(count, old.size) - 1) downTo 0).firstOrNull { kept[it] >= 0 && old[it].isNotBlank() }

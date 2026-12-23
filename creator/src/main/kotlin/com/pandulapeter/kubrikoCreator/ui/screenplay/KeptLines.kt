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

import com.pandulapeter.kubrikoCreator.template.LineDiff

/**
 * The line of [new] each line of [old] is, or -1 for one that is gone, in the order of both. The lines between what the two
 * start and end with alike are compared one by one, or by the lines each has only once and what is next to those if there
 * are too many to ([LineDiff.isSmallEnough]).
 */
internal fun keptLines(old: List<String>, new: List<String>): IntArray {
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
    if (head + tail >= shortest) return kept
    val before = old.subList(head, old.size - tail).joinToString("\n")
    val after = new.subList(head, new.size - tail).joinToString("\n")
    if (!LineDiff.isSmallEnough(before, after)) {
        keepUniqueLines(old, new, kept, head, oldEnd = old.size - tail, newEnd = new.size - tail)
        return kept
    }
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

/**
 * Sets in [kept] the lines both texts have exactly once from [start] on, as many as keep their order, then the equal lines
 * right before and after a kept one.
 */
private fun keepUniqueLines(old: List<String>, new: List<String>, kept: IntArray, start: Int, oldEnd: Int, newEnd: Int) {
    val newLines = uniqueLines(new, start, newEnd)
    val pairs = uniqueLines(old, start, oldEnd).mapNotNull { (line, oldIndex) -> newLines[line]?.let { oldIndex to it } }
    val isTaken = BooleanArray(newEnd)
    fun keep(oldIndex: Int, newIndex: Int) {
        kept[oldIndex] = newIndex
        isTaken[newIndex] = true
    }
    longestInOrder(pairs).forEach { (oldIndex, newIndex) -> keep(oldIndex, newIndex) }
    for (index in start until oldEnd) {
        if (kept[index] >= 0) continue
        val next = if (index == start) start else kept[index - 1].takeIf { it >= 0 }?.plus(1) ?: continue
        if (next < newEnd && !isTaken[next] && old[index] == new[next]) keep(index, next)
    }
    for (index in oldEnd - 1 downTo start) {
        if (kept[index] >= 0) continue
        val previous = if (index == oldEnd - 1) newEnd - 1 else kept[index + 1].takeIf { it >= 0 }?.minus(1) ?: continue
        if (previous >= start && !isTaken[previous] && old[index] == new[previous]) keep(index, previous)
    }
}

/**
 * The lines with a text that are among [lines] once from [start] until [end], in their order, with where each is.
 */
private fun uniqueLines(lines: List<String>, start: Int, end: Int): Map<String, Int> {
    val indices = LinkedHashMap<String, Int>()
    for (index in start until end) if (lines[index].isNotBlank()) indices[lines[index]] = if (lines[index] in indices) -1 else index
    return indices.filterValues { it >= 0 }
}

/**
 * The most of [pairs], in the order of their first numbers, whose second numbers rise too.
 */
private fun longestInOrder(pairs: List<Pair<Int, Int>>): List<Pair<Int, Int>> {
    val lastOfLength = ArrayList<Int>()
    val previous = IntArray(pairs.size) { -1 }
    pairs.forEachIndexed { index, (_, second) ->
        val length = lastOfLength.binarySearch { pairs[it].second.compareTo(second) }.let { if (it < 0) -it - 1 else it }
        if (length > 0) previous[index] = lastOfLength[length - 1]
        if (length == lastOfLength.size) lastOfLength += index else lastOfLength[length] = index
    }
    return generateSequence(lastOfLength.lastOrNull()) { previous[it].takeIf { index -> index >= 0 } }.map(pairs::get).toList().asReversed()
}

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

/**
 * Which of the chunks [changed] the chunks [region] became, when [before], [region], and [after] together became [changed]
 * and none of them stayed as it was: those in the same places when there are as many, unless others are clearly more alike,
 * and otherwise the most alike. An empty range, where the region was, when it is gone: nothing is like it, or what is most
 * like it is more like one of its neighbors.
 */
internal fun chunksAfterChange(before: List<String>, region: List<String>, after: List<String>, changed: List<String>): IntRange {
    val size = minOf(region.size, changed.size)
    if (size == 0) return 0 until 0
    val wanted = LetterPairs(region.joined())
    val windows = (0..changed.size - size).map { LetterPairs(changed.subList(it, it + size).joined()) }
    val likeness = windows.map(wanted::likenessTo)
    val best = likeness.indices.maxBy(likeness::get)
    val isAnyAlike = likeness[best] >= ALIKE
    val place = before.size
    if (changed.size == before.size + region.size + after.size && (!isAnyAlike || likeness[place] >= ALIKE)) return place until place + region.size
    if (!isAnyAlike) return minOf(place, changed.size).let { it until it }
    fun isCloser(neighbor: String) = LetterPairs(neighbor).likenessTo(windows[best]) > likeness[best]
    return when {
        before.any(::isCloser) -> best + size until best + size
        after.any(::isCloser) -> best until best
        else -> best until best + size
    }
}

private fun List<String>.joined() = joinToString("\n\n")

/**
 * The pairs of letters next to each other in a text, whatever their case, which two versions of one text mostly share.
 */
private class LetterPairs(text: String) {
    private val counts = HashMap<Int, Int>()
    private var size = 0

    init {
        " ${text.lowercase()} ".zipWithNext { first, second ->
            counts.merge(first.code shl Char.SIZE_BITS or second.code, 1, Int::plus)
            size++
        }
    }

    /**
     * How alike the texts are, from 0 (they share no pair) to 1 (they have the same ones).
     */
    fun likenessTo(other: LetterPairs): Float {
        val shared = counts.entries.sumOf { (pair, count) -> minOf(count, other.counts[pair] ?: 0) }
        return 2f * shared / (size + other.size)
    }
}

/**
 * How alike two texts are at least for one to be taken for the other after a change. Unrelated sentences of one language
 * stay below it.
 */
private const val ALIKE = 0.35f

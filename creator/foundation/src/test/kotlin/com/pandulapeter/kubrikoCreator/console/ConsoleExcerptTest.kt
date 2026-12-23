/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.console

import com.pandulapeter.kubrikoCreator.foundation.englishWith
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ConsoleExcerptTest {
    private fun log(number: Int) = ConsoleEntry.Log("Tick $number", source = null, isImportant = false)

    private fun problem(number: Int) = ConsoleEntry.Problem("Problem $number", location = null)

    private fun excerptOf(entries: List<ConsoleEntry>) = ConsoleExcerpt(maximumLength = 10_000).apply { entries.forEach { add(it) } }.entries()

    private fun leftOutCountOf(entry: ConsoleEntry) = (entry as? ConsoleEntry.Status)?.run { text.englishWith(arguments) }?.let { Regex("\\d+").find(it) }?.value?.toInt() ?: 0

    @Test
    fun whatFitsIsToldWhole() {
        val entries = List(20) { log(it) } + problem(20)
        assertEquals(entries, excerptOf(entries))
    }

    @Test
    fun theFirstAndTheLastEntriesStayAroundTheCountOfThoseLeftOut() {
        val all = List(5_000) { log(it) }
        val told = excerptOf(all)
        val gap = told.indices.single { leftOutCountOf(told[it]) > 0 }
        val lastCount = told.size - gap - 1
        assertEquals(all.take(gap), told.take(gap))
        assertEquals(all.takeLast(lastCount), told.takeLast(lastCount))
        assertEquals(all.size, gap + leftOutCountOf(told[gap]) + lastCount)
        assertTrue(minOf(gap, lastCount) > 20 && told.size < 200, "$gap first and $lastCount last entries")
    }

    @Test
    fun errorsStayWhileSomethingElseCanGo() {
        val all = List(5_000) { if (it % 500 == 250) problem(it) else log(it) }
        val told = excerptOf(all)
        assertEquals(all.filterIsInstance<ConsoleEntry.Problem>(), told.filterIsInstance<ConsoleEntry.Problem>())
        assertEquals(all.size, told.sumOf { entry -> leftOutCountOf(entry).takeIf { it > 0 } ?: 1 })
        assertEquals(listOf(log(0), log(4_999)), listOf(told.first(), told.last()))
    }

    @Test
    fun errorsAloneAreBoundedToo() {
        val all = listOf(log(0)) + List(5_000) { problem(it) } + log(1)
        val told = excerptOf(all)
        assertTrue(told.size in 20..200, "${told.size} entries")
        assertEquals(listOf(log(0), problem(0)), told.take(2))
        assertEquals(listOf(problem(4_999), log(1)), told.takeLast(2))
    }
}

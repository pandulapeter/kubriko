/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

/**
 * What a [KotlinScanner] found out on the ways it took through a text of [length] characters. Where a comment, a string, or a
 * block of code ends depends only on what it is (its mode) and on what follows, so each place is gone past once in each
 * mode, however often something that never ends sends the scanner back.
 */
internal class ScanMemory(private val length: Int, modeCount: Int) {
    private val entriesAt = arrayOfNulls<IntArray>(modeCount)

    /**
     * Where each entry (a comment, string, or block of code that was read) ended, counted from 1.
     */
    private var ends = IntArray(64)
    private var entryCount = 0
    private var openEntries = IntArray(16)
    private var openCount = 0

    fun open() {
        if (++entryCount == ends.size) ends = ends.copyOf(entryCount * 2)
        if (openCount == openEntries.size) openEntries = openEntries.copyOf(openCount * 2)
        openEntries[openCount++] = entryCount
    }

    fun close(end: Int) {
        ends[openEntries[--openCount]] = end
    }

    /**
     * Notes that nothing open now ever ends.
     */
    fun closeAll() {
        while (openCount > 0) close(NEVER)
    }

    /**
     * Where what is read in [mode] ends when it goes on at [index], or [NEVER], or [UNKNOWN] for the first one that does, which
     * is the one opened last.
     */
    fun endFrom(index: Int, mode: Int): Int {
        val entries = entriesAt[mode] ?: IntArray(length).also { entriesAt[mode] = it }
        val entry = entries[index]
        if (entry != 0) return ends[entry]
        entries[index] = openEntries[openCount - 1]
        return UNKNOWN
    }

    companion object {
        const val UNKNOWN = 0
        const val NEVER = -1
    }
}

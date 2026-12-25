/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.console.ConsoleExcerpt
import com.pandulapeter.kubrikoCreator.console.ConsoleLines
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The lines of the workspace console, oldest first, at most [capacity] of them, and the recordings the AI's action tools
 * take of them. A game may log every frame, from any thread, so adding a line copies nothing: the lines live in an
 * array that later lines only ever go after, and each [lines] shows a part of it that never changes.
 */
internal class ConsoleLog(private val capacity: Int = CONSOLE_SIZE) {
    private val lock = Any()
    private var storage = newStorage()
    private var start = 0
    private var end = 0
    private var revision = 0L
    private var addedCount = 0L
    private var firstLogNumber: Long? = null
    private var isLogAwaited = true
    private var latestProblem: ConsoleEntry.Failing? = null
    private var latestProblemNumber = -1L
    private var problemCount = 0
    private var firstProblem: ConsoleEntry.Failing? = null
    private var firstProblemNumber = -1L
    private val _lines = MutableStateFlow(ConsoleLines())
    val lines: StateFlow<ConsoleLines> = _lines.asStateFlow()
    private val recordings = CopyOnWriteArrayList<ConsoleExcerpt>()

    init {
        require(capacity > 0) { "The console has to keep at least one line." }
    }

    /**
     * Adds [added] as plain text, with the middle left out of a very long one, of which the recordings keep more.
     */
    fun append(added: ConsoleEntry) {
        val whole = added.asPlainText()
        val entry = whole.shortenedTo(MAXIMUM_CONSOLE_TEXT_LENGTH)
        synchronized(lock) {
            if (end == storage.size) {
                // The lines shown so far keep the old array, so the ones kept move to a new one rather than within it.
                storage = newStorage().also { System.arraycopy(storage, start, it, 0, end - start) }
                end -= start
                start = 0
            }
            storage[end++] = entry
            if (end - start > capacity) start++
            when {
                entry is ConsoleEntry.Failing -> {
                    latestProblem = entry
                    latestProblemNumber = addedCount
                    countProblem(entry)
                }
                entry is ConsoleEntry.Status && !entry.isError -> latestProblem = null
                entry is ConsoleEntry.Log && entry.isImportant && isLogAwaited -> {
                    firstLogNumber = addedCount
                    isLogAwaited = false
                }
            }
            addedCount++
            publish()
        }
        if (recordings.isNotEmpty()) {
            val recorded = whole.shortenedTo(MAXIMUM_RECORDED_TEXT_LENGTH)
            recordings.forEach { synchronized(it) { it.add(recorded) } }
        }
    }

    fun clear() {
        synchronized(lock) {
            storage = newStorage()
            start = 0
            end = 0
            forgetProblems()
            firstLogNumber = null
            isLogAwaited = true
            publish()
        }
    }

    /**
     * Starts a new session, once its game is up (whether played or not), so that the first important line it logs
     * ([ConsoleLines.firstLogNumber]) is its own rather than one a game before it left behind; clearing the console does
     * the same.
     */
    fun startPlaySession() {
        synchronized(lock) { isLogAwaited = true }
    }

    /**
     * Forgets the problems of the build before the one that starts now ([ConsoleLines.problemCount]). Nothing else but
     * [clear] does: a game that was stopped, say, leaves the build that failed while it ran as it was.
     */
    fun startBuild() {
        synchronized(lock) {
            forgetProblems()
            publish()
        }
    }

    /**
     * Counts [entry], the newest line, among the last build's problems. A game that failed to start stands for itself, since no
     * build reported it, and only while the build has none.
     */
    private fun countProblem(entry: ConsoleEntry.Failing) {
        if (firstProblem is ConsoleEntry.SessionFailure) problemCount = 0
        if (entry is ConsoleEntry.SessionFailure && problemCount > 0) return
        if (problemCount++ == 0) {
            firstProblem = entry
            firstProblemNumber = addedCount
        }
    }

    private fun forgetProblems() {
        latestProblem = null
        problemCount = 0
        firstProblem = null
    }

    private fun publish() {
        val firstNumber = addedCount - (end - start)
        _lines.value = ConsoleLines(
            revision = ++revision,
            entries = ConsoleWindow(storage, start, end),
            firstNumber = firstNumber,
            firstLogNumber = firstLogNumber,
            latestProblem = latestProblem?.takeIf { latestProblemNumber >= firstNumber },
            problemCount = problemCount,
            firstProblem = firstProblem,
            firstProblemNumber = firstProblemNumber.takeIf { firstProblem != null && it >= firstNumber },
        )
    }

    /**
     * Runs [action], and returns its result with the lines appended meanwhile, or as many of them as a [ConsoleExcerpt] keeps.
     */
    suspend fun <T> record(action: suspend () -> T): Pair<T, List<ConsoleEntry>> {
        val recording = ConsoleExcerpt()
        recordings += recording
        return try {
            val result = action()
            result to synchronized(recording) { recording.entries() }
        } finally {
            recordings.removeIf { it === recording }
        }
    }

    private fun newStorage() = arrayOfNulls<ConsoleEntry>(capacity * 2)

    /**
     * The lines from [start] to [end] of [storage], which nothing writes to again: one object per line added, where a
     * view of the standard library's would take two and check for changes on every read.
     */
    private class ConsoleWindow(
        private val storage: Array<ConsoleEntry?>,
        private val start: Int,
        private val end: Int,
    ) : AbstractList<ConsoleEntry>(), RandomAccess {
        override val size get() = end - start

        override fun get(index: Int): ConsoleEntry {
            if (index !in 0..<size) throw IndexOutOfBoundsException("Index $index of $size lines.")
            return checkNotNull(storage[start + index])
        }
    }

    private companion object {
        const val CONSOLE_SIZE = 2000
    }
}

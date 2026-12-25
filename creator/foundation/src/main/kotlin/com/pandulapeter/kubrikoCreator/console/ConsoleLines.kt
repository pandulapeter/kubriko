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

/**
 * What the console shows: its [entries], oldest first, and a [revision] that every change raises, so that two of them
 * are told apart by it alone rather than by comparing their lines, which a game logging the same line every frame would
 * make both slow and wrong.
 *
 * @param firstNumber The number of the first of [entries] among every line ever added, so that a line keeps its number
 *   while older ones are dropped.
 * @param firstLogNumber The number of the first important line the game logged ([ConsoleEntry.Log]) since it was started or the
 *   console cleared, if any, so that only that one opens the console by itself however often the console is shown again.
 * @param latestProblem The newest [ConsoleEntry.Failing] line among [entries], unless a status that isn't an error came
 *   after it (something went well since), kept as lines are added rather than looked for among them.
 * @param problemCount How many problems the last build reported ([ConsoleEntry.Problem]), whether or not [entries] still has
 *   them all, until the next one starts, or, if it reported none, 1 for a game that failed to start ([ConsoleEntry.SessionFailure]).
 * @param firstProblem The first of those lines.
 * @param firstProblemNumber The number of the [firstProblem], while it is among [entries].
 */
public data class ConsoleLines(
    val revision: Long = 0,
    val entries: List<ConsoleEntry> = emptyList(),
    val firstNumber: Long = 0,
    val firstLogNumber: Long? = null,
    val latestProblem: ConsoleEntry.Failing? = null,
    val problemCount: Int = 0,
    val firstProblem: ConsoleEntry.Failing? = null,
    val firstProblemNumber: Long? = null,
) {
    /**
     * Equal when everything but the lines is, and the lines are the same list or, failing that, equal: a console's lines
     * are only ever compared with an earlier revision's, whose [revision] already differs.
     */
    override fun equals(other: Any?): Boolean = this === other || (
        other is ConsoleLines &&
            revision == other.revision &&
            firstNumber == other.firstNumber &&
            firstLogNumber == other.firstLogNumber &&
            latestProblem == other.latestProblem &&
            problemCount == other.problemCount &&
            firstProblem == other.firstProblem &&
            firstProblemNumber == other.firstProblemNumber &&
            entries.size == other.entries.size &&
            (entries === other.entries || entries == other.entries)
        )

    /**
     * Left out of [entries], which may hold thousands of lines: equal ones have equal revisions and sizes anyway.
     */
    override fun hashCode(): Int = 31 * revision.hashCode() + entries.size
}

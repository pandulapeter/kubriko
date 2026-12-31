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

/**
 * The page [base] with both what was changed in it here ([mine]) and elsewhere ([theirs]), by their lines. Where both
 * changed the same lines, both are kept, [theirs] first. Every text has `\n` line breaks.
 */
internal fun mergedPage(base: String, mine: String, theirs: String): String {
    val old = base.split('\n')
    val my = mine.split('\n')
    val their = theirs.split('\n')
    val keptInMine = keptLines(old, my)
    val keptInTheirs = keptLines(old, their)
    val merged = ArrayList<String>()
    var oldStart = 0
    var myStart = 0
    var theirStart = 0
    for (line in 0..old.size) {
        val isEnd = line == old.size
        if (!isEnd && (keptInMine[line] < 0 || keptInTheirs[line] < 0)) continue
        val myEnd = if (isEnd) my.size else keptInMine[line]
        val theirEnd = if (isEnd) their.size else keptInTheirs[line]
        merged += mergedLines(old.subList(oldStart, line), my.subList(myStart, myEnd), their.subList(theirStart, theirEnd))
        if (!isEnd) merged += old[line]
        oldStart = line + 1
        myStart = myEnd + 1
        theirStart = theirEnd + 1
    }
    return merged.joinToString("\n")
}

private fun mergedLines(base: List<String>, mine: List<String>, theirs: List<String>): List<String> = when {
    mine == base || mine == theirs -> theirs
    theirs == base -> mine
    mine.all(String::isBlank) -> theirs
    theirs.all(String::isBlank) -> mine
    else -> theirs.dropLastWhile(String::isBlank) + "" + mine.dropWhile(String::isBlank)
}

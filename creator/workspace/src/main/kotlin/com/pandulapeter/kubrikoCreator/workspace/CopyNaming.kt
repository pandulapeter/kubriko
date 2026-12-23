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

/**
 * The name a copy of what is called [name] gets: `BallCopy` with the [suffix] `Copy`, then `BallCopy2`, `BallCopy3`, and
 * so on, the first that [isTaken] doesn't take. A copy's own copy counts on (`BallCopy2`) rather than growing longer.
 *
 * @param numberSeparator What is between the suffix and its number.
 */
internal fun freeCopyName(name: String, suffix: String, numberSeparator: String, isTaken: (String) -> Boolean): String {
    val ending = Regex("${Regex.escape(suffix)}(${Regex.escape(numberSeparator)}\\d+)?$")
    val firstCopy = name.replace(ending, "").ifEmpty { name } + suffix
    return generateSequence(1) { it + 1 }.map { if (it == 1) firstCopy else "$firstCopy$numberSeparator$it" }.first { !isTaken(it) }
}

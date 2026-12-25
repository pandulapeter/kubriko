/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

/**
 * A name something new can take: [base], or [base] with the lowest number after it that no name in [taken] has, ignoring case
 * as names are compared.
 */
internal fun freeNameAmong(taken: Collection<String>, base: String): String {
    val lowercase = taken.mapTo(HashSet()) { it.lowercase() }
    return generateSequence(1) { it + 1 }.map { if (it == 1) base else "$base$it" }.first { it.lowercase() !in lowercase }
}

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

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * How much work a text takes, counted in characters looked at, since a file that takes seconds holds up everything that
 * reads the project.
 */
class KotlinScannerTest {

    @Test
    fun textsMadeToSendTheScannerBackTakeWorkInProportionToTheirLength() = listOf(
        "/*\n",
        "\"\"\"$[\n",
        "\"$[\n",
        "\"$[ ",
        "\"$[",
        "\"$[{",
        "\"/*\"\n*/*\n",
        "/*\"$[\n\"\"\"$[{\n",
        "\"$[/*\n*/*\"",
        "$$$$$\"$[\n",
        "/*/",
        "'\\",
        "'a'",
        "`",
        "\"",
    ).forEach { assertInProportion("/*\n" + it.replace("$[", "$" + "{").repeat(LENGTH / it.length)) }

    @Test
    fun anyMixOfWhatStartsAndEndsStringsAndCommentsTakesWorkInProportionToItsLength() {
        val random = Random(3)
        repeat(40) {
            val parts = PARTS.shuffled(random).take(random.nextInt(3, 9))
            assertInProportion(buildString { while (length < LENGTH) append(parts.random(random)) })
        }
    }

    private fun assertInProportion(text: String) = listOf(false, true).forEach { isGroovy ->
        val steps = KotlinScanner(text, isGroovy).steps
        assertTrue(steps <= 12L * text.length, "$steps characters are looked at in ${text.length}: ${text.take(40)}")
    }

    private companion object {
        const val LENGTH = 50_000
        val PARTS = listOf("\"", "\"\"\"", "/*", "*/", "//", "\n", "'", "'''", "`", "$" + "{", "$", "{", "}", "a", "\\", " ")
    }
}

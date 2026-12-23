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

import kotlin.test.Test
import kotlin.test.assertEquals

class TerminalTextTest {

    @Test
    fun linksAreKeptAndEscapeSequencesDropped() {
        val url = "https://claude.com/cai/oauth/authorize?code=true"
        val raw = "\u001B[1mOpening browser\u001B[0m…\nVisit: \u001B]8;;$url\u0007$url\u001B]8;;\u0007\nPaste code here if prompted > "
        val text = TerminalText.of(raw)
        assertEquals("Opening browser…\nVisit: $url\nPaste code here if prompted > ", text.text)
        assertEquals(listOf(url), text.links)
    }

    @Test
    fun aLineWrittenOverShowsItsLastVersion() {
        assertEquals("one\nthree\n", TerminalText.of("one\ntwo\rthree\r\n").text)
    }

    @Test
    fun bareLinksAreFoundAndAnUnfinishedSequenceIsTolerated() {
        val text = TerminalText.of("Go to https://example.com/login now\n\u001B]8;;https://exa")
        assertEquals("Go to https://example.com/login now\n", text.text)
        assertEquals(listOf("https://exa", "https://example.com/login"), text.links)
    }
}

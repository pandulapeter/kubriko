/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.components

import java.awt.datatransfer.Clipboard
import java.awt.datatransfer.ClipboardOwner
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import kotlin.test.Test
import kotlin.test.assertEquals

class ClipboardTest {

    @Test
    fun aTextIsPutOnTheClipboardAsItIs() {
        val clipboard = Clipboard("test")
        clipboard.copy("first\nsecond")
        assertEquals("first\nsecond", clipboard.getData(DataFlavor.stringFlavor))
    }

    @Test
    fun aClipboardAnotherAppHoldsIsLeftAlone() {
        val clipboard = object : Clipboard("busy") {
            var attempts = 0

            override fun setContents(contents: Transferable?, owner: ClipboardOwner?) {
                attempts++
                throw IllegalStateException("cannot open system clipboard")
            }
        }
        clipboard.copy("text")
        assertEquals(1, clipboard.attempts)
    }
}

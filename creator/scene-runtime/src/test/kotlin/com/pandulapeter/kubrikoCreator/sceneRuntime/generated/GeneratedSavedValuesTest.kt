/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.generated

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Runs what a saved game holds, as `codegen/GeneratedSavedValues.kt` among core's resources has it.
 */
class GeneratedSavedValuesTest {

    @Test
    fun whatIsPutInIsReadBackFromItsText() {
        val text = "a=b\nc\\d|e,f\r\"\u00e9 \ud83c\udf4e"
        val values = GeneratedSavedValues().apply {
            putNumber("number", -0.125f)
            putText("text", text)
            putText("empty", "")
            putToggle("toggle", true)
            putColor("color", Color(0x80123456))
            putNumbers("numbers", listOf(1f, 2.5f))
            putNumbers("noNumbers", emptyList())
            putTexts("texts", listOf(text, "", text))
            putTexts("oneEmptyText", listOf(""))
            putTexts("noTexts", emptyList())
        }
        val read = GeneratedSavedValues.of(values.toText())
        assertEquals(-0.125f, read.number("number", 0f))
        assertEquals(text, read.text("text", ""))
        assertEquals("", read.text("empty", "other"))
        assertEquals(true, read.toggle("toggle", false))
        assertEquals(Color(0x80123456), read.color("color", Color.Red))
        assertEquals(listOf(1f, 2.5f), read.numbers("numbers", emptyList()))
        assertEquals(emptyList(), read.numbers("noNumbers", listOf(1f)))
        assertEquals(listOf(text, "", text), read.texts("texts", emptyList()))
        assertEquals(listOf(""), read.texts("oneEmptyText", emptyList()))
        assertEquals(emptyList(), read.texts("noTexts", listOf("a")))
        assertEquals(values.toText(), read.toText())
    }

    @Test
    fun whatAnotherGameHoldsOfOneThingIsTakenOver() {
        val from = GeneratedSavedValues().apply {
            putNumber("Ann.miles", 2f)
            putNumber("Anna.miles", 3f)
        }
        val values = GeneratedSavedValues().apply { putAll(from, prefix = "Ann.") }
        assertEquals(listOf(2f, 0f), listOf(values.number("Ann.miles", 0f), values.number("Anna.miles", 0f)))
    }

    @Test
    fun whatIsMissingOrOfAnotherKindIsWhatItStartsWith() {
        val values = GeneratedSavedValues.of(GeneratedSavedValues().apply { putText("name", "Ann") }.toText())
        assertEquals(4f, values.number("name", 4f))
        assertEquals(4f, values.number("missing", 4f))
        assertEquals("Bo", values.text("missing", "Bo"))
        assertEquals(listOf(2f), values.numbers("name", listOf(2f)))
        val color = GeneratedSavedValues().apply { putColor("tint", Color.Red) }
        assertEquals(1f, color.number("tint", 1f), "A color is a number too, but no number Property's.")
        assertEquals(1f, GeneratedSavedValues.of("nothing it wrote").number("name", 1f))
    }
}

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

/**
 * What a saved game holds: values by their names, as text.
 */
class GeneratedSavedValues {
    private val texts = LinkedHashMap<String, String>()

    /**
     * Whether this is what a new game starts with, which is everything as it is at first.
     */
    val isEmpty: Boolean get() = texts.isEmpty()

    fun putNumber(name: String, value: Float) = put(name, NUMBER, value.toString())

    fun putText(name: String, value: String) = put(name, TEXT, value)

    fun putToggle(name: String, value: Boolean) = put(name, TOGGLE, value.toString())

    fun putColor(name: String, value: Color) = put(name, COLOR, value.value.toString())

    fun putNumbers(name: String, values: List<Float>) = put(name, NUMBERS, lines(values.map { it.toString() }))

    fun putTexts(name: String, values: List<String>) = put(name, TEXTS, lines(values))

    /**
     * Puts everything [values] has under a name beginning with [prefix].
     */
    fun putAll(values: GeneratedSavedValues, prefix: String) = values.texts.forEach { (name, text) -> if (name.startsWith(prefix)) texts[name] = text }

    /**
     * The number saved as [name], or [startingValue] if there is none, as in a game saved before the project had it, or something of
     * another kind was saved as that.
     */
    fun number(name: String, startingValue: Float): Float = valueOf(name, NUMBER)?.toFloatOrNull() ?: startingValue

    fun text(name: String, startingValue: String): String = valueOf(name, TEXT) ?: startingValue

    fun toggle(name: String, startingValue: Boolean): Boolean = valueOf(name, TOGGLE)?.toBooleanStrictOrNull() ?: startingValue

    fun color(name: String, startingValue: Color): Color = valueOf(name, COLOR)?.toULongOrNull()?.let(::Color) ?: startingValue

    fun numbers(name: String, startingValue: List<Float>): List<Float> = valueOf(name, NUMBERS)?.let { text -> linesOf(text).mapNotNull { it.toFloatOrNull() } } ?: startingValue

    fun texts(name: String, startingValue: List<String>): List<String> = valueOf(name, TEXTS)?.let(::linesOf) ?: startingValue

    /**
     * Each value is kept after what tells its kind.
     */
    private fun put(name: String, kind: Char, value: String) {
        texts[name] = "$kind$value"
    }

    private fun valueOf(name: String, kind: Char) = texts[name]?.takeIf { it.startsWith(kind) }?.substring(1)

    fun toText(): String = texts.entries.joinToString("") { (name, value) -> "$name=${value.escaped()}\n" }

    companion object {
        private const val NUMBER = 'n'
        private const val TEXT = 't'
        private const val TOGGLE = 'b'
        private const val COLOR = 'c'
        private const val NUMBERS = 'N'
        private const val TEXTS = 'T'

        /**
         * What [text] holds, which [toText] made; a line that isn't a value is left out.
         */
        fun of(text: String): GeneratedSavedValues = GeneratedSavedValues().apply {
            text.split('\n').forEach { line ->
                val end = line.indexOf('=')
                if (end > 0) texts[line.substring(0, end)] = line.substring(end + 1).unescaped()
            }
        }

        private fun lines(values: List<String>) = values.joinToString("") { it.escaped() + "\n" }

        private fun linesOf(text: String) = text.split('\n').dropLast(1).map { it.unescaped() }

        private fun String.escaped() = replace("\\", "\\\\").replace("\n", "\\n")

        private fun String.unescaped(): String {
            if ('\\' !in this) return this
            val text = StringBuilder()
            var index = 0
            while (index < length) {
                val isEscape = this[index] == '\\' && index < lastIndex
                if (isEscape) index++
                text.append(if (isEscape && this[index] == 'n') '\n' else this[index])
                index++
            }
            return text.toString()
        }
    }
}

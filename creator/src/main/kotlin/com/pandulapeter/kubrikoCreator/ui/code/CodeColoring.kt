/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.code

import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.ui.text.SpanStyle
import com.pandulapeter.kubrikoCreator.code.CodeHighlighter
import com.pandulapeter.kubrikoCreator.code.CodeLanguage
import com.pandulapeter.kubrikoCreator.code.CodeToken

/**
 * Colors the code of [language] in the editor, and what the find bar found ([find]), without changing the text.
 */
internal class CodeColoring(
    private val language: CodeLanguage,
    private val colors: CodeColors,
    private val find: CodeFindState,
) : OutputTransformation {
    private val styles = colors.tokens.mapValues { (_, color) -> SpanStyle(color = color) }
    private var coloredText: String? = null
    private var tokens: List<CodeToken> = emptyList()

    override fun TextFieldBuffer.transformOutput() {
        val text = asCharSequence().toString()
        if (text != coloredText) {
            tokens = CodeHighlighter.tokensOf(text, language)
            coloredText = text
        }
        tokens.forEach { token -> styles[token.kind]?.let { addStyle(it, token.start, token.end) } }
        val matches = find.matchesIn(text)
        if (matches.isEmpty()) return
        val match = SpanStyle(background = colors.match)
        val currentMatch = SpanStyle(background = colors.currentMatch)
        matches.forEach { addStyle(if (it.first == originalSelection.min && it.last + 1 == originalSelection.max) currentMatch else match, it.first, it.last + 1) }
    }
}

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

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.pandulapeter.kubrikoCreator.code.CodeToken

/**
 * What the code editor colors: the kinds of [CodeToken], and what is behind the text.
 */
internal data class CodeColors(
    val tokens: Map<CodeToken.Kind, Color>,
    val match: Color,
    val currentMatch: Color,
    val currentLine: Color,
    val problemLine: Color,
)

@Composable
internal fun rememberCodeColors(): CodeColors {
    val scheme = MaterialTheme.colorScheme
    return remember(scheme) {
        CodeColors(
            tokens = if (scheme.surface.luminance() < 0.5f) darkTokens else lightTokens,
            match = scheme.tertiary.copy(alpha = 0.25f),
            currentMatch = scheme.tertiary.copy(alpha = 0.5f),
            currentLine = scheme.onSurface.copy(alpha = 0.05f),
            problemLine = scheme.error.copy(alpha = 0.12f),
        )
    }
}

private val darkTokens = mapOf(
    CodeToken.Kind.KEYWORD to Color(0xFFD8976F),
    CodeToken.Kind.COMMENT to Color(0xFF8C929B),
    CodeToken.Kind.TEXT to Color(0xFF7DBD86),
    CodeToken.Kind.NUMBER to Color(0xFF4DB8C4),
    CodeToken.Kind.ANNOTATION to Color(0xFFBDB76B),
    CodeToken.Kind.NAME to Color(0xFFCB8AC0),
)

private val lightTokens = mapOf(
    CodeToken.Kind.KEYWORD to Color(0xFF0B3FA8),
    CodeToken.Kind.COMMENT to Color(0xFF656A72),
    CodeToken.Kind.TEXT to Color(0xFF1B6E2B),
    CodeToken.Kind.NUMBER to Color(0xFF0E6472),
    CodeToken.Kind.ANNOTATION to Color(0xFF6B5E00),
    CodeToken.Kind.NAME to Color(0xFF7E1F7A),
)

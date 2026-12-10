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

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints

/**
 * [text] on one line, which loses its start to an ellipsis when it doesn't fit: for a path, whose end is what tells it
 * from the others. Compose's own `TextOverflow.StartEllipsis` cuts the end on the desktop.
 *
 * @param keptLength How many characters at the start of [text] are shown even when it is cut, which then starts after
 *   them (a label before a path).
 */
@Composable
public fun StartEllipsisText(
    text: String,
    modifier: Modifier = Modifier,
    keptLength: Int = 0,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
): Unit = BoxWithConstraints(
    modifier = modifier,
) {
    val measurer = rememberTextMeasurer()
    val maxWidth = constraints.maxWidth
    val shown = remember(text, keptLength, style, maxWidth, measurer) {
        if (maxWidth == Constraints.Infinity) {
            text
        } else {
            cutAtStart(text, keptLength) { measurer.measure(text = it, style = style, softWrap = false, maxLines = 1).size.width <= maxWidth }
        }
    }
    Text(text = shown, style = style, color = color, maxLines = 1, softWrap = false)
}

/**
 * [text] if it [fits], or else its first [keptLength] characters, an ellipsis, and as much of its end as fits with them.
 */
internal fun cutAtStart(text: String, keptLength: Int, fits: (String) -> Boolean): String {
    if (fits(text)) return text
    val kept = text.take(keptLength.coerceIn(0, text.length))
    fun cut(endLength: Int): String {
        val start = text.length - endLength
        // An ending that would start in the middle of a character made of two starts after it.
        val isSplitting = start in 1 until text.length && text[start].isLowSurrogate() && text[start - 1].isHighSurrogate()
        return kept + ELLIPSIS + text.substring(if (isSplitting) start + 1 else start)
    }
    var fitting = 0
    var tooLong = text.length - kept.length
    while (tooLong - fitting > 1) {
        val middle = (fitting + tooLong) / 2
        if (fits(cut(middle))) fitting = middle else tooLong = middle
    }
    return cut(fitting)
}

private const val ELLIPSIS = "…"

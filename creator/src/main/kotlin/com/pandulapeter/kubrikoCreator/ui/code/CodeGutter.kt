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

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp

/**
 * The numbers of the lines [layout] has, those with a problem ([problemLines]) in the error color. Only the ones the [scroll]
 * shows are measured and drawn, below its top however little room it takes.
 */
@Composable
internal fun CodeGutter(
    layout: () -> TextLayoutResult?,
    lineCount: Int,
    scroll: ScrollState,
    problemLines: Set<Int>,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer(cacheSize = MEASURED_NUMBERS)
    val digits = maxOf(MINIMUM_DIGITS, lineCount.toString().length)
    val digitWidth = remember(measurer, style) { measurer.measure("0", style).size.width }
    val color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
    val problemColor = MaterialTheme.colorScheme.error
    Spacer(
        modifier = modifier
            .width(with(LocalDensity.current) { (digitWidth * digits).toDp() } + GAP * 2)
            .drawBehind {
                val shown = layout() ?: return@drawBehind
                val first = shown.getLineForVerticalPosition(scroll.value.toFloat())
                val last = shown.getLineForVerticalPosition((scroll.value + scroll.viewportSize).toFloat())
                for (line in first..last) {
                    val number = measurer.measure((line + 1).toString(), style)
                    drawText(
                        textLayoutResult = number,
                        color = if (line + 1 in problemLines) problemColor else color,
                        topLeft = Offset(size.width - GAP.toPx() - number.size.width, shown.getLineTop(line)),
                    )
                }
            },
    )
}

private const val MINIMUM_DIGITS = 3
private const val MEASURED_NUMBERS = 200
private val GAP = 12.dp

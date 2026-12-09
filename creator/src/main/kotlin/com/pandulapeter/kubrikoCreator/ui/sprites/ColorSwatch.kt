/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.sprites

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.foundation.ColorHex
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import com.pandulapeter.kubrikoCreator.ui.components.checkerboard

/**
 * One color of the sprite editor, over the checkerboard so a see-through one shows as such: a click (or Enter while it
 * has the focus) chooses it for the left button, a right-click for the right one ([onChoose] with whether it is the right
 * one). While it is the left button's color ([isLeftButtonColor]) its top left corner is marked, while it is the right
 * one's its top right corner.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun ColorSwatch(
    color: Int,
    onChoose: (isSecondary: Boolean) -> Unit,
    size: Dp = 20.dp,
    isLeftButtonColor: Boolean = false,
    isRightButtonColor: Boolean = false,
) {
    val hex = ColorHex.format(color.toLong() and 0xFFFFFFFFL)
    WithTooltip(hex) {
        val isChosen = isLeftButtonColor || isRightButtonColor
        val markColor = MaterialTheme.colorScheme.primary
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(4.dp))
                .checkerboard(4.dp)
                .background(Color(color))
                .drawWithContent {
                    drawContent()
                    val mark = this.size.minDimension * CORNER_MARK_SIZE
                    if (isLeftButtonColor) drawPath(cornerMark(Offset.Zero, Offset(mark, 0f), Offset(0f, mark)), markColor)
                    if (isRightButtonColor) drawPath(cornerMark(Offset(this.size.width, 0f), Offset(this.size.width - mark, 0f), Offset(this.size.width, mark)), markColor)
                }
                .border(if (isChosen) 2.dp else 1.dp, if (isChosen) markColor else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(4.dp))
                .onPointerEvent(PointerEventType.Press) { event -> if (event.buttons.isSecondaryPressed) onChoose(true) }
                .clickable(role = Role.Button) { onChoose(false) }
                .semantics { contentDescription = hex },
        )
    }
}

private fun cornerMark(corner: Offset, alongTop: Offset, alongSide: Offset) = Path().apply {
    moveTo(corner.x, corner.y)
    lineTo(alongTop.x, alongTop.y)
    lineTo(alongSide.x, alongSide.y)
    close()
}

private const val CORNER_MARK_SIZE = 0.6f

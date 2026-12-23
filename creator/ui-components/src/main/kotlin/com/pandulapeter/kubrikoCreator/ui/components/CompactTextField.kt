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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.foundation.FieldEdits
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import com.pandulapeter.kubrikoCreator.ui.theme.fieldBorder
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.Res
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.action_clear_text
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.ic_close

/**
 * A desktop-sized text field: one line high, with an optional [label] inside it on the left and an optional
 * [placeholder] while it is empty. Its outline is in the error color while [isError], and else in the brand color while it
 * is focused. Multiple lines wrap, unless
 * [isWrapping] is false, as for code, when they scroll sideways instead. [isSecret] shows the text as dots, as for a key.
 * However narrow the field, the label leaves the text at least [MINIMUM_TEXT_WIDTH], ending in an ellipsis instead.
 * [isClearable] gives it a button at its end, shown while it holds text, that empties it, as for a search; its room is
 * kept while it is hidden, so the text never moves when it appears.
 *
 * @param textWidth How wide the text is, for a field as wide as its label and that, which then needs no width of its
 *   own; null for a field whose text takes whatever its width leaves.
 * @param isWaiting Whether something asked for beside what is typed is waited for, such as a rename: the field is marked then, as
 *   it is by itself once an edit typed into it has waited for a while.
 * @param leading What stands before the field inside its outline, beside the width [modifier] gives the field.
 */
@Composable
public fun CompactTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    isError: Boolean = false,
    isSingleLine: Boolean = true,
    isWrapping: Boolean = true,
    isSecret: Boolean = false,
    isClearable: Boolean = false,
    textWidth: Dp? = null,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    isWaiting: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
) {
    val edits = remember { FieldEdits() }
    CompactTextField(
        state = rememberFieldTextState(value, onValueChange, edits),
        modifier = modifier,
        label = label,
        placeholder = placeholder,
        isError = isError,
        isSingleLine = isSingleLine,
        isWrapping = isWrapping,
        isSecret = isSecret,
        isClearable = isClearable,
        textWidth = textWidth,
        textStyle = textStyle,
        isWaiting = rememberIsWaitingLong(edits) || isWaiting,
        leading = leading,
    )
}

/**
 * The [CompactTextField] of a [TextFieldState], for a caller that keeps the text, or places the cursor or the selection,
 * itself. [inputTransformation] changes what is typed before it reaches [state]. A quiet mark says that what was typed
 * [isWaiting] to be made.
 */
@Composable
public fun CompactTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    isError: Boolean = false,
    isSingleLine: Boolean = true,
    isWrapping: Boolean = true,
    isSecret: Boolean = false,
    isClearable: Boolean = false,
    textWidth: Dp? = null,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    inputTransformation: InputTransformation? = null,
    isWaiting: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
) {
    val onClear = remember(state, isClearable) { if (isClearable) state::clearText else null }
    val interactionSource = remember { MutableInteractionSource() }
    val decorator = TextFieldDecorator { innerTextField ->
        Decoration(
            interactionSource = interactionSource,
            isEmpty = state.text.isEmpty(),
            label = label,
            placeholder = placeholder,
            isError = isError,
            isSingleLine = isSingleLine,
            isWrapping = isWrapping,
            onClear = onClear,
            textWidth = textWidth,
            textStyle = textStyle,
            isOutlined = leading == null,
            isWaiting = isWaiting,
            innerTextField = innerTextField,
        )
    }
    val shownTextStyle = textStyle.copy(color = MaterialTheme.colorScheme.onSurface)
    val cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)
    OutlinedWith(leading, isError, interactionSource) {
        if (isSecret) {
            BasicSecureTextField(
                state = state,
                modifier = modifier,
                inputTransformation = inputTransformation,
                textStyle = shownTextStyle,
                cursorBrush = cursorBrush,
                interactionSource = interactionSource,
                decorator = decorator,
                textObfuscationMode = TextObfuscationMode.Hidden,
            )
        } else {
            BasicTextField(
                state = state,
                modifier = modifier,
                inputTransformation = inputTransformation,
                lineLimits = if (isSingleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.MultiLine(),
                textStyle = shownTextStyle,
                cursorBrush = cursorBrush,
                interactionSource = interactionSource,
                decorator = decorator,
            )
        }
    }
}

/**
 * [field] as it is, or, behind [leading], with an outline around both.
 */
@Composable
private fun OutlinedWith(
    leading: (@Composable () -> Unit)?,
    isError: Boolean,
    interactionSource: InteractionSource,
    field: @Composable () -> Unit,
) = if (leading == null) {
    field()
} else {
    Row(
        modifier = Modifier.clip(MaterialTheme.shapes.small).fieldOutline(isError, interactionSource),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        field()
    }
}

/**
 * The outline of a field whose focus [interactionSource] follows, stronger under the pointer.
 */
@Composable
private fun Modifier.fieldOutline(isError: Boolean, interactionSource: InteractionSource): Modifier {
    val isFocused by interactionSource.collectIsFocusedAsState()
    val hover = remember { MutableInteractionSource() }
    val isHovered by hover.collectIsHoveredAsState()
    return hoverable(hover)
        .border(if (isFocused) 1.5.dp else 1.dp, MaterialTheme.colorScheme.fieldBorder(isError, isFocused, isHovered), MaterialTheme.shapes.small)
}

@Composable
private fun Decoration(
    interactionSource: InteractionSource,
    isEmpty: Boolean,
    label: String?,
    placeholder: String?,
    isError: Boolean,
    isSingleLine: Boolean,
    isWrapping: Boolean,
    onClear: (() -> Unit)?,
    textWidth: Dp?,
    textStyle: TextStyle,
    isOutlined: Boolean,
    isWaiting: Boolean,
    innerTextField: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Layout(
        modifier = Modifier
            .heightIn(min = FIELD_HEIGHT)
            .then(if (isOutlined) Modifier.fieldOutline(isError, interactionSource) else Modifier)
            .waitingMark(isWaiting)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        content = {
            if (label != null) {
                Text(
                    modifier = Modifier.layoutId(LABEL_ID),
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(Modifier.layoutId(TEXT_ID).then(if (isWrapping) Modifier else Modifier.horizontalScroll(rememberScrollState()))) {
                if (isEmpty && placeholder != null) {
                    Text(
                        text = placeholder,
                        style = textStyle,
                        color = colors.onSurfaceVariant,
                        maxLines = if (isSingleLine) 1 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                innerTextField()
            }
            if (onClear != null) {
                ClearButton(modifier = Modifier.layoutId(CLEAR_ID), isShown = !isEmpty, onClick = onClear)
            }
        },
    ) { measurables, constraints ->
        val gap = LABEL_GAP.roundToPx()
        val clearPlaceable = measurables.firstOrNull { it.layoutId == CLEAR_ID }?.measure(Constraints())
        val clearSpace = clearPlaceable?.let { it.width + CLEAR_GAP.roundToPx() } ?: 0
        val fixedTextWidth = textWidth?.roundToPx()
        val reservedTextWidth = fixedTextWidth ?: MINIMUM_TEXT_WIDTH.roundToPx()
        val labelPlaceable = measurables.firstOrNull { it.layoutId == LABEL_ID }?.let { label ->
            val labelMaxWidth = if (constraints.hasBoundedWidth) (constraints.maxWidth - gap - reservedTextWidth - clearSpace).coerceAtLeast(0) else Constraints.Infinity
            label.measure(Constraints(maxWidth = labelMaxWidth, maxHeight = constraints.maxHeight))
        }
        val labelSpace = labelPlaceable?.let { it.width + gap } ?: 0
        val textPlaceable = measurables.first { it.layoutId == TEXT_ID }.measure(
            when {
                fixedTextWidth != null -> Constraints.fixedWidth(fixedTextWidth).copy(maxHeight = constraints.maxHeight)
                constraints.hasBoundedWidth -> Constraints.fixedWidth((constraints.maxWidth - labelSpace - clearSpace).coerceAtLeast(0)).copy(maxHeight = constraints.maxHeight)
                else -> Constraints(maxHeight = constraints.maxHeight)
            },
        )
        val width = constraints.constrainWidth(labelSpace + textPlaceable.width + clearSpace)
        val height = constraints.constrainHeight(maxOf(labelPlaceable?.height ?: 0, textPlaceable.height, clearPlaceable?.height ?: 0))
        layout(width, height) {
            fun top(placeableHeight: Int) = if (isSingleLine) (height - placeableHeight) / 2 else 0
            labelPlaceable?.placeRelative(0, top(labelPlaceable.height))
            textPlaceable.placeRelative(labelSpace, top(textPlaceable.height))
            clearPlaceable?.placeRelative(width - clearPlaceable.width, top(clearPlaceable.height))
        }
    }
}

/**
 * The [CompactTextField]'s button that empties it, fading in while [isShown] in room kept for it either way. It never
 * takes the focus, so the field keeps it; a hidden one is gone, so it neither offers its tooltip nor takes a click.
 */
@Composable
private fun ClearButton(
    isShown: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) = Box(modifier.size(CLEAR_SIZE)) {
    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn(CreatorMotion.short()),
        exit = fadeOut(CreatorMotion.short()),
    ) {
        IconActionButton(
            icon = Res.drawable.ic_close,
            label = Res.string.action_clear_text,
            onClick = onClick,
            isSmall = true,
            isFocusable = false,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * How high a one-line field is.
 */
internal val FIELD_HEIGHT = 32.dp

private val LABEL_GAP = 8.dp

private val CLEAR_GAP = 4.dp

private val CLEAR_SIZE = 20.dp

private const val LABEL_ID = "label"

private const val TEXT_ID = "text"

private const val CLEAR_ID = "clear"

/**
 * The least room a [CompactTextField]'s label leaves its text, so a long label can't hide what is typed.
 */
private val MINIMUM_TEXT_WIDTH = 40.dp

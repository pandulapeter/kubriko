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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.code.CodeLanguage
import kotlin.math.roundToInt

/**
 * The text of [state], colored as [language], beside the numbers of its lines, which never wrap: it scrolls both ways, following
 * the caret.
 *
 * @param name What screen readers call the field.
 * @param problemLines The lines the last build found something wrong in.
 * @param wordLines The lines declaring functions that Blocks can call.
 */
@Composable
internal fun CodeEditor(
    state: CodeEditorState,
    language: CodeLanguage,
    name: String,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    problemLines: Set<Int> = emptySet(),
    wordLines: Map<Int, KotlinWord> = emptyMap(),
) = BoxWithConstraints(modifier) {
    val colors = rememberCodeColors()
    val style = codeStyle()
    var layout by remember(state) { mutableStateOf<() -> TextLayoutResult?>({ null }) }
    val coloring = remember(state, language, colors) { CodeColoring(language, colors, state.find) }
    val viewportHeight = maxHeight
    val lineCount by remember(state) { derivedStateOf { state.draft.text.count { it == '\n' } + 1 } }
    FollowingTheCaret(state) { layout() }
    Row(
        modifier = Modifier.fillMaxSize().verticalScroll(state.verticalScroll),
    ) {
        CodeWordMarks(
            modifier = Modifier.padding(top = PADDING),
            lines = wordLines,
            layout = { layout() },
        )
        CodeGutter(
            modifier = Modifier.padding(top = PADDING),
            layout = { layout() },
            lineCount = lineCount,
            scroll = state.verticalScroll,
            problemLines = problemLines,
            style = style,
        )
        BoxWithConstraints {
            val viewportWidth = maxWidth
            BasicTextField(
                modifier = Modifier
                    .drawBehind {
                        layout()?.let { shown ->
                            if (state.draft.selection.collapsed) drawLine(shown, lineAt(shown, state.draft.selection.start), state.horizontalScroll, colors.currentLine)
                            problemLines.forEach { line -> if (line <= shown.lineCount) drawLine(shown, line - 1, state.horizontalScroll, colors.problemLine) }
                        }
                    }
                    .horizontalScroll(state.horizontalScroll)
                    .defaultMinSize(minWidth = viewportWidth, minHeight = viewportHeight)
                    .padding(end = CARET_ROOM, top = PADDING, bottom = PADDING)
                    .focusRequester(focusRequester)
                    .semantics { contentDescription = name }
                    .onPreviewKeyEvent { state.onKey(it, language) },
                state = state.draft,
                lineLimits = TextFieldLineLimits.MultiLine(),
                textStyle = style.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                inputTransformation = remember(state) { CodeTyping(state.history) },
                outputTransformation = coloring,
                onTextLayout = { getResult -> layout = getResult },
            )
        }
    }
}

/**
 * Keeps the caret in view as it moves, and shows the place asked for ([CodeEditorState.isRevealing]) with what is around it.
 */
@Composable
private fun FollowingTheCaret(state: CodeEditorState, layout: () -> TextLayoutResult?) {
    val density = LocalDensity.current
    LaunchedEffect(state, density) {
        var followed = state.draft.selection
        snapshotFlow { Triple(state.draft.selection, layout(), state.isRevealing) }.collect { (selection, shown, isRevealing) ->
            // The text is laid out a frame after it changed, which is told of again then.
            if (shown == null || shown.layoutInput.text.length != state.draft.text.length || (selection == followed && !isRevealing)) return@collect
            followed = selection
            val caret = shown.getCursorRect(selection.end)
            val padding = with(density) { PADDING.toPx() }
            val top = caret.top + padding
            val vertical = state.verticalScroll
            val line = caret.height
            when {
                isRevealing && (top - line < vertical.value || top + line * 2 > vertical.value + vertical.viewportSize) -> vertical.scrollTo((top - vertical.viewportSize / 3f).roundToInt())
                top - line < vertical.value -> vertical.scrollTo((top - line).roundToInt())
                top + line * 2 > vertical.value + vertical.viewportSize -> vertical.scrollTo((top + line * 2 - vertical.viewportSize).roundToInt())
            }
            val horizontal = state.horizontalScroll
            val room = with(density) { CARET_ROOM.toPx() }
            when {
                caret.left - room < horizontal.value -> horizontal.scrollTo((caret.left - room).roundToInt())
                caret.left + room > horizontal.value + horizontal.viewportSize -> horizontal.scrollTo((caret.left + room - horizontal.viewportSize).roundToInt())
            }
            if (isRevealing) state.onRevealed()
        }
    }
}

private fun lineAt(layout: TextLayoutResult, offset: Int) = layout.getLineForOffset(offset.coerceAtMost(layout.layoutInput.text.length))

/**
 * Colors [line] behind the whole width shown, however far [scroll] is.
 */
private fun DrawScope.drawLine(layout: TextLayoutResult, line: Int, scroll: ScrollState, color: Color) = drawRect(
    color = color,
    topLeft = Offset(0f, PADDING.toPx() + layout.getLineTop(line)),
    size = Size(scroll.viewportSize.toFloat(), layout.getLineBottom(line) - layout.getLineTop(line)),
)

@Composable
private fun codeStyle(): TextStyle = MaterialTheme.typography.bodyMedium.copy(
    fontFamily = FontFamily.Monospace,
    letterSpacing = 0.sp,
    lineHeight = 20.sp,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

private val PADDING = 8.dp

/**
 * How much is shown around the caret as the text scrolls sideways.
 */
private val CARET_ROOM = 24.dp

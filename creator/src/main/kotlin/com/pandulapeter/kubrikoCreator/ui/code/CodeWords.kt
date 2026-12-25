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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.code.CodeSearch
import com.pandulapeter.kubrikoCreator.code.WordMaking
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.ui.LocalKotlinWordMaker
import com.pandulapeter.kubrikoCreator.ui.LocalKotlinWords
import com.pandulapeter.kubrikoCreator.ui.LocalUsageFinder
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_find_usages_of
import kubriko.creator.generated.resources.action_make_word
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.ic_custom_block
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * The hand-written functions of the project that the file at [path] declares, by their lines, counted from 1, in what is typed
 * into [state]. As they are looked for off the main thread, they follow a change of the lines a moment later.
 */
@Composable
internal fun rememberWordLines(state: CodeEditorState, path: String): Map<Int, KotlinWord> {
    val words = LocalKotlinWords.current
    val declared = remember(words, path) { words.filter { it.path == path } }
    var lines by remember(state) { mutableStateOf(emptyMap<Int, KotlinWord>()) }
    LaunchedEffect(state, declared) {
        if (declared.isEmpty()) lines = emptyMap() else snapshotFlow { state.draft.text }.collectLatest { text ->
            lines = withContext(Dispatchers.Default) {
                val code = text.toString()
                declared.mapNotNull { word -> CodeSearch.lineOf(code, word)?.let { it to word } }.toMap()
            }
        }
    }
    return lines
}

/**
 * The function or property declared at the caret's line that has no sentence yet, with that line, counted from 1, or null where
 * there is none or Blocks can't use what the file at [path] declares. It follows the caret a moment later, as [rememberWordLines]
 * does the text.
 */
@Composable
internal fun rememberMakeableWord(state: CodeEditorState, path: String): Pair<Int, WordMaking.Declaration>? {
    val maker = LocalKotlinWordMaker.current
    val canHaveWords = remember(maker, path) { maker?.canHaveWords(path) == true }
    var found by remember(state) { mutableStateOf<Pair<Int, WordMaking.Declaration>?>(null) }
    LaunchedEffect(state, canHaveWords) {
        if (!canHaveWords) found = null else snapshotFlow { state.draft.text to state.draft.selection.end }.collectLatest { (text, caret) ->
            found = withContext(Dispatchers.Default) {
                val code = text.toString()
                val line = code.substring(0, caret.coerceAtMost(code.length)).count { it == '\n' } + 1
                WordMaking.declarationAt(code, line)?.let { line to it }
            }
        }
    }
    return found
}

/**
 * A button beside each of the [lines] declaring a function that Blocks can call, or that types have an Event for, which finds
 * those, and one beside the line [makeable], which makes what it declares one of them.
 *
 * @param isRoomKept Whether there is room for them while there is none, so that the text stays where it is as the caret moves.
 */
@Composable
internal fun CodeWordMarks(
    lines: Map<Int, KotlinWord>,
    layout: () -> TextLayoutResult?,
    modifier: Modifier = Modifier,
    makeable: Pair<Int, WordMaking.Declaration>? = null,
    isRoomKept: Boolean = false,
    onMake: () -> Unit = {},
) {
    val find = LocalUsageFinder.current
    if ((lines.isEmpty() || find == null) && !isRoomKept) return
    Box(modifier.width(SIZE)) {
        if (find != null) {
            lines.forEach { (line, word) ->
                key(word.qualifiedName) {
                    CodeWordMark(
                        line = line,
                        layout = layout,
                        icon = Res.drawable.ic_custom_block,
                        label = stringResource(Res.string.action_find_usages_of, word.functionName),
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = { find(if (word.isEvent) RelationSubject.CustomEvent(word.qualifiedName) else RelationSubject.CustomBlock(KotlinWord.OWNER, word.qualifiedName)) },
                    )
                }
            }
        }
        if (makeable != null && makeable.first !in lines) {
            CodeWordMark(
                line = makeable.first,
                layout = layout,
                icon = Res.drawable.ic_add,
                label = stringResource(Res.string.action_make_word, makeable.second.name),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = onMake,
            )
        }
    }
}

@Composable
private fun CodeWordMark(
    line: Int,
    layout: () -> TextLayoutResult?,
    icon: DrawableResource,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) = IconActionButton(
    modifier = Modifier.offset { IntOffset(0, layout()?.takeIf { line <= it.lineCount }?.getLineTop(line - 1)?.roundToInt() ?: 0) }.size(SIZE),
    icon = icon,
    label = label,
    onClick = onClick,
    isSmall = true,
    isFocusable = false,
    tint = tint,
)

private val SIZE = 20.dp

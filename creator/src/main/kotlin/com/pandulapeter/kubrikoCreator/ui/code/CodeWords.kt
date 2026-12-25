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
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.code.CodeSearch
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.ui.LocalKotlinWords
import com.pandulapeter.kubrikoCreator.ui.LocalUsageFinder
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_find_usages_of
import kubriko.creator.generated.resources.ic_custom_block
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
 * A button beside each of the [lines] declaring a function that Blocks can call, or that types have an Event for, which finds those.
 */
@Composable
internal fun CodeWordMarks(
    lines: Map<Int, KotlinWord>,
    layout: () -> TextLayoutResult?,
    modifier: Modifier = Modifier,
) {
    val find = LocalUsageFinder.current ?: return
    if (lines.isEmpty()) return
    Box(modifier.width(SIZE)) {
        lines.forEach { (line, word) ->
            key(word.qualifiedName) {
                IconActionButton(
                    modifier = Modifier.offset { IntOffset(0, layout()?.takeIf { line <= it.lineCount }?.getLineTop(line - 1)?.roundToInt() ?: 0) }.size(SIZE),
                    icon = Res.drawable.ic_custom_block,
                    label = stringResource(Res.string.action_find_usages_of, word.functionName),
                    onClick = { find(if (word.isEvent) RelationSubject.CustomEvent(word.qualifiedName) else RelationSubject.CustomBlock(KotlinWord.OWNER, word.qualifiedName)) },
                    isSmall = true,
                    isFocusable = false,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

private val SIZE = 20.dp

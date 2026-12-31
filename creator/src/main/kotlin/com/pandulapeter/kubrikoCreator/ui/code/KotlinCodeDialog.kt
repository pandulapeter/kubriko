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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinBlockNames
import com.pandulapeter.kubrikoCreator.code.CodeLanguage
import com.pandulapeter.kubrikoCreator.ui.components.CreatorDialog
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_done
import org.jetbrains.compose.resources.stringResource

/**
 * Edits Kotlin that is part of a type rather than a file of its own, in the code editor. What is typed is saved as a file's is,
 * when it is asked for or left ([CodeEditorState]), so that nothing is generated from an unfinished line.
 *
 * @param onCodeChange Saves the code, also once what it belongs to is gone, so what is typed has to be kept then as well.
 * @param onCodeLeft Keeps what is typed for the user to copy, when the dialog goes without being closed while the code was changed
 *   elsewhere too: saving would drop that change.
 * @param hint What the code does, and what it can use.
 * @param names What the code can name, each put at the caret by clicking it.
 */
@Composable
internal fun KotlinCodeDialog(
    title: String,
    hint: String,
    code: String,
    onCodeChange: (String) -> Unit,
    onDismiss: () -> Unit,
    names: List<KotlinBlockNames.Name> = emptyList(),
    onCodeLeft: (String) -> Unit = {},
) {
    val currentOnCodeChange by rememberUpdatedState(onCodeChange)
    val currentOnCodeLeft by rememberUpdatedState(onCodeLeft)
    val state = remember {
        CodeEditorState(code) { text, _, onResult ->
            currentOnCodeChange(text)
            onResult(true)
        }
    }
    val focusRequester = remember { FocusRequester() }
    val isWindowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(code) { state.onRead(code) }
    LaunchedEffect(isWindowFocused) { if (!isWindowFocused) state.save() }
    LaunchedEffect(Unit) {
        // The editor is composed while it is laid out, once its size is known.
        withFrameNanos { }
        focusRequester.requestFocus()
    }
    val close = { state.save { isSaved -> if (isSaved) onDismiss() } }
    CreatorDialog(
        title = title,
        maxWidth = 860.dp,
        onDismiss = close,
        isTextScrolled = false,
        text = {
            // Also when the dialog goes without being closed: what can't be saved then, as its Block is gone, is kept as a refused edit.
            CodeLeaving(state, title)
            DisposableEffect(state) {
                onDispose { if (state.theirs != null) currentOnCodeLeft(state.draft.text.toString()) }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (names.isNotEmpty()) KotlinNames(names, onClick = { state.insert(it.name) }, modifier = Modifier.weight(1f, fill = false))
                CodeNotices(state, onDiscard = state::discard)
                Column(
                    // The names give way to the code in a low window.
                    modifier = Modifier.weight(3f, fill = false),
                ) {
                    HorizontalDivider()
                    CodeEditor(
                        modifier = Modifier.fillMaxWidth().weight(1f, fill = false).height(360.dp),
                        state = state,
                        language = CodeLanguage.KOTLIN,
                        name = title,
                        focusRequester = focusRequester,
                    )
                    HorizontalDivider()
                }
            }
        },
        confirmButton = {
            Button(onClick = close) { Text(stringResource(Res.string.action_done)) }
        },
    )
}

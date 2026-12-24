/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.LocalTextClipboard
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import kotlinx.coroutines.launch
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_paste_text
import kubriko.creator.generated.resources.ic_paste
import org.jetbrains.compose.resources.stringResource

/**
 * Hands the text on the clipboard to [onPasted], if there is any.
 */
@Composable
internal fun pasteTextAction(onPasted: (String) -> Unit): ContextAction =
    ContextAction(stringResource(Res.string.action_paste_text), Res.drawable.ic_paste, onClick = rememberTextPasting(onPasted))

/**
 * [pasteTextAction] where there is no menu yet.
 */
@Composable
internal fun PasteTextButton(onPasted: (String) -> Unit) = TextButton(
    modifier = Modifier.padding(horizontal = 4.dp),
    onClick = rememberTextPasting(onPasted),
) {
    Text(stringResource(Res.string.action_paste_text))
}

@Composable
private fun rememberTextPasting(onPasted: (String) -> Unit): () -> Unit {
    val clipboard = LocalTextClipboard.current
    val scope = rememberCoroutineScope()
    return { scope.launch { clipboard.read { text -> text.takeIf(String::isNotBlank) }?.let(onPasted) } }
}

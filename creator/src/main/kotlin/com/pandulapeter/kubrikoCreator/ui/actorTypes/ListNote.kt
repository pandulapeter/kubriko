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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.ui.rememberLast
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.paste_refused
import org.jetbrains.compose.resources.stringResource

/**
 * Why what the keys or a menu asked of a list couldn't be done ([refused]), until [onDone] is called, once it has been there
 * for a while or is closed.
 */
@Composable
internal fun ListNote(refused: RefusedChange?, onDone: () -> Unit) {
    val shown = rememberLast(refused)
    AnimatedVisibility(visible = refused != null) {
        EditorNote(identity = shown, onClose = onDone) {
            if (shown != null) {
                Text(
                    text = shown.text(),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun RefusedChange.text() = when (this) {
    is RefusedChange.ClipboardProblem -> stringResource(reason)
    is RefusedChange.Rejected -> {
        val reason = rejection.toFieldError().let { stringResource(it.text, *it.arguments.toTypedArray()) }
        if (isPaste) stringResource(Res.string.paste_refused, reason) else reason
    }
}

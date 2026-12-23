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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.foundation.FieldEdits
import com.pandulapeter.kubrikoCreator.ui.CommittingOpenEdit
import com.pandulapeter.kubrikoCreator.ui.components.CompactTextField
import com.pandulapeter.kubrikoCreator.ui.components.confirmingOnEnter
import com.pandulapeter.kubrikoCreator.ui.components.rememberIsWaitingLong
import com.pandulapeter.kubrikoCreator.workspace.OpenEdit
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Keeps whatever is being typed, and renames what is called [name] once its name is done: on Enter, when the field
 * loses the focus, or when it leaves the screen or the project closes. A rename rewrites what refers to it (every Scene
 * holding a type's Actors, for a Property, or every call, for a custom Block's parameter), so it never happens per
 * keystroke, and each name typed renames it once, though leaving the screen also loses the focus. A rename refused on
 * Enter is handed to [onRejectionChange] to show; Escape, or leaving the field with a name [isValid] refuses, brings
 * its name back, as does a rename that had to wait for its turn and was refused then.
 */
@Composable
internal fun CommittedNameField(
    name: String,
    label: StringResource,
    isValid: (String) -> Boolean,
    onRename: (String) -> Rejection?,
    rejection: Rejection?,
    onRejectionChange: (Rejection?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by remember(name) { mutableStateOf(name) }
    var renamedTo by remember(name) { mutableStateOf<String?>(null) }
    val edits = remember(name) { FieldEdits() }
    val restore = {
        text = name
        onRejectionChange(null)
    }
    val finish by rememberUpdatedState { isLeaving: Boolean ->
        val newName = renamedName(text, name, isValid)
        when {
            newName == null -> restore()
            newName == renamedTo -> Unit
            else -> {
                val rejected = edits.asking { onRename(newName) }
                when {
                    rejected == null -> renamedTo = newName
                    isLeaving -> restore()
                    else -> onRejectionChange(rejected)
                }
            }
        }
    }
    CommittingOpenEdit(remember { OpenEdit { finish(true) } })
    LaunchedEffect(edits) {
        edits.collectOutcomes { isLastRefused ->
            if (isLastRefused) {
                if (text == renamedTo) text = name
                renamedTo = null
            }
        }
    }
    CompactTextField(
        modifier = modifier
            .onFocusChanged { if (!it.isFocused) finish(true) }
            .confirmingOnEnter(onConfirm = { finish(false) }, onCancel = restore),
        value = text,
        onValueChange = {
            text = it
            onRejectionChange(null)
        },
        label = stringResource(label),
        isError = rejection != null || !isValid(text),
        isWaiting = rememberIsWaitingLong(edits),
    )
}

/**
 * What something called [name] is renamed to once [text] is done being typed: [text], if it differs and [isValid] takes
 * it, or null.
 */
internal fun renamedName(text: String, name: String, isValid: (String) -> Boolean): String? = text.takeIf { it != name && isValid(it) }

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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.Res
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.action_add
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.action_cancel
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.ic_check
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.ic_close
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Names something new (an Actor type, a Scene, a folder), or names something again: Enter creates or renames it, Escape
 * cancels, and a rejected name shows why. It fades in, since it always takes the place of a row or a name.
 *
 * @param initialName The name it starts with, for renaming, selected so that typing replaces it.
 * @param confirmLabel What its confirming button is called.
 * @param icon The icon of what it names, so it looks like the row it becomes, in [iconTint] (the muted content color by default).
 * @param indent How far it is from the start, to line up with the rows around it.
 */
@Composable
public fun NewNameField(
    placeholder: StringResource,
    onCreate: (String) -> FieldError?,
    onCancel: () -> Unit,
    initialName: String = "",
    indent: Dp = 24.dp,
    confirmLabel: StringResource = Res.string.action_add,
    icon: DrawableResource? = null,
    iconTint: Color = Color.Unspecified,
): Unit = Column(
    modifier = Modifier.fadeInOnChange(Unit).fillMaxWidth().padding(start = indent, end = 4.dp, bottom = 4.dp),
) {
    // Not saved, since a list would give what was typed for the last new item to the next one named in its place.
    val state = remember { TextFieldState(initialName, initialSelection = TextRange(0, initialName.length)) }
    val name = state.text.toString()
    var refused by remember { mutableStateOf<Pair<String, FieldError>?>(null) }
    val error = refused?.takeIf { (refusedName, _) -> refusedName == name }?.second
    val focusRequester = remember { FocusRequester() }
    val create = {
        val typed = state.text.toString()
        if (typed.isNotBlank()) refused = onCreate(typed.trim())?.let { typed to it }
    }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                modifier = Modifier.padding(end = 6.dp).size(16.dp),
                painter = painterResource(icon),
                contentDescription = null,
                tint = iconTint.takeOrElse { MaterialTheme.colorScheme.onSurfaceVariant },
            )
        }
        CompactTextField(
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .confirmingOnEnter(onConfirm = create, onCancel = onCancel),
            state = state,
            placeholder = stringResource(placeholder),
            isError = error != null,
        )
        IconActionButton(
            icon = Res.drawable.ic_check,
            label = confirmLabel,
            onClick = create,
            isEnabled = name.isNotBlank(),
        )
        IconActionButton(
            icon = Res.drawable.ic_close,
            label = Res.string.action_cancel,
            onClick = onCancel,
        )
    }
    error?.let { FieldErrorText(it, Modifier.padding(top = 2.dp)) }
}

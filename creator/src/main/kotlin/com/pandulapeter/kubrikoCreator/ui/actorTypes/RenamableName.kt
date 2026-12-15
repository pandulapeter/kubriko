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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.RENAME_SHORTCUT
import com.pandulapeter.kubrikoCreator.ui.components.FieldError
import com.pandulapeter.kubrikoCreator.ui.components.NewNameField
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import com.pandulapeter.kubrikoCreator.ui.renamedByShortcut
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_rename
import kubriko.creator.generated.resources.ic_edit
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Whether a [RenamableName] is being renamed, which a row's menu can start too.
 */
@Stable
internal class RenamableNameState {
    var isRenaming by mutableStateOf(false)
}

/**
 * Remembers the [RenamableNameState] of what is called [name]: a rename that lands, whoever made it, ends the renaming.
 */
@Composable
internal fun rememberRenamableNameState(name: String) = remember(name) { RenamableNameState() }

/**
 * The [name] something is titled by, renamed in place the one way every title is: by a click on it, or [RENAME_SHORTCUT]
 * while it is focused. A pencil after it shows that while it is pointed at or focused, and always while it has no name
 * yet. Enter renames, Escape keeps the name, and either gives the focus back to it.
 *
 * @param placeholder What an emptied field asks for.
 * @param renameLabel What the tooltip calls renaming it.
 * @param onRename Renames it to a name other than its own, or returns why it can't be.
 * @param shownName What stands for it while it isn't renamed, if not its name.
 */
@Composable
internal fun RenamableName(
    name: String,
    placeholder: StringResource,
    renameLabel: StringResource,
    onRename: (String) -> FieldError?,
    modifier: Modifier = Modifier,
    state: RenamableNameState = rememberRenamableNameState(name),
    shownName: String = name,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
) {
    val focusRequester = remember { FocusRequester() }
    var isFocusReturning by remember { mutableStateOf(false) }
    val finish = {
        isFocusReturning = true
        state.isRenaming = false
    }
    if (state.isRenaming) {
        Box(
            modifier = modifier.widthIn(max = 320.dp).padding(top = 4.dp),
        ) {
            NewNameField(
                placeholder = placeholder,
                initialName = name,
                indent = 0.dp,
                confirmLabel = Res.string.action_rename,
                onCreate = { newName -> (if (newName == name) null else onRename(newName)).also { if (it == null) finish() } },
                onCancel = finish,
            )
        }
        return
    }
    LaunchedEffect(Unit) {
        if (isFocusReturning) {
            isFocusReturning = false
            focusRequester.requestFocus()
        }
    }
    val hover = rememberHoverRevealState()
    val startRenaming = { state.isRenaming = true }
    WithTooltip(
        label = stringResource(renameLabel),
        modifier = modifier,
        shortcut = RENAME_SHORTCUT,
    ) {
        Row(
            modifier = Modifier
                .clip(MaterialTheme.shapes.small)
                .hoverReveal(hover)
                .renamedByShortcut(startRenaming)
                .focusRequester(focusRequester)
                .clickable(role = Role.Button, onClick = startRenaming)
                .padding(horizontal = RENAMABLE_NAME_PADDING, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                modifier = Modifier.weight(1f, fill = false),
                text = shownName,
                style = style,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                modifier = Modifier.size(14.dp).revealedWhen(hover.isActive || name.isEmpty()),
                painter = painterResource(Res.drawable.ic_edit),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * How far a [RenamableName]'s text is from its edges, for what is lined up with it but can't be renamed.
 */
internal val RENAMABLE_NAME_PADDING = 4.dp

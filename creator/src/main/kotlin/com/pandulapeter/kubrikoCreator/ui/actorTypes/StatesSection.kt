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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.NewNameField
import com.pandulapeter.kubrikoCreator.ui.components.PanelHeader
import com.pandulapeter.kubrikoCreator.ui.components.RowActionsButton
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_add
import kubriko.creator.generated.resources.action_add_state
import kubriko.creator.generated.resources.action_delete
import kubriko.creator.generated.resources.action_find_usages
import kubriko.creator.generated.resources.action_more_options
import kubriko.creator.generated.resources.action_rename
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.ic_delete
import kubriko.creator.generated.resources.ic_edit
import kubriko.creator.generated.resources.ic_move_down
import kubriko.creator.generated.resources.ic_move_up
import kubriko.creator.generated.resources.ic_search
import kubriko.creator.generated.resources.ic_toggle
import kubriko.creator.generated.resources.state_inherited
import kubriko.creator.generated.resources.state_move_down
import kubriko.creator.generated.resources.state_move_up
import kubriko.creator.generated.resources.state_name_placeholder
import kubriko.creator.generated.resources.states
import kubriko.creator.generated.resources.states_empty
import org.jetbrains.compose.resources.stringResource

/**
 * The states of an Actor type: those its ancestors declare ([inherited], shown first, since its Actors start in the
 * first of them all), then its [own], which are added, renamed, reordered, and deleted here. [familyStates] are the names
 * no new or renamed one may take.
 */
@Composable
internal fun StatesSection(
    own: List<String>,
    inherited: List<String>,
    familyStates: List<String>,
    onAdded: (String) -> Unit,
    onRenamed: (oldName: String, newName: String) -> Unit,
    onMoved: (state: String, index: Int) -> Unit,
    onDeleted: (String) -> Unit,
    onFindUsages: ((String) -> Unit)?,
) = Column {
    var isAdding by remember { mutableStateOf(false) }
    PanelHeader(icon = Res.drawable.ic_toggle, accent = Accent.EVENT, title = stringResource(Res.string.states)) {
        IconActionButton(icon = Res.drawable.ic_add, label = Res.string.action_add_state, onClick = { isAdding = true })
    }
    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
        if (own.isEmpty() && inherited.isEmpty() && !isAdding) {
            Text(
                text = stringResource(Res.string.states_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        inherited.forEach { state ->
            Text(
                modifier = Modifier.heightIn(min = 32.dp).padding(vertical = 6.dp),
                text = stringResource(Res.string.state_inherited, state),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        own.forEachIndexed { index, state ->
            StateRow(
                state = state,
                takenNames = familyStates - state,
                canMoveUp = index > 0,
                canMoveDown = index < own.lastIndex,
                onRenamed = { onRenamed(state, it) },
                onMoved = { offset -> onMoved(state, index + offset) },
                onDeleted = { onDeleted(state) },
                onFindUsages = onFindUsages?.let { find -> { find(state) } },
            )
        }
        if (isAdding) {
            NewNameField(
                placeholder = Res.string.state_name_placeholder,
                indent = 0.dp,
                confirmLabel = Res.string.action_add,
                onCancel = { isAdding = false },
                onCreate = { name ->
                    StateNaming.validate(name, familyStates).also { if (it == null) { isAdding = false; onAdded(name) } }?.toFieldError()
                },
            )
        }
    }
}

@Composable
private fun StateRow(
    state: String,
    takenNames: List<String>,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onRenamed: (String) -> Unit,
    onMoved: (offset: Int) -> Unit,
    onDeleted: () -> Unit,
    onFindUsages: (() -> Unit)?,
) {
    var isRenaming by remember(state) { mutableStateOf(false) }
    if (isRenaming) {
        NewNameField(
            placeholder = Res.string.state_name_placeholder,
            initialName = state,
            indent = 0.dp,
            confirmLabel = Res.string.action_rename,
            onCancel = { isRenaming = false },
            onCreate = { name ->
                (if (name == state) null else StateNaming.validate(name, takenNames)).also { if (it == null) { isRenaming = false; if (name != state) onRenamed(name) } }?.toFieldError()
            },
        )
        return
    }
    val hover = rememberHoverRevealState()
    val menu = rememberRightClickMenuState()
    val actions = listOfNotNull(
        ContextAction(stringResource(Res.string.action_rename), Res.drawable.ic_edit, onClick = { isRenaming = true }),
        ContextAction(stringResource(Res.string.state_move_up), Res.drawable.ic_move_up, onClick = { onMoved(-1) }).takeIf { canMoveUp },
        ContextAction(stringResource(Res.string.state_move_down), Res.drawable.ic_move_down, onClick = { onMoved(1) }).takeIf { canMoveDown },
        onFindUsages?.let { ContextAction(stringResource(Res.string.action_find_usages), Res.drawable.ic_search, onClick = it) },
        ContextAction(stringResource(Res.string.action_delete), Res.drawable.ic_delete, isDestructive = true, isSeparated = true, onClick = onDeleted),
    )
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp).hoverReveal(hover).rightClickMenu(menu),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = state,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        RowActionsButton(
            modifier = Modifier.revealedWhen(hover.isActive || menu.isOpen),
            menu = menu,
            actions = actions,
            label = Res.string.action_more_options,
        )
    }
}

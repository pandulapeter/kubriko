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

import androidx.compose.animation.animateContentSize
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.CarriedActor
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.ListItemKeys
import com.pandulapeter.kubrikoCreator.ui.components.NewNameField
import com.pandulapeter.kubrikoCreator.ui.components.PanelHeader
import com.pandulapeter.kubrikoCreator.ui.components.RowActionsButton
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import com.pandulapeter.kubrikoCreator.ui.renameAction
import com.pandulapeter.kubrikoCreator.ui.renamedByShortcut
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_add
import kubriko.creator.generated.resources.action_add_state
import kubriko.creator.generated.resources.action_delete
import kubriko.creator.generated.resources.action_find_usages
import kubriko.creator.generated.resources.action_more_options
import kubriko.creator.generated.resources.action_move_down
import kubriko.creator.generated.resources.action_move_up
import kubriko.creator.generated.resources.action_rename
import kubriko.creator.generated.resources.action_rename_carried
import kubriko.creator.generated.resources.carried_actor_name_placeholder
import kubriko.creator.generated.resources.command_rename_state
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.ic_delete
import kubriko.creator.generated.resources.ic_edit
import kubriko.creator.generated.resources.ic_move_down
import kubriko.creator.generated.resources.ic_move_up
import kubriko.creator.generated.resources.ic_search
import kubriko.creator.generated.resources.ic_toggle
import kubriko.creator.generated.resources.state_inherited
import kubriko.creator.generated.resources.state_name_placeholder
import kubriko.creator.generated.resources.states
import kubriko.creator.generated.resources.states_empty
import org.jetbrains.compose.resources.stringResource

/**
 * The states of an Actor type: those its ancestors declare ([inherited], shown first, since its Actors start in the
 * first of them all), then its [own], which are added, renamed, reordered, and deleted here. [familyStates] are the names
 * no new or renamed one may take. Every state but the first may carry an Actor of one of [actorTypeNames]
 * ([carriedActors]), which the Actors start carrying nothing in.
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
    carriedActors: Map<String, CarriedActor> = emptyMap(),
    actorTypeNames: List<String> = emptyList(),
    onCarriedChanged: (state: String, actorType: String?, name: String) -> Unit = { _, _, _ -> },
    eventLinks: StateEventLinks? = null,
) = Column {
    var isAdding by remember { mutableStateOf(false) }
    PanelHeader(icon = Res.drawable.ic_toggle, accent = Accent.EVENT, title = stringResource(Res.string.states)) {
        IconActionButton(icon = Res.drawable.ic_add, label = Res.string.action_add_state, onClick = { isAdding = true })
    }
    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp).animateContentSize(CreatorMotion.medium())) {
        val arrivals = rememberArrivals()
        if (own.isEmpty() && inherited.isEmpty() && !isAdding) {
            Text(
                text = stringResource(Res.string.states_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val first = (inherited + own).firstOrNull()
        inherited.forEach { state ->
            key(state) {
                StateRow(
                    modifier = Modifier.fadesInOnArrival(arrivals),
                    state = state,
                    isInherited = true,
                    carrying = Carrying(carriedActors[state], actorTypeNames, canCarry = state != first) { actorType, name -> onCarriedChanged(state, actorType, name) },
                )
                eventLinks?.EventsOf(state)
            }
        }
        val itemKeys = remember { ListItemKeys<String>() }
        val keys = remember(itemKeys, own) { itemKeys.update(own) }
        own.forEachIndexed { index, state ->
            key(keys[index]) {
                StateRow(
                    modifier = Modifier.fadesInOnArrival(arrivals),
                    state = state,
                    isInherited = false,
                    carrying = Carrying(carriedActors[state], actorTypeNames, canCarry = state != first) { actorType, name -> onCarriedChanged(state, actorType, name) },
                    takenNames = familyStates - state,
                    canMoveUp = index > 0,
                    canMoveDown = index < own.lastIndex,
                    onRenamed = { onRenamed(state, it) },
                    onMoved = { offset -> onMoved(state, index + offset) },
                    onDeleted = { onDeleted(state) },
                    onFindUsages = onFindUsages?.let { find -> { find(state) } },
                )
                eventLinks?.EventsOf(state)
            }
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

/**
 * What opens the Events of each state: the type's [events], read in [scope], with the one shown at [selectedEventIndex].
 */
internal class StateEventLinks(
    private val events: List<EventDefinition>,
    private val scope: BlockScope,
    private val selectedEventIndex: Int?,
    private val onEventSelected: (Int) -> Unit,
) {
    @Composable
    fun EventsOf(state: String) {
        val ofState = events.withIndex().filter { (_, event) -> event.type.takesState && event.state == state }
        if (ofState.isNotEmpty()) StateEvents(ofState, scope, selectedEventIndex, onEventSelected)
    }
}

/**
 * What a state carries, and whether it may carry anything: the first, which the Actors start in, carries nothing.
 */
private class Carrying(
    val carried: CarriedActor?,
    val actorTypeNames: List<String>,
    val canCarry: Boolean,
    val onChanged: (actorType: String?, name: String) -> Unit,
)

@Composable
private fun StateRow(
    state: String,
    isInherited: Boolean,
    carrying: Carrying,
    takenNames: List<String> = emptyList(),
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onRenamed: (String) -> Unit = {},
    onMoved: (offset: Int) -> Unit = {},
    onDeleted: () -> Unit = {},
    onFindUsages: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val renaming = rememberRenamableNameState(state)
    var isRenamingCarried by remember(state) { mutableStateOf(false) }
    val carried = carrying.carried
    if (isRenamingCarried && carried != null) {
        NewNameField(
            placeholder = Res.string.carried_actor_name_placeholder,
            initialName = carried.name,
            indent = 0.dp,
            confirmLabel = Res.string.action_rename,
            onCancel = { isRenamingCarried = false },
            onCreate = { name ->
                StateNaming.validateCarriedName(name).also { if (it == null) { isRenamingCarried = false; if (name != carried.name) carrying.onChanged(carried.actorType, name) } }?.toFieldError()
            },
        )
        return
    }
    val hover = rememberHoverRevealState()
    val menu = rememberRightClickMenuState()
    val renameCarried = carried?.let { ContextAction(stringResource(Res.string.action_rename_carried), Res.drawable.ic_edit, onClick = { isRenamingCarried = true }) }
    val actions = if (isInherited) {
        listOfNotNull(renameCarried)
    } else {
        listOfNotNull(
            renameAction { renaming.isRenaming = true },
            renameCarried,
            ContextAction(stringResource(Res.string.action_move_up), Res.drawable.ic_move_up, onClick = { onMoved(-1) }).takeIf { canMoveUp },
            ContextAction(stringResource(Res.string.action_move_down), Res.drawable.ic_move_down, onClick = { onMoved(1) }).takeIf { canMoveDown },
            onFindUsages?.let { ContextAction(stringResource(Res.string.action_find_usages), Res.drawable.ic_search, onClick = it) },
            ContextAction(stringResource(Res.string.action_delete), Res.drawable.ic_delete, isDestructive = true, isSeparated = true, onClick = onDeleted),
        )
    }
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 32.dp).hoverReveal(hover).rightClickMenu(menu).renamedByShortcut(actions),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isInherited) {
            Text(
                modifier = Modifier.weight(1f).padding(horizontal = RENAMABLE_NAME_PADDING),
                text = stringResource(Res.string.state_inherited, state),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            RenamableName(
                modifier = Modifier.weight(1f),
                name = state,
                placeholder = Res.string.state_name_placeholder,
                renameLabel = Res.string.command_rename_state,
                onRename = { name -> StateNaming.validate(name, takenNames).also { if (it == null) onRenamed(name) }?.toFieldError() },
                state = renaming,
            )
        }
        // The field takes the whole row, which is too narrow to share.
        if (renaming.isRenaming) return@Row
        if (carrying.canCarry || carried != null) {
            CarriedActorChoice(carried = carried, actorTypeNames = carrying.actorTypeNames) { actorType ->
                if (actorType.isEmpty()) carrying.onChanged(null, carried?.name.orEmpty()) else carrying.onChanged(actorType, carriedNameFor(actorType, carried))
            }
        }
        if (actions.isNotEmpty()) {
            RowActionsButton(
                modifier = Modifier.revealedWhen(hover.isActive || menu.isOpen),
                menu = menu,
                actions = actions,
                label = Res.string.action_more_options,
            )
        }
    }
}

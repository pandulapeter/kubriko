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

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventTrigger
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.ui.ListShortcut
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.DragPreviewChip
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.ListItemKeys
import com.pandulapeter.kubrikoCreator.ui.components.PanelHeader
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.RowActionsButton
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import com.pandulapeter.kubrikoCreator.ui.emptyListDescription
import com.pandulapeter.kubrikoCreator.ui.keepInView
import com.pandulapeter.kubrikoCreator.ui.listFocus
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_more_options
import kubriko.creator.generated.resources.actor_type_inherited_events
import kubriko.creator.generated.resources.events_empty_description
import kubriko.creator.generated.resources.ic_add
import org.jetbrains.compose.resources.stringResource

/**
 * The Events of an Actor type or Manager type, as in GameMaker's object window: selecting one shows its Blocks next to it.
 *
 * @param addableEvents The Events that can be added.
 * @param selectedIndex The Event selected, which the list scrolls to when it is another one.
 * @param scope The type's, which knows what its Events react to.
 * @param onInserted Adds a copy of an Event at an index, returning why it can't be there.
 * @param lists The editor's lists, which Right and Left lead between.
 * @param onMoved Moves an Event, or null where Events keep their order, as the shared custom Blocks do.
 * @param onRename Opens the name of a conversation or a beat for typing.
 * @param keys The Events' [ListItemKeys], index by index.
 * @param isRecentlyAdded Whether the Event of a key was just added, so it is pointed out.
 * @param replacedTriggers What makes the parent's Events happen that the type's own take the place of, which those that don't
 *   run the parent's say.
 * @param notes What came of what was asked for here before, above the list.
 * @param blockDrop Where the Blocks dragged in the editor are dropped into another Event, or null if they can't be here.
 */
@Composable
internal fun EventList(
    addableEvents: List<AddableEvent>,
    events: List<EventDefinition>,
    scope: BlockScope,
    keys: List<Long>,
    isRecentlyAdded: (Long) -> Boolean,
    selectedIndex: Int?,
    onSelected: (Int) -> Unit,
    onAdded: (AddableEvent) -> Unit,
    onMoved: ((index: Int, targetIndex: Int) -> Unit)?,
    onRemoved: (Int) -> Unit,
    onRename: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
    highlight: ActorTypeHighlight? = null,
    listIdentity: Any? = null,
    inheritedEvents: List<EventDefinition> = emptyList(),
    replacedTriggers: Set<EventTrigger> = emptySet(),
    onOverride: (EventDefinition) -> Unit = {},
    blockDrop: BlockEventDrop? = null,
    labels: EventListLabels = EventListLabels.TYPE,
    onInserted: (EventDefinition, index: Int) -> Rejection? = { _, _ -> null },
    lists: EditorLists = rememberEditorLists(),
    notes: @Composable () -> Unit = {},
) = Column(
    modifier = modifier,
) {
    val state = key(listIdentity) { rememberEventListState(lists) }
    SideEffect { state.follow(EventListState.Shown(events, keys, selectedIndex, onSelected, onMoved, onRemoved, onInserted, onRename)) }
    PanelHeader(
        icon = labels.icon,
        title = stringResource(labels.title),
        accent = Accent.EVENT,
    ) {
        AddEventChoice(addableEvents, labels, onAdded) { onClick -> IconActionButton(icon = Res.drawable.ic_add, label = labels.addLabel, onClick = onClick) }
    }
    EditorNotes {
        ListNote(state.note, onDone = state::dismissNote)
        notes()
    }
    key(listIdentity) {
        val currentOnMoved by rememberUpdatedState(onMoved)
        val currentKeys by rememberUpdatedState(keys)
        val dragState = remember {
            ListDragState<Long>(
                onDrop = { key, gap ->
                    val index = currentKeys.indexOf(key)
                    if (index >= 0) moveTarget(index, gap)?.let { currentOnMoved?.invoke(index, it) }
                },
            )
        }
        lists.Events(state.focus)
        val listState = rememberLazyListState()
        val currentSelectedIndex by rememberUpdatedState(selectedIndex)
        LaunchedEffect(selectedIndex?.let(keys::getOrNull)) {
            currentSelectedIndex?.let { listState.keepInView(it) }
        }
        val draggedKey = rememberLastDraggedKey(dragState.dragged)
        val gap = dragState.gap
        Column(modifier = Modifier.emptyListDescription(if (events.isEmpty()) stringResource(Res.string.events_empty_description, stringResource(labels.title)) else null).listFocus(state.focus, state::onKeyEvent)) {
            if (events.isEmpty()) NoEvents(state, addableEvents, labels, onAdded)
            Box {
                LazyColumn(
                    modifier = Modifier.lazyListDropTarget(dragState, listState, events.size, EVENT_CONTENT_TYPE),
                    state = listState,
                ) {
                    items(count = events.size, key = { keys[it] }, contentType = { EVENT_CONTENT_TYPE }) { index ->
                        val eventKey = keys[index]
                        val menu = remember(eventKey) { RightClickMenuState() }
                        DisposableEffect(state, eventKey, menu) {
                            state.register(eventKey, menu)
                            onDispose { state.register(eventKey, null) }
                        }
                        LaunchedEffect(menu.isOpen) { if (menu.isOpen) state.whileMenuIsOpen() }
                        EventListItem(
                            modifier = Modifier.animateItem().zIndex(if (eventKey == draggedKey) 1f else 0f).blockDropRow(blockDrop, eventKey),
                            event = events[index],
                            scope = scope,
                            key = eventKey,
                            isSelected = index == selectedIndex,
                            dragState = dragState.takeIf { onMoved != null },
                            isDropAbove = gap == index,
                            isDropBelow = gap == events.size && index == events.lastIndex,
                            onClick = { state.onClicked(index) },
                            onRemove = { state.act(ListShortcut.REMOVE, eventKey) },
                            flashKey = highlight?.key?.takeIf { highlight.eventIndex == index && highlight.blockIndex == null }
                                ?: blockDrop?.flashKeyOf(eventKey)
                                ?: eventKey.takeIf(isRecentlyAdded),
                            blockDropLook = blockDrop?.lookOf(eventKey, index) ?: BlockDropLook.NONE,
                            isInsteadOfParents = events.isInsteadOfParents(events[index].trigger, replacedTriggers),
                            actions = eventRowActions(events[index], index, events.size, isOrdered = onMoved != null, pasteProblem = state.pasteProblem, onRename = { onRename(index) }) { state.act(it, eventKey) },
                            menu = menu,
                            isAtKeys = state.focus.isHeld && index == selectedIndex,
                        )
                    }
                    if (inheritedEvents.isNotEmpty()) {
                        item {
                            Text(
                                modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 2.dp),
                                text = stringResource(Res.string.actor_type_inherited_events),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        items(inheritedEvents) { event ->
                            InheritedEventItem(
                                event = event,
                                scope = scope,
                                isFaded = blockDrop?.dragState?.dragged != null,
                                onOverride = { onOverride(event) },
                                onCopied = { state.copy(event) },
                            )
                        }
                    }
                }
                EventDragPreview(dragState, events, keys, scope)
            }
        }
    }
}

/**
 * Whether [this] type's Events with [trigger] take the place of the parent's, one of [replacedTriggers], without any of them
 * running it.
 */
internal fun List<EventDefinition>.isInsteadOfParents(trigger: EventTrigger, replacedTriggers: Set<EventTrigger>): Boolean =
    trigger in replacedTriggers && none { it.trigger == trigger && BlockDefinition.RunParentEvent in it.blocks }

/**
 * What stands in for the rows while there are none, with what adds or pastes the first one, outlined while the list holds the
 * focus.
 */
@Composable
private fun NoEvents(
    state: EventListState,
    addableEvents: List<AddableEvent>,
    labels: EventListLabels,
    onAdded: (AddableEvent) -> Unit,
) = Column(
    modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 4.dp)
        .then(if (state.focus.isHeld) Modifier.border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small) else Modifier)
        .rightClickMenu(state.emptyMenu),
) {
    Text(
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        text = stringResource(labels.emptyText),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(
        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LaunchedEffect(state.emptyMenu.isOpen) { if (state.emptyMenu.isOpen) state.whileMenuIsOpen() }
        AddEventChoice(addableEvents, labels, onAdded) { onClick -> OutlinedButton(onClick = onClick) { Text(stringResource(labels.addLabel)) } }
        RowActionsButton(
            menu = state.emptyMenu,
            actions = listOf(pasteAction(state.pasteProblem) { state.act(ListShortcut.PASTE, key = null) }),
            label = Res.string.action_more_options,
        )
    }
}

/**
 * What adds one of [addableEvents], shown as [face]: a list to choose from, or the only one there is at once.
 */
@Composable
private fun AddEventChoice(
    addableEvents: List<AddableEvent>,
    labels: EventListLabels,
    onAdded: (AddableEvent) -> Unit,
    face: @Composable (onClick: () -> Unit) -> Unit,
) = addableEvents.singleOrNull()?.let { only -> face { onAdded(only) } } ?: SearchableChoiceButton(
    label = stringResource(labels.addLabel),
    options = addableEvents,
    optionText = { it.title },
    optionIcon = { it.type.icon },
    onSelected = onAdded,
    face = face,
)

/**
 * The Event being dragged, following the pointer.
 */
@Composable
private fun BoxScope.EventDragPreview(dragState: ListDragState<Long>, events: List<EventDefinition>, keys: List<Long>, scope: BlockScope) {
    val event = dragState.dragged?.let { events.getOrNull(keys.indexOf(it)) } ?: return
    DragPreviewChip(
        pointer = { dragState.pointer },
        icon = event.type.icon,
        tint = Accent.EVENT.color,
        text = event.titleIn(scope),
        modifier = Modifier.matchParentSize(),
    )
}

private const val EVENT_CONTENT_TYPE = "event"

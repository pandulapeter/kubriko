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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventTrigger
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.DragPreviewChip
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.PanelHeader
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import com.pandulapeter.kubrikoCreator.ui.keepInView
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_override_event
import kubriko.creator.generated.resources.actor_type_inherited_events
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.ic_edit
import kubriko.creator.generated.resources.ic_event
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The Events of an Actor type or Manager type, as in GameMaker's object window: selecting one shows its Blocks next to it.
 *
 * @param addableEvents The Events that can be added.
 * @param selectedIndex The Event selected, which the list scrolls to when it is another one.
 * @param scope The type's, which knows what its Events react to.
 * @param onMoved Moves an Event, or null where Events keep their order, as the shared custom Blocks do.
 * @param keys The Events' [ListItemKeys], index by index.
 * @param isRecentlyAdded Whether the Event of a key was just added, so it is pointed out.
 * @param replacedTriggers What makes the parent's Events happen that the type's own take the place of, which those that don't
 *   run the parent's say.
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
    modifier: Modifier = Modifier,
    highlight: ActorTypeHighlight? = null,
    listIdentity: Any? = null,
    inheritedEvents: List<EventDefinition> = emptyList(),
    replacedTriggers: Set<EventTrigger> = emptySet(),
    onOverride: (EventDefinition) -> Unit = {},
    blockDrop: BlockEventDrop? = null,
    labels: EventListLabels = EventListLabels.TYPE,
) = Column(
    modifier = modifier,
) {
    PanelHeader(
        icon = Res.drawable.ic_event,
        title = stringResource(labels.title),
        accent = Accent.EVENT,
    ) {
        AddEventChoice(addableEvents, labels, onAdded) { onClick -> IconActionButton(icon = Res.drawable.ic_add, label = labels.addLabel, onClick = onClick) }
    }
    if (events.isEmpty()) {
        Text(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            text = stringResource(labels.emptyText),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp)) {
            AddEventChoice(addableEvents, labels, onAdded) { onClick -> OutlinedButton(onClick = onClick) { Text(stringResource(labels.addLabel)) } }
        }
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
        val listState = rememberLazyListState()
        val currentSelectedIndex by rememberUpdatedState(selectedIndex)
        LaunchedEffect(selectedIndex?.let(keys::getOrNull)) {
            currentSelectedIndex?.let { listState.keepInView(it) }
        }
        val draggedKey = rememberLastDraggedKey(dragState.dragged)
        val gap = dragState.gap
        Box {
            LazyColumn(
                modifier = Modifier.lazyListDropTarget(dragState, listState, events.size, EVENT_CONTENT_TYPE),
                state = listState,
            ) {
                items(count = events.size, key = { keys[it] }, contentType = { EVENT_CONTENT_TYPE }) { index ->
                    val eventKey = keys[index]
                    EventListItem(
                        modifier = Modifier.animateItem().zIndex(if (eventKey == draggedKey) 1f else 0f).blockDropRow(blockDrop, eventKey),
                        event = events[index],
                        scope = scope,
                        key = eventKey,
                        isSelected = index == selectedIndex,
                        dragState = dragState.takeIf { onMoved != null },
                        isDropAbove = gap == index,
                        isDropBelow = gap == events.size && index == events.lastIndex,
                        onClick = { onSelected(index) },
                        onRemove = { onRemoved(index) },
                        flashKey = highlight?.key?.takeIf { highlight.eventIndex == index && highlight.blockIndex == null }
                            ?: blockDrop?.flashKeyOf(eventKey)
                            ?: eventKey.takeIf(isRecentlyAdded),
                        blockDropLook = blockDrop?.lookOf(eventKey, index) ?: BlockDropLook.NONE,
                        isInsteadOfParents = events.isInsteadOfParents(events[index].trigger, replacedTriggers),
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
                    items(inheritedEvents) { event -> InheritedEventItem(event = event, scope = scope, isFaded = blockDrop?.dragState?.dragged != null, onOverride = { onOverride(event) }) }
                }
            }
            EventDragPreview(dragState, events, keys, scope)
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

/**
 * An Event the Actor type gets from its parent, which it can replace with one of its own. It is [isFaded] while a Block is
 * dragged, since one can't be dropped into it.
 */
@Composable
private fun InheritedEventItem(
    event: EventDefinition,
    scope: BlockScope,
    isFaded: Boolean,
    onOverride: () -> Unit,
) = Row(
    modifier = Modifier
        .fillMaxWidth()
        .alpha(if (isFaded) 0.4f else 1f)
        .heightIn(min = 36.dp)
        .padding(start = 12.dp, end = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Icon(
        modifier = Modifier.size(16.dp),
        painter = painterResource(event.type.icon),
        contentDescription = null,
        tint = color,
    )
    Column(
        modifier = Modifier.weight(1f).padding(vertical = 4.dp),
    ) {
        Text(
            text = event.titleIn(scope),
            style = MaterialTheme.typography.bodyMedium,
            color = color,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        event.detailIn(scope)?.let { detail ->
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = color,
                maxLines = 1,
            )
        }
    }
    IconActionButton(
        icon = Res.drawable.ic_edit,
        label = Res.string.action_override_event,
        onClick = onOverride,
    )
}

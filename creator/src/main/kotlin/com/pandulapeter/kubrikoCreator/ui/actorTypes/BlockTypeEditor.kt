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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.project.SetDescription
import com.pandulapeter.kubrikoCreator.ui.HealthFindingPlace
import com.pandulapeter.kubrikoCreator.ui.HealthHintsList
import com.pandulapeter.kubrikoCreator.ui.WriteDescriptionButton
import com.pandulapeter.kubrikoCreator.ui.components.DescriptionPreview
import com.pandulapeter.kubrikoCreator.ui.components.DragPreviewChip
import com.pandulapeter.kubrikoCreator.ui.components.ListItemKeys
import com.pandulapeter.kubrikoCreator.ui.screenplay.MentionedInRow
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.assistant_prompt_describe_actor_type
import kubriko.creator.generated.resources.assistant_prompt_describe_manager_type
import kubriko.creator.generated.resources.project_custom_blocks
import kubriko.creator.generated.resources.project_custom_blocks_hint
import org.jetbrains.compose.resources.stringResource

/**
 * Edits a block-built Actor type or Manager type in GameMaker's arrangement: its appearance (or, for a Manager type,
 * the texts and Kotlin UI it shows) and Properties, the column of its Events, the Blocks of the selected Event in the order they run,
 * and the palette of Blocks to add.
 *
 * @param identity What tells the type apart from another one shown in its place, whose editor starts over; a renamed type
 *   keeps its own, and with it the Event shown and what else was open.
 * @param scope What its Blocks can refer to.
 * @param sprites The images an Actor type can be drawn as.
 * @param fonts The font files a Manager type's texts can be drawn in, by their paths from `composeResources`.
 * @param inheritance What an Actor type gets from its parent, and the parents it can have.
 * @param onCommandIfValid Applies a command unless it is rejected, returning why it was: how renames are made.
 * @param currentDefinition The type as it is now, which an add that succeeded reads to find the Event it made, since
 *   [definition] may not show it yet, or may show the AI's changes from before it.
 * @param onEventShown Told the index and type of the Event shown whenever either changes, or nulls when none is, as
 *   when the editor closes.
 */
@Composable
internal fun BlockTypeEditor(
    definition: BlockTypeDefinition,
    scope: BlockScope,
    sprites: SpriteChoices,
    inheritance: Inheritance,
    fonts: List<String> = emptyList(),
    ownCategories: List<String> = emptyList(),
    isChangedByHand: Boolean,
    onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit,
    currentDefinition: () -> BlockTypeDefinition?,
    onCommandIfValid: (Invocation<*>) -> Rejection?,
    onTypeSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    identity: Any = definition.name,
    highlight: ActorTypeHighlight? = null,
    onEventShown: (index: Int?, type: EventType?) -> Unit = { _, _ -> },
) = Box(
    modifier = modifier,
) {
    val eventSelection = remember(identity) { EventSelectionState() }
    val eventKeys = remember(eventSelection, definition.events) { eventSelection.keysOf(definition.events) }
    val eventIndex = eventSelection.shownIndex(definition.events, eventKeys, highlight)
    val event = eventIndex?.let { definition.events[it] }
    ReportShownEvent(definition.name, eventIndex, event?.type, onEventShown)
    val actions = rememberBlockTypeEditorActions(definition, onCommand, onCommandIfValid, LocalRefusedEdits.current ?: remember(identity) { RefusedEdits() })
    val selectAddedEvent: () -> Unit = { currentDefinition()?.let { eventSelection.selectAdded(it.events) } }
    var addedBlock by remember(identity) { mutableStateOf<AddedBlock?>(null) }
    val propertyKeys = rememberPropertyKeys(identity, definition.properties)
    val blockDrop = rememberBlockEventDrop(identity, definition, scope, eventIndex, eventKeys, actions) { addedBlock = it }
    val paletteState = remember { PaletteState() }
    val lists = rememberEditorLists()
    // The project's own custom Blocks are no type: no name, appearance, or Properties, and only custom Blocks as Events.
    val isProject = definition.name == ProjectCustomBlocks.TYPE_NAME
    val addableEventTypes = remember(isProject, definition.kind, scope.stateNames) { addableEventTypesOf(isProject, definition, scope) }
    val eventListLabels = if (isProject) EventListLabels.SHARED_CUSTOM_BLOCKS else EventListLabels.TYPE
    Column {
        EditedTypeHeader(isProject, definition, inheritance, isChangedByHand, highlight, onTypeSelected, actions)
        HorizontalDivider()
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
            val columns = remember(maxWidth) { BlockTypeEditorColumns.of(maxWidth) }
            BlockTypeEditorBody(
                modifier = Modifier.fillMaxSize(),
                columns = columns,
                identity = identity,
                eventsTitle = eventListLabels.title,
                highlight = highlight,
                details = if (isProject) null else { columnModifier -> DetailsColumn(columnModifier, definition, scope, sprites, fonts, propertyKeys, inheritance, actions, highlight, ShownEvent(eventIndex) { eventSelection.select(eventKeys[it]) }) },
                events = { columnModifier ->
                    EventList(
                        modifier = columnModifier,
                        addableEvents = addableEventsOf(addableEventTypes, scope.customEvents.keys, scope.kotlinEvents),
                        events = definition.events,
                        scope = scope,
                        keys = eventKeys,
                        isRecentlyAdded = eventSelection::isRecentlyAdded,
                        listIdentity = identity,
                        inheritedEvents = inheritance.events,
                        replacedTriggers = inheritance.replacedTriggers,
                        onOverride = { event -> actions.overrideEvent(event, selectAddedEvent) },
                        blockDrop = blockDrop,
                        labels = eventListLabels,
                        selectedIndex = eventIndex,
                        onSelected = { eventSelection.select(eventKeys[it]) },
                        onAdded = { added -> actions.addEvent(added.type, added.customEvent, selectAddedEvent) },
                        // The shared custom Blocks' order isn't saved: their files load sorted by name.
                        onMoved = if (isProject) null else actions::moveEvent,
                        onRemoved = { actions.removeEvent(it, scope) },
                        onInserted = { copied, index -> actions.insertAndSelect(copied, index, eventSelection, eventKeys) },
                        notes = { RefusedEditNotes(actions.refusedIn(EditorArea.EVENTS), actions.name, actions.refusedEdits::dismiss) },
                        lists = lists,
                        highlight = highlight,
                    )
                },
                blocks = { columnModifier ->
                    EditedBlocks(
                        modifier = columnModifier,
                        identity = identity,
                        definition = definition,
                        shownIndex = eventIndex,
                        eventKeys = eventKeys,
                        onEventSelected = eventSelection::select,
                        scope = scope,
                        ownCategories = ownCategories,
                        actions = actions,
                        blockDrop = blockDrop,
                        highlight = highlight,
                        addedBlock = addedBlock,
                        lists = lists,
                    )
                },
                palette = { columnModifier ->
                    EditorPalette(
                        modifier = columnModifier,
                        events = definition.events,
                        eventIndex = eventIndex,
                        eventKey = eventIndex?.let(eventKeys::get),
                        addableEventTypes = addableEventTypes,
                        scope = scope,
                        dragState = blockDrop.dragState,
                        state = paletteState,
                        actions = actions,
                        onBlockAdded = { index, blockIndex ->
                            eventSelection.select(eventKeys[index])
                            addedBlock = AddedBlock(eventKeys[index], blockIndex)
                        },
                        onEventAdded = { blockCount ->
                            currentDefinition()?.events?.let { events ->
                                eventSelection.selectAdded(events)?.let { addedBlock = AddedBlock(it, events.last().blocks.size - blockCount) }
                            }
                        },
                    )
                },
            )
        }
    }
    DragPreview(blockDrop.dragState)
}

/**
 * A key for each of [properties] that stays with it while the type of [identity] is edited.
 */
@Composable
private fun rememberPropertyKeys(identity: Any, properties: List<PropertyDefinition>): List<Long> {
    val itemKeys = remember(identity) { ListItemKeys<PropertyDefinition>() }
    return remember(itemKeys, properties) { itemKeys.update(properties) }
}

/**
 * Adds a copy of [event] at [index] and has [selection] show it, unless it can't be added, which is returned, or is refused later.
 */
private fun BlockTypeEditorActions.insertAndSelect(event: EventDefinition, index: Int, selection: EventSelectionState, keys: List<Long>): Rejection? =
    insertEvent(event, index, onRefused = { selection.forgetCopy(event) }).also { if (it == null) selection.selectCopy(event, keys) }

/**
 * Tells [onEventShown] which Event of the type [typeName] is shown, and that none is once the editor closes.
 */
@Composable
private fun ReportShownEvent(typeName: String, index: Int?, type: EventType?, onEventShown: (index: Int?, type: EventType?) -> Unit) {
    val currentOnEventShown by rememberUpdatedState(onEventShown)
    LaunchedEffect(typeName, index, type) { currentOnEventShown(index, type) }
    DisposableEffect(Unit) { onDispose { currentOnEventShown(null, null) } }
}

/**
 * The Events [definition] can have at all: only custom Blocks in the project's own, and those about states only with states.
 */
private fun addableEventTypesOf(isProject: Boolean, definition: BlockTypeDefinition, scope: BlockScope) = if (isProject) {
    listOf(EventType.CUSTOM_BLOCK)
} else {
    EventType.entries.filter { it.isAvailableIn(definition.kind) && (!it.isAboutState || scope.stateNames.isNotEmpty()) }
}

/**
 * The Event of a type whose Blocks are shown, by its [index] and the [key] that stays with it.
 */
private class ShownBlocks(val event: EventDefinition, val index: Int, val key: Long)

/**
 * What is edited: the type's own details, or if it [isProject], what the shared custom Blocks are for.
 */
@Composable
private fun EditedTypeHeader(
    isProject: Boolean,
    definition: BlockTypeDefinition,
    inheritance: Inheritance,
    isChangedByHand: Boolean,
    highlight: ActorTypeHighlight?,
    onTypeSelected: (String) -> Unit,
    actions: BlockTypeEditorActions,
) = if (isProject) {
    ProjectCustomBlocksHeader()
} else {
    TypeDetails(definition, inheritance, isChangedByHand, highlight?.key?.takeIf { highlight.eventIndex == null && highlight.property == null }, onTypeSelected, actions)
}

/**
 * The Blocks of the Event at [shownIndex], as cards, or every Event's as a page ([LocalPageViewSetting]).
 */
@Composable
private fun EditedBlocks(
    identity: Any,
    definition: BlockTypeDefinition,
    shownIndex: Int?,
    eventKeys: List<Long>,
    onEventSelected: (key: Long) -> Unit,
    scope: BlockScope,
    ownCategories: List<String>,
    actions: BlockTypeEditorActions,
    blockDrop: BlockEventDrop,
    highlight: ActorTypeHighlight?,
    addedBlock: AddedBlock?,
    lists: EditorLists,
    modifier: Modifier = Modifier,
) = if (LocalPageViewSetting.current.isPage) {
    TypePage(
        modifier = modifier,
        definition = definition,
        scope = scope,
        eventKeys = eventKeys,
        shownIndex = shownIndex,
        onEventSelected = onEventSelected,
        actions = actions,
        blockDrop = blockDrop,
        highlight = highlight,
        addedBlock = addedBlock,
        lists = lists,
        identity = identity,
        section = { event, index -> EventSection(event, index, scope, ownCategories, actions) },
    )
} else {
    ShownEventBlocks(
        modifier = modifier,
        identity = identity,
        shown = shownIndex?.let { ShownBlocks(definition.events[it], it, eventKeys[it]) },
        scope = scope,
        ownCategories = ownCategories,
        actions = actions,
        dragState = blockDrop.dragState,
        highlight = highlight,
        addedBlock = addedBlock,
        lists = lists,
    )
}

/**
 * The Blocks of the Event [shown], or how to pick one.
 */
@Composable
private fun ShownEventBlocks(
    identity: Any,
    shown: ShownBlocks?,
    scope: BlockScope,
    ownCategories: List<String>,
    actions: BlockTypeEditorActions,
    dragState: BlockDragState,
    highlight: ActorTypeHighlight?,
    addedBlock: AddedBlock?,
    lists: EditorLists,
    modifier: Modifier = Modifier,
) = EventBlocks(
    modifier = modifier,
    event = shown?.event,
    scope = scope,
    changes = remember(actions, shown?.index) { actions.subjectChangesOf(shown?.index ?: 0) },
    onBlockChange = { blockIndex, block -> shown?.index?.let { actions.editBlock(it, blockIndex, block) } },
    dragState = dragState,
    rangeActions = (shown?.index ?: 0).let { index -> remember(actions, index) { actions.rangeActions(index) } },
    highlight = highlight?.takeIf { it.eventIndex == shown?.index },
    listIdentity = identity to shown?.key,
    addedBlock = addedBlock?.takeIf { it.eventKey == shown?.key },
    lists = lists,
    notes = { RefusedEditNotes(actions.refusedIn(EditorArea.BLOCKS), actions.name, actions.refusedEdits::dismiss) },
    eventSection = { event -> shown?.index?.let { EventSection(event, it, scope, ownCategories, actions) } },
)

/**
 * What [event], the one at [eventIndex], holds besides its Blocks.
 */
@Composable
private fun EventSection(event: EventDefinition, eventIndex: Int, scope: BlockScope, ownCategories: List<String>, actions: BlockTypeEditorActions) {
    if (event.type.isCustomBlock) CustomBlockSection(event, scope, actions, ownCategories)
    if (event.type == EventType.DECIDE_STATE) RuleGroupSection(event, onGroupChange = { group -> actions.setRuleGroup(eventIndex, group) })
    LocalValuesSection(event, eventIndex, scope, actions)
}

/**
 * The Blocks dragged in the editor of the type of [identity], which outlive the definitions they are composed with, so they drop into
 * the latest [eventIndex] (or the Event of [eventKeys] they are let go over) of the latest [definition] through the latest
 * [actions]. Where a new one went in the Event shown is told to [onBlockAdded].
 */
@Composable
private fun rememberBlockEventDrop(
    identity: Any,
    definition: BlockTypeDefinition,
    scope: BlockScope,
    eventIndex: Int?,
    eventKeys: List<Long>,
    actions: BlockTypeEditorActions,
    onBlockAdded: (AddedBlock) -> Unit,
): BlockEventDrop {
    val currentScope by rememberUpdatedState(scope)
    val currentDefinition by rememberUpdatedState(definition)
    val currentEventIndex by rememberUpdatedState(eventIndex)
    val currentEventKeys by rememberUpdatedState(eventKeys)
    val currentActions by rememberUpdatedState(actions)
    val currentOnBlockAdded by rememberUpdatedState(onBlockAdded)
    return remember(identity) {
        BlockEventDrop(
            scope = { currentScope },
            events = { currentDefinition.events },
            shownEventIndex = { currentEventIndex },
            eventIndexOf = { key -> currentEventKeys.indexOf(key).takeIf { it >= 0 } },
            onDrop = { block, gap ->
                currentEventIndex?.let { index ->
                    when (block) {
                        is DraggedBlock.New -> currentEventKeys[index].let { key -> currentActions.addBlock(index, block.block, gap) { currentOnBlockAdded(AddedBlock(key, gap)) } }
                        is DraggedBlock.Existing -> if (currentDefinition.events.getOrNull(index)?.blocks?.getOrNull(block.index) == block.block) {
                            currentActions.moveBlock(index, block.index, gap)
                        }
                    }
                }
            },
            onDropInto = { block, targetIndex, droppedAt, onSuccess ->
                val gap = droppedAt ?: currentDefinition.events.getOrNull(targetIndex)?.let { currentScope.gapFor(block.block, it) }
                when (block) {
                    is DraggedBlock.New -> currentActions.addBlock(targetIndex, block.block, gap, onSuccess)
                    is DraggedBlock.Existing -> currentEventIndex?.let { currentActions.moveBlockToEvent(it, block.index, targetIndex, gap, onSuccess) }
                }
            },
        )
    }
}

/**
 * The header, description, and (when [isChangedByHand]) the notice about hand-made changes of [definition], one under the
 * other in the caller's column.
 */
@Composable
private fun TypeDetails(
    definition: BlockTypeDefinition,
    inheritance: Inheritance,
    isChangedByHand: Boolean,
    flashKey: Any?,
    onTypeSelected: (String) -> Unit,
    actions: BlockTypeEditorActions,
) {
    BlockTypeHeader(
        definition = definition,
        inheritance = inheritance,
        flashKey = flashKey,
        onRename = actions::rename,
        onParentChange = actions::setParent,
        onOnlyParentChange = actions::setOnlyParent,
        onTypeSelected = onTypeSelected,
        onConvertToCode = actions::convertToCode,
        onDelete = actions::delete,
    )
    DescriptionPreview(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        name = definition.name,
        description = definition.description,
        maximumLength = SetDescription.MAXIMUM_LENGTH,
        onDescriptionChange = actions::setDescription,
        action = {
            val prompt = if (definition is ManagerTypeDefinition) Res.string.assistant_prompt_describe_manager_type else Res.string.assistant_prompt_describe_actor_type
            WriteDescriptionButton(prompt = stringResource(prompt, definition.name))
        },
    )
    MentionedInRow(
        modifier = Modifier.padding(start = 12.dp, end = 16.dp, bottom = 6.dp),
        path = DefinitionPaths.definitionPath(definition),
    )
    HealthHintsList(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        place = HealthFindingPlace.Type(definition.name),
    )
    if (isChangedByHand) {
        ChangedByHandNotice(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            actorTypeName = definition.name,
            onDiscard = actions::discardChangesMadeByHand,
            onConvertToCode = actions::convertToCode.takeIf { definition is ActorTypeDefinition },
        )
    }
}

/**
 * The Block being dragged, following the pointer.
 */
@Composable
private fun DragPreview(dragState: BlockDragState) {
    val dragged = dragState.dragged ?: return
    DragPreviewChip(
        pointer = { dragState.pointer },
        icon = dragged.kind.icon,
        tint = dragged.kind.category.accent.color,
        text = stringResource(dragged.kind.title),
    )
}

/**
 * What the project's own custom Blocks are, shown where a type shows its name and appearance.
 */
@Composable
private fun ProjectCustomBlocksHeader() = Row(
    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    ProjectCustomBlocksTitle(Modifier.weight(1f))
    PageViewButton()
}

@Composable
private fun ProjectCustomBlocksTitle(modifier: Modifier = Modifier) = Column(
    modifier = modifier,
) {
    Text(
        text = stringResource(Res.string.project_custom_blocks),
        style = MaterialTheme.typography.titleSmall,
    )
    Text(
        text = stringResource(Res.string.project_custom_blocks_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

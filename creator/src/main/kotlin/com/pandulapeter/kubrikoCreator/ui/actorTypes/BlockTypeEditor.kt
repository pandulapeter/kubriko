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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.actors.indexWithOther
import com.pandulapeter.kubrikoCreator.actors.waitProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.project.SetDescription
import com.pandulapeter.kubrikoCreator.ui.HealthFindingPlace
import com.pandulapeter.kubrikoCreator.ui.HealthHintsList
import com.pandulapeter.kubrikoCreator.ui.WriteDescriptionButton
import com.pandulapeter.kubrikoCreator.ui.components.DescriptionPreview
import com.pandulapeter.kubrikoCreator.ui.components.DragPreviewChip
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
    val name = definition.name
    val eventSelection = remember(identity) { EventSelectionState() }
    val eventKeys = remember(eventSelection, definition.events) { eventSelection.keysOf(definition.events) }
    val eventIndex = eventSelection.shownIndex(eventKeys, highlight)
    val event = eventIndex?.let { definition.events[it] }
    val currentOnEventShown by rememberUpdatedState(onEventShown)
    LaunchedEffect(name, eventIndex, event?.type) { currentOnEventShown(eventIndex, event?.type) }
    DisposableEffect(Unit) { onDispose { currentOnEventShown(null, null) } }
    val actions = rememberBlockTypeEditorActions(definition, onCommand, onCommandIfValid)
    val selectAddedEvent: () -> Unit = { currentDefinition()?.let { eventSelection.selectAdded(it.events) } }
    var addedBlock by remember(identity) { mutableStateOf<AddedBlock?>(null) }
    val propertyItemKeys = remember(identity) { ListItemKeys<PropertyDefinition>() }
    val propertyKeys = remember(propertyItemKeys, definition.properties) { propertyItemKeys.update(definition.properties) }
    val blockDrop = rememberBlockEventDrop(identity, definition, scope, eventIndex, eventKeys, actions) { addedBlock = it }
    val paletteState = remember { PaletteState() }
    // The project's own custom Blocks are no type: no name, appearance, or Properties, and only custom Blocks as Events.
    val isProject = name == ProjectCustomBlocks.TYPE_NAME
    val eventListLabels = if (isProject) EventListLabels.SHARED_CUSTOM_BLOCKS else EventListLabels.TYPE
    Column {
        if (isProject) {
            ProjectCustomBlocksHeader()
        } else {
            TypeDetails(
                definition = definition,
                inheritance = inheritance,
                isChangedByHand = isChangedByHand,
                flashKey = highlight?.key?.takeIf { highlight.eventIndex == null && highlight.property == null },
                onTypeSelected = onTypeSelected,
                actions = actions,
            )
        }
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
                details = if (isProject) null else { columnModifier -> DetailsColumn(columnModifier, definition, scope, sprites, fonts, propertyKeys, inheritance, actions, highlight, ShownEvent(eventIndex) { eventSelection.select(eventKeys[it]) }) },
                events = { columnModifier ->
                    EventList(
                        modifier = columnModifier,
                        addableEvents = addableEventsOf(if (isProject) listOf(EventType.CUSTOM_BLOCK) else EventType.entries.filter { it.isAvailableIn(definition.kind) && (!it.isAboutState || scope.stateNames.isNotEmpty()) }, scope.customEvents.keys, scope.kotlinEvents),
                        events = definition.events,
                        scope = scope,
                        keys = eventKeys,
                        isRecentlyAdded = eventSelection::isRecentlyAdded,
                        listIdentity = identity,
                        inheritedEvents = inheritance.events,
                        onOverride = { event -> actions.overrideEvent(event, selectAddedEvent) },
                        blockDrop = blockDrop,
                        labels = eventListLabels,
                        selectedIndex = eventIndex,
                        onSelected = { eventSelection.select(eventKeys[it]) },
                        onAdded = { added -> actions.addEvent(added.type, added.customEvent, selectAddedEvent) },
                        // The shared custom Blocks' order isn't saved: their files load sorted by name.
                        onMoved = if (isProject) null else actions::moveEvent,
                        onRemoved = { actions.removeEvent(it, scope) },
                        highlight = highlight,
                    )
                },
                blocks = { columnModifier ->
                    EventBlocks(
                        modifier = columnModifier,
                        event = event,
                        scope = scope,
                        onKeyChange = { key -> eventIndex?.let { actions.setEventKey(it, key) } },
                        onTimerChange = { timer -> eventIndex?.let { actions.setEventTimer(it, timer) } },
                        onTimerRename = actions::renameTimer,
                        onTimerDelete = actions::deleteTimer,
                        onRoutineRename = actions::renameRoutine,
                        onStateChange = { state -> eventIndex?.let { actions.setEventState(it, state) } },
                        onOtherActorTypeChange = { other -> eventIndex?.let { actions.setEventOtherActorType(it, other) } },
                        onCustomEventChange = { customEvent -> eventIndex?.let { actions.setEventCustomEvent(it, customEvent) } },
                        onBlockChange = { blockIndex, block -> eventIndex?.let { actions.editBlock(it, blockIndex, block) } },
                        dragState = blockDrop.dragState,
                        onBlockMoved = { blockIndex, gap -> eventIndex?.let { actions.moveBlock(it, blockIndex, gap) } },
                        onBlockDuplicated = { blockIndex -> eventIndex?.let { actions.duplicateBlock(it, blockIndex) } },
                        onBlockRemoved = { blockIndex -> eventIndex?.let { actions.removeBlock(it, blockIndex) } },
                        highlight = highlight?.takeIf { it.eventIndex == eventIndex },
                        listIdentity = identity to eventIndex?.let(eventKeys::get),
                        addedBlock = addedBlock,
                        eventSection = { shown ->
                            if (shown.type.isCustomBlock) CustomBlockSection(shown, scope, actions, ownCategories)
                            if (shown.type == EventType.DECIDE_STATE) eventIndex?.let { RuleGroupSection(shown, onGroupChange = { group -> actions.setRuleGroup(it, group) }) }
                            eventIndex?.let { LocalValuesSection(shown, it, scope, actions) }
                        },
                    )
                },
                palette = { columnModifier ->
                    EditorPalette(columnModifier, eventIndex, event, scope, blockDrop.dragState, paletteState, actions) { addedBlock = it }
                },
            )
        }
    }
    DragPreview(blockDrop.dragState)
}

/**
 * The palette of the Blocks [event] (none while no Event is shown) can use, offering every custom Block of [scope] but the
 * one [event] is, which would run itself. A Block picked from it is added to the Event at [eventIndex] through [actions],
 * and where it went is told to [onBlockAdded].
 */
@Composable
private fun EditorPalette(
    modifier: Modifier,
    eventIndex: Int?,
    event: EventDefinition?,
    scope: BlockScope,
    dragState: BlockDragState,
    state: PaletteState,
    actions: BlockTypeEditorActions,
    onBlockAdded: (AddedBlock) -> Unit,
) = BlockPalette(
    modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerLow),
    eventType = event?.type,
    result = event?.result,
    typeKind = scope.kind,
    customBlocks = remember(scope, event) { callableCustomBlocks(scope).filter { it.isBlock && (event == null || (!it.isCalledFrom(event) && scope.forEvent(event).canWaitFor(it))) } },
    dragState = dragState,
    onBlockSelected = { block ->
        if (eventIndex != null && event != null) {
            val gap = scope.gapFor(block, event)
            actions.addBlock(eventIndex, block, gap) { onBlockAdded(AddedBlock(gap ?: event.blocks.size)) }
        }
    },
    state = state,
    takesTimers = scope.typeName != ProjectCustomBlocks.TYPE_NAME,
    hasOther = remember(scope, event) { event != null && scope.forEvent(event).indexWithOther(event.blocks) != null },
    canWait = remember(scope, event) { event != null && scope.forEvent(event).waitProblem == null },
)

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
                        is DraggedBlock.New -> currentActions.addBlock(index, block.block, gap) { currentOnBlockAdded(AddedBlock(gap)) }
                        is DraggedBlock.Existing -> if (currentDefinition.events.getOrNull(index)?.blocks?.getOrNull(block.index) == block.block) {
                            currentActions.moveBlock(index, block.index, gap)
                        }
                    }
                }
            },
            onDropInto = { block, targetIndex, onSuccess ->
                val gap = currentDefinition.events.getOrNull(targetIndex)?.let { currentScope.gapFor(block.block, it) }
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
private fun ProjectCustomBlocksHeader() = Column(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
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

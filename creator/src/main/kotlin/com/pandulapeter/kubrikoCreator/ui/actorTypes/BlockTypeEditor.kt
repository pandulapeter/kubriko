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
import androidx.compose.foundation.lazy.LazyColumn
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
import com.pandulapeter.kubrikoCreator.actors.ActorAppearance
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.actors.indexWithOther
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.project.SetDescription
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.ui.HealthFindingPlace
import com.pandulapeter.kubrikoCreator.ui.HealthHintsList
import com.pandulapeter.kubrikoCreator.ui.LocalUsageFinder
import com.pandulapeter.kubrikoCreator.ui.WriteDescriptionButton
import com.pandulapeter.kubrikoCreator.ui.components.DescriptionPreview
import com.pandulapeter.kubrikoCreator.ui.components.DragPreviewChip
import com.pandulapeter.kubrikoCreator.ui.screenplay.MentionedInRow
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.actor_type_properties_empty
import kubriko.creator.generated.resources.assistant_prompt_describe_actor_type
import kubriko.creator.generated.resources.assistant_prompt_describe_manager_type
import kubriko.creator.generated.resources.manager_type_properties_empty
import kubriko.creator.generated.resources.project_custom_blocks
import kubriko.creator.generated.resources.project_custom_blocks_hint
import org.jetbrains.compose.resources.stringResource

/**
 * Edits a block-built Actor type or Manager type in GameMaker's arrangement: its appearance (or, for a Manager type,
 * the texts and Kotlin UI it shows) and Properties, the column of its Events, the Blocks of the selected Event in the order they run,
 * and the palette of Blocks to add.
 *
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
    highlight: ActorTypeHighlight? = null,
    onEventShown: (index: Int?, type: EventType?) -> Unit = { _, _ -> },
) = Box(
    modifier = modifier,
) {
    val name = definition.name
    val eventSelection = remember(name) { EventSelectionState() }
    val eventKeys = remember(eventSelection, definition.events) { eventSelection.keysOf(definition.events) }
    val eventIndex = eventSelection.shownIndex(eventKeys, highlight)
    val event = eventIndex?.let { definition.events[it] }
    val currentOnEventShown by rememberUpdatedState(onEventShown)
    LaunchedEffect(eventIndex, event?.type) { currentOnEventShown(eventIndex, event?.type) }
    DisposableEffect(Unit) { onDispose { currentOnEventShown(null, null) } }
    val actions = remember(definition, onCommand, onCommandIfValid) { BlockTypeEditorActions(definition, onCommand, onCommandIfValid) }
    val selectAddedEvent: () -> Unit = { currentDefinition()?.let { eventSelection.selectAdded(it.events) } }
    var addedBlock by remember(name) { mutableStateOf<AddedBlock?>(null) }
    val propertyItemKeys = remember(name) { ListItemKeys<PropertyDefinition>() }
    val propertyKeys = remember(propertyItemKeys, definition.properties) { propertyItemKeys.update(definition.properties) }
    val blockDrop = rememberBlockEventDrop(name, definition, scope, eventIndex, eventKeys, actions)
    val dragState = blockDrop.dragState
    // The project's own custom Blocks are no type: no name, appearance, or Properties, and only custom Blocks as Events.
    val isProject = name == ProjectCustomBlocks.TYPE_NAME
    Column {
        if (!isProject) {
            TypeDetails(
                definition = definition,
                inheritance = inheritance,
                isChangedByHand = isChangedByHand,
                flashKey = highlight?.key?.takeIf { highlight.eventIndex == null && highlight.property == null },
                onTypeSelected = onTypeSelected,
                actions = actions,
            )
            HorizontalDivider()
        } else {
            ProjectCustomBlocksHeader()
            HorizontalDivider()
        }
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
            val columns = remember(maxWidth) { BlockTypeEditorColumns.of(maxWidth) }
            BlockTypeEditorBody(
                modifier = Modifier.fillMaxSize(),
                columns = columns,
                typeName = name,
                details = if (isProject) null else { columnModifier -> DetailsColumn(columnModifier, definition, scope, sprites, fonts, propertyKeys, inheritance, actions, highlight) },
                events = { columnModifier ->
                    EventList(
                        modifier = columnModifier,
                        addableEvents = addableEventsOf(if (isProject) listOf(EventType.CUSTOM_BLOCK) else EventType.entries.filter { it.isAvailableIn(definition.kind) && (!it.isAboutState || scope.stateNames.isNotEmpty()) }, scope.customEvents.keys, scope.kotlinEvents),
                        events = definition.events,
                        scope = scope,
                        keys = eventKeys,
                        isRecentlyAdded = eventSelection::isRecentlyAdded,
                        listIdentity = name,
                        inheritedEvents = inheritance.events,
                        onOverride = { event -> actions.overrideEvent(event, selectAddedEvent) },
                        blockDrop = blockDrop,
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
                        onStateChange = { state -> eventIndex?.let { actions.setEventState(it, state) } },
                        onOtherActorTypeChange = { other -> eventIndex?.let { actions.setEventOtherActorType(it, other) } },
                        onCustomEventChange = { customEvent -> eventIndex?.let { actions.setEventCustomEvent(it, customEvent) } },
                        onBlockChange = { blockIndex, block -> eventIndex?.let { actions.editBlock(it, blockIndex, block) } },
                        dragState = dragState,
                        onBlockRemoved = { blockIndex -> eventIndex?.let { actions.removeBlock(it, blockIndex) } },
                        highlight = highlight?.takeIf { it.eventIndex == eventIndex },
                        listIdentity = name to eventIndex?.let(eventKeys::get),
                        addedBlock = addedBlock,
                        eventSection = { shown ->
                            if (shown.type.isCustomBlock) CustomBlockSection(shown, definition.customBlocks.mapNotNull { other -> other.name }.filter { other -> other != shown.name }, scope, actions, ownCategories)
                            if (shown.type == EventType.DECIDE_STATE) eventIndex?.let { RuleGroupSection(shown, onGroupChange = { group -> actions.setRuleGroup(it, group) }) }
                            eventIndex?.let { LocalValuesSection(shown, it, scope, actions) }
                        },
                    )
                },
                palette = { columnModifier ->
                    EditorPalette(columnModifier, event, scope, dragState) { block ->
                        if (eventIndex != null && event != null) {
                            val gap = scope.gapFor(block, event)
                            actions.addBlock(eventIndex, block, gap)
                            addedBlock = AddedBlock(gap ?: event.blocks.size)
                        }
                    }
                },
            )
        }
    }
    DragPreview(dragState)
}

/**
 * The palette of the Blocks [event] (none while no Event is shown) can use, offering every custom Block of [scope] but the
 * one [event] is, which would run itself.
 */
@Composable
private fun EditorPalette(
    modifier: Modifier,
    event: EventDefinition?,
    scope: BlockScope,
    dragState: BlockDragState,
    onBlockSelected: (BlockDefinition) -> Unit,
) = BlockPalette(
    modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerLow),
    eventType = event?.type,
    result = event?.result,
    typeKind = scope.kind,
    customBlocks = remember(scope, event) { callableCustomBlocks(scope).filter { it.isBlock && (event == null || !it.isCalledFrom(event)) } },
    dragState = dragState,
    onBlockSelected = onBlockSelected,
    takesTimers = scope.typeName != ProjectCustomBlocks.TYPE_NAME,
    hasOther = remember(scope, event) { event != null && scope.forEvent(event).indexWithOther(event.blocks) != null },
)

/**
 * The Blocks dragged in the type [name]'s editor, which outlive the definitions they are composed with, so they drop into
 * the latest [eventIndex] (or the Event of [eventKeys] they are let go over) of the latest [definition] through the latest
 * [actions].
 */
@Composable
private fun rememberBlockEventDrop(
    name: String,
    definition: BlockTypeDefinition,
    scope: BlockScope,
    eventIndex: Int?,
    eventKeys: List<Long>,
    actions: BlockTypeEditorActions,
): BlockEventDrop {
    val currentScope by rememberUpdatedState(scope)
    val currentDefinition by rememberUpdatedState(definition)
    val currentEventIndex by rememberUpdatedState(eventIndex)
    val currentEventKeys by rememberUpdatedState(eventKeys)
    val currentActions by rememberUpdatedState(actions)
    return remember(name) {
        BlockEventDrop(
            scope = { currentScope },
            events = { currentDefinition.events },
            shownEventIndex = { currentEventIndex },
            eventIndexOf = { key -> currentEventKeys.indexOf(key).takeIf { it >= 0 } },
            onDrop = { block, gap ->
                currentEventIndex?.let { index ->
                    when (block) {
                        is DraggedBlock.New -> currentActions.addBlock(index, block.block, gap)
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
 * The column of [definition]'s appearance (for an Actor type), its Properties, and (for a Manager type) the texts and Kotlin UI
 * it shows.
 */
@Composable
private fun PropertiesColumn(
    definition: BlockTypeDefinition,
    scope: BlockScope,
    sprites: SpriteChoices,
    fonts: List<String>,
    propertyKeys: List<Long>,
    inheritedProperties: List<InheritedProperty>,
    inheritedAppearance: ActorAppearance,
    kotlinParent: KotlinParent?,
    actions: BlockTypeEditorActions,
    flashedProperty: Pair<Any, String>?,
    modifier: Modifier = Modifier,
    findUsages: ((RelationSubject) -> Unit)? = LocalUsageFinder.current,
) = LazyColumn(
    modifier = modifier,
) {
    if (definition is ActorTypeDefinition) {
        item {
            Column {
                AppearanceColumn(
                    definition = definition,
                    inherited = inheritedAppearance,
                    kotlinParent = kotlinParent,
                    sprites = sprites,
                    onChange = actions::setAppearance,
                    onSheetChange = actions::setSpriteSheet,
                )
                HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
                MovementColumn(
                    definition = definition,
                    onChange = actions::setMovement,
                )
                HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
                StatesSection(
                    own = definition.states,
                    inherited = scope.stateNames - definition.states.toSet(),
                    familyStates = scope.family?.familyStatesOf(definition.name) ?: definition.states,
                    onAdded = actions::addState,
                    onRenamed = actions::renameState,
                    onMoved = actions::moveState,
                    onDeleted = actions::deleteState,
                    onFindUsages = findUsages?.let { find -> { state -> find(RelationSubject.State(definition.name, state)) } },
                    carriedActors = scope.family?.carriedActorsOf(definition.name).orEmpty(),
                    actorTypeNames = scope.actorTypeNames,
                    onCarriedChanged = actions::setCarriedActor,
                )
                HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
    propertyListItems(
        properties = definition.properties,
        propertyKeys = propertyKeys,
        typeKind = definition.kind,
        inheritedProperties = inheritedProperties,
        emptyHint = if (definition is ManagerTypeDefinition) Res.string.manager_type_properties_empty else Res.string.actor_type_properties_empty,
        onAdded = actions::addProperty,
        onChanged = actions::editProperty,
        onRenamed = actions::renameProperty,
        onRemoved = actions::removeProperty,
        flashedProperty = flashedProperty,
        onFindUsages = findUsages?.let { find ->
            { name -> find(RelationSubject.Property(inheritedProperties.firstOrNull { it.property.name == name && !it.hasOwnValue }?.owner ?: definition.name, name)) }
        },
        choices = ReferenceChoices(scope.actorTypeNames, scope.audioFiles),
    )
    if (definition is ManagerTypeDefinition) {
        item {
            Column {
                HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
                ScreenTextList(
                    texts = definition.texts,
                    scope = scope,
                    fonts = fonts,
                    onAdded = actions::addText,
                    onChanged = actions::editText,
                    onRemoved = actions::removeText,
                )
                HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
                KotlinUiSection(
                    managerTypeName = definition.name,
                    code = definition.kotlinUi,
                    onCodeChange = actions::setKotlinUi,
                )
                HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
                ComposableSection(
                    composable = definition.composable,
                    onCreate = actions::createComposable,
                    onRemove = actions::removeComposable,
                )
            }
        }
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
 * The column of the type's appearance (or texts and Kotlin UI) and Properties, with [highlight]'s Property flashing.
 */
@Composable
private fun DetailsColumn(
    modifier: Modifier,
    definition: BlockTypeDefinition,
    scope: BlockScope,
    sprites: SpriteChoices,
    fonts: List<String>,
    propertyKeys: List<Long>,
    inheritance: Inheritance,
    actions: BlockTypeEditorActions,
    highlight: ActorTypeHighlight?,
) = PropertiesColumn(
    modifier = modifier,
    definition = definition,
    scope = scope,
    sprites = sprites,
    fonts = fonts,
    propertyKeys = propertyKeys,
    inheritedProperties = inheritance.properties,
    inheritedAppearance = inheritance.appearance,
    kotlinParent = inheritance.kotlinParent,
    actions = actions,
    flashedProperty = highlight?.property?.let { property -> highlight.key to property },
)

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

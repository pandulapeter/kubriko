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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.ActorAppearance
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.RuleList
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.ui.LocalUsageFinder
import com.pandulapeter.kubrikoCreator.ui.keepInView
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.actor_type_properties_empty
import kubriko.creator.generated.resources.manager_type_properties_empty

/**
 * The column of the type's appearance (or texts and Kotlin UI) and Properties, with [highlight]'s Property scrolled into
 * view and flashing.
 */
@Composable
internal fun DetailsColumn(
    modifier: Modifier,
    definition: BlockTypeDefinition,
    scope: BlockScope,
    sprites: SpriteChoices,
    fonts: List<String>,
    propertyKeys: List<Long>,
    inheritance: Inheritance,
    actions: BlockTypeEditorActions,
    highlight: ActorTypeHighlight?,
    shownEvent: ShownEvent,
) = Column(modifier = modifier) {
    val listState = rememberLazyListState()
    LaunchedEffect(highlight?.key) {
        highlight?.property?.let { propertyItemIndexOf(it, definition.properties, inheritance.properties) }?.let { listState.keepInView(itemsAboveProperties(definition) + it) }
    }
    EditorNotes { RefusedEditNotes(actions.refusedIn(EditorArea.DETAILS), actions.name, actions.refusedEdits::dismiss) }
    PropertiesColumn(
        modifier = Modifier.weight(1f),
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
        shownEvent = shownEvent,
        listState = listState,
    )
}

/**
 * How many items the column of [definition] has before its [propertyListItems]: an Actor type's appearance.
 */
private fun itemsAboveProperties(definition: BlockTypeDefinition) = if (definition is ActorTypeDefinition) 1 else 0

/**
 * The Event shown ([selectedEventIndex]), whose rules and state the Rules and States sections mark, and how an Event they
 * open is shown.
 */
internal class ShownEvent(
    val selectedEventIndex: Int?,
    val onSelected: (eventIndex: Int) -> Unit,
)

/**
 * The column of [definition]'s appearance (for an Actor type) and Properties, then its movement, interactions, States, and
 * rules (for an Actor type) or the texts and Kotlin UI it shows (for a Manager type).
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
    shownEvent: ShownEvent,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    findUsages: ((RelationSubject) -> Unit)? = LocalUsageFinder.current,
) = LazyColumn(
    modifier = modifier,
    state = listState,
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
        choices = ReferenceChoices(scope.actorNames, scope.audioFiles),
    )
    if (definition is ActorTypeDefinition) {
        item {
            Column {
                HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
                MovementColumn(
                    definition = definition,
                    family = scope.family,
                    onChange = actions::setMovement,
                )
                HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
                InteractsColumn(
                    definition = definition,
                    family = scope.family,
                    onChange = actions::setInteracts,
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
                    eventLinks = StateEventLinks(definition.events, scope, shownEvent.selectedEventIndex, shownEvent.onSelected),
                )
                if (scope.stateNames.isNotEmpty()) {
                    HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
                    RulesSection(
                        groups = remember(definition, scope.family) { RuleList.of(definition, scope.family) },
                        definition = definition,
                        parent = scope.family?.parentOf(definition.name),
                        selectedEventIndex = shownEvent.selectedEventIndex,
                        onRuleSelected = shownEvent.onSelected,
                        onMoved = { rule, drop -> actions.moveRule(rule.eventIndex, rule.blockIndex, drop.targetEventIndex, drop.targetBlockIndex, drop.isAfter) },
                        scrollState = listState,
                        scope = scope,
                    )
                }
            }
        }
    }
    if (definition is ManagerTypeDefinition) {
        item { ManagerTypeSections(definition, scope, fonts, actions) }
    }
}

/**
 * What a Manager type shows: its texts, its Kotlin UI, and its Composable.
 */
@Composable
private fun ManagerTypeSections(
    definition: ManagerTypeDefinition,
    scope: BlockScope,
    fonts: List<String>,
    actions: BlockTypeEditorActions,
) = Column {
    SavedChoice(
        definition = definition,
        onChange = actions::setSaved,
    )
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
        onCodeLeft = actions::keepKotlinUi,
    )
    HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
    ComposableSection(
        composable = definition.composable,
        onCreate = actions::createComposable,
        onRemove = actions::removeComposable,
    )
}

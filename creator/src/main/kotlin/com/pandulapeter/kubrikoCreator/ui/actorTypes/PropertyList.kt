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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.FieldErrorText
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.ListItemKeys
import com.pandulapeter.kubrikoCreator.ui.components.MenuIconButton
import com.pandulapeter.kubrikoCreator.ui.components.PanelHeader
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenu
import com.pandulapeter.kubrikoCreator.ui.components.flashBackground
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_add_property
import kubriko.creator.generated.resources.action_find_usages
import kubriko.creator.generated.resources.action_remove
import kubriko.creator.generated.resources.actor_type_properties
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.ic_close
import kubriko.creator.generated.resources.ic_property
import kubriko.creator.generated.resources.ic_search
import kubriko.creator.generated.resources.property_name
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The Properties of an Actor type: the values each of its Actors keeps, with the value they start with, as items of the
 * lazy list they are shown in, so that only the rows on screen are composed.
 *
 * @param propertyKeys The keys of [properties] (from [ListItemKeys]), so that a row keeps what is typed into it when
 * the rows above it change.
 * @param inheritedProperties Those of the parent, which [properties] may name again to give them initial values of their own.
 * @param onChanged Called with a Property's current name and what it should become, for a change of its initial value,
 *   an inherited one's too.
 * @param onRenamed Called with a Property's current name and what it should become, for a new name, returning why the
 *   Property can't have it.
 * @param flashedProperty What makes a Property's row light up, and the name of that Property.
 * @param onFindUsages Lists what refers to the Property of the given name, its own or inherited, or null where nothing
 *   can.
 */
internal fun LazyListScope.propertyListItems(
    properties: List<PropertyDefinition>,
    propertyKeys: List<Long>,
    typeKind: BlockTypeKind,
    emptyHint: StringResource,
    onAdded: (PropertyDefinition) -> Unit,
    onChanged: (name: String, PropertyDefinition) -> Unit,
    onRenamed: (name: String, PropertyDefinition) -> Rejection?,
    onRemoved: (name: String) -> Unit,
    inheritedProperties: List<InheritedProperty> = emptyList(),
    flashedProperty: Pair<Any, String>? = null,
    onFindUsages: ((name: String) -> Unit)? = null,
    choices: ReferenceChoices = ReferenceChoices(),
) {
    item {
        PanelHeader(
            icon = Res.drawable.ic_property,
            accent = Accent.PROPERTIES,
            title = stringResource(Res.string.actor_type_properties),
        ) {
            MenuIconButton(
                icon = Res.drawable.ic_add,
                label = Res.string.action_add_property,
                options = PropertyKind.entries.filter { it.isPropertyKind },
                optionText = { stringResource(it.title) },
                optionIcon = { it.icon },
                onSelected = { kind -> onAdded(kind.create(PropertyNaming.freeName(kind.defaultName, properties.map { it.name } + inheritedProperties.map { it.property.name }, typeKind))) },
            )
        }
    }
    itemsIndexed(inheritedProperties, key = { _, inherited -> inherited.property.name }) { index, inherited ->
        val name = inherited.property.name
        InheritedPropertyRow(
            modifier = propertyItemMotion()
                .flashBackground(flashedProperty?.takeIf { it.second == name }?.first)
                .propertyItemPadding(isFirst = index == 0),
            inherited = inherited,
            choices = choices,
            onChange = { onChanged(name, it) },
            onValueRemoved = { onRemoved(name) },
            onFindUsages = onFindUsages?.let { find -> { find(name) } },
        )
    }
    if (properties.isEmpty() && inheritedProperties.isEmpty()) {
        item {
            Text(
                modifier = propertyItemMotion().propertyItemPadding(isFirst = true),
                text = stringResource(emptyHint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    val names = properties.map { it.name }
    val inheritedNames = inheritedProperties.mapTo(HashSet()) { it.property.name }
    val ownProperties = properties.zip(propertyKeys).filter { (property, _) -> property.name !in inheritedNames }
    itemsIndexed(ownProperties, key = { _, (_, key) -> key }) { index, (property, _) ->
        PropertyRow(
            modifier = propertyItemMotion()
                .flashBackground(flashedProperty?.takeIf { it.second == property.name }?.first)
                .propertyItemPadding(isFirst = index == 0 && inheritedProperties.isEmpty()),
            property = property,
            otherNames = names - property.name,
            typeKind = typeKind,
            choices = choices,
            onChange = { onChanged(property.name, it) },
            onRename = { onRenamed(property.name, property.withName(it)) },
            onRemove = { onRemoved(property.name) },
            onFindUsages = onFindUsages?.let { find -> { find(property.name) } },
        )
    }
    item {
        Spacer(modifier = Modifier.height(PROPERTY_LIST_VERTICAL_PADDING))
    }
}

/**
 * Which of the [propertyListItems] shows the Property called [name], counting from the first of them, or null if none does.
 */
internal fun propertyItemIndexOf(name: String, properties: List<PropertyDefinition>, inheritedProperties: List<InheritedProperty>): Int? {
    val inheritedNames = inheritedProperties.map { it.property.name }
    val shown = inheritedNames + (properties.map { it.name } - inheritedNames.toSet())
    return shown.indexOf(name).takeIf { it >= 0 }?.let { ITEMS_ABOVE_PROPERTIES + it }
}

/**
 * How a Property's row comes, goes, and moves, at [CreatorMotion]'s pace.
 */
private fun LazyItemScope.propertyItemMotion() = Modifier.animateItem(
    fadeInSpec = CreatorMotion.medium(),
    placementSpec = CreatorMotion.medium(),
    fadeOutSpec = CreatorMotion.short(),
)

private fun Modifier.propertyItemPadding(isFirst: Boolean) = padding(
    start = 12.dp,
    end = 12.dp,
    top = if (isFirst) PROPERTY_LIST_VERTICAL_PADDING else PROPERTY_SPACING,
)

/**
 * How many of the [propertyListItems] come before the first Property.
 */
private const val ITEMS_ABOVE_PROPERTIES = 1
private val PROPERTY_LIST_VERTICAL_PADDING = 4.dp
private val PROPERTY_SPACING = 10.dp

@Composable
private fun PropertyRow(
    property: PropertyDefinition,
    otherNames: List<String>,
    typeKind: BlockTypeKind,
    choices: ReferenceChoices,
    onChange: (PropertyDefinition) -> Unit,
    onRename: (String) -> Rejection?,
    onRemove: () -> Unit,
    onFindUsages: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val hover = rememberHoverRevealState()
    val menu = rememberRightClickMenuState()
    var renameRejection by remember(property.name) { mutableStateOf<Rejection?>(null) }
    Column(
        modifier = modifier.hoverReveal(hover).rightClickMenu(menu),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                modifier = Modifier.size(16.dp),
                painter = painterResource(PropertyKind.of(property).icon),
                contentDescription = stringResource(PropertyKind.of(property).title),
                tint = MaterialTheme.colorScheme.tertiary,
            )
            CommittedNameField(
                modifier = Modifier.weight(1f),
                name = property.name,
                label = Res.string.property_name,
                isValid = { PropertyNaming.validate(it, otherNames, typeKind) == null },
                onRename = onRename,
                rejection = renameRejection,
                onRejectionChange = { renameRejection = it },
            )
            Box {
                IconActionButton(modifier = Modifier.revealedWhen(hover.isActive), icon = Res.drawable.ic_close, label = Res.string.action_remove, onClick = onRemove)
                RightClickMenu(
                    menu,
                    listOfNotNull(
                        onFindUsages?.let { ContextAction(stringResource(Res.string.action_find_usages), Res.drawable.ic_search, onClick = it) },
                        ContextAction(stringResource(Res.string.action_remove), Res.drawable.ic_close, isDestructive = true, onClick = onRemove),
                    ),
                )
            }
        }
        renameRejection?.let { FieldErrorText(it.toFieldError(), Modifier.padding(start = 22.dp)) }
        Row(
            modifier = Modifier.padding(start = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InitialValueField(property, choices, onChange)
        }
    }
}

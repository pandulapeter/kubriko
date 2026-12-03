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

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.PropertyReference
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_property_choose
import kubriko.creator.generated.resources.block_property_none
import kubriko.creator.generated.resources.block_property_of_manager
import kubriko.creator.generated.resources.block_property_of_other
import kubriko.creator.generated.resources.property_kind_list
import org.jetbrains.compose.resources.stringResource

/**
 * Which of the Properties in [scope] of a kind the [reference] can use a Block uses: one of the type's own, the other Actor's, or a
 * Manager type's, or a hint to add one if there is none.
 */
@Composable
internal fun PropertyChoice(
    reference: PropertyReference,
    scope: BlockScope,
    onSelected: (PropertyReference) -> Unit,
) {
    val choices = propertyChoices(scope, reference.kind, reference.otherKind)
    val isMissing = reference.name.isNotEmpty() && !scope.hasProperty(reference)
    if (choices.isEmpty() && !isMissing) {
        Text(
            modifier = Modifier.padding(vertical = 6.dp),
            text = stringResource(Res.string.block_property_none, stringResource(if (reference.otherKind == null) reference.kind.title else Res.string.property_kind_list).lowercase()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        SearchableChoiceButton(
            label = when {
                isMissing -> missingChoiceLabel(propertyChoiceText(reference, scope))
                reference.name.isEmpty() -> stringResource(Res.string.block_property_choose)
                else -> propertyChoiceText(reference, scope)
            },
            options = choices,
            optionText = { propertyChoiceText(it, scope) },
            onSelected = onSelected,
            isMissing = isMissing,
        )
    }
}

@Composable
private fun propertyChoiceText(reference: PropertyReference, scope: BlockScope) = reference.manager?.let { owner ->
    stringResource(if (owner in scope.actorTypeNames) Res.string.block_property_of_other else Res.string.block_property_of_manager, reference.name, owner)
} ?: reference.name

/**
 * The Properties of [kind] (or of [otherKind], if there is one) a Block in [scope] can use: the type's own first, then the
 * other Actor's, then those of each other Manager type.
 */
internal fun propertyChoices(scope: BlockScope, kind: PropertyKind, otherKind: PropertyKind? = null): List<PropertyReference> {
    fun choiceOf(property: PropertyDefinition, owner: String?) = PropertyKind.of(property).takeIf { it == kind || it == otherKind }?.let { PropertyReference(property.name, it, owner) }
    return scope.properties.mapNotNull { choiceOf(it, null) } +
        scope.otherProperties.mapNotNull { (actorType, property) -> choiceOf(property, actorType) } +
        scope.managerTypes.filter { it.name != scope.typeName }.flatMap { manager -> manager.properties.mapNotNull { choiceOf(it, manager.name) } }
}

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.PropertyReference
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.call
import com.pandulapeter.kubrikoCreator.ui.components.BufferedTextField
import com.pandulapeter.kubrikoCreator.ui.components.ValueKindButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_parameter_text
import kubriko.creator.generated.resources.ic_custom_block
import kubriko.creator.generated.resources.ic_list
import kubriko.creator.generated.resources.ic_property
import kubriko.creator.generated.resources.ic_select
import kubriko.creator.generated.resources.ic_text
import kubriko.creator.generated.resources.text_value_fixed
import kubriko.creator.generated.resources.text_value_kind
import kubriko.creator.generated.resources.text_value_offered
import kubriko.creator.generated.resources.text_value_property
import kubriko.creator.generated.resources.value_item
import kubriko.creator.generated.resources.value_result
import org.jetbrains.compose.resources.stringResource

/**
 * A text a Block or a condition takes: a fixed one, typed in a field [fieldWidth] wide, a text Property's value, an item of a text list one, or what a
 * custom Block with a text result works out, unless it [offersResults] not (a text's condition, which follows only
 * Compose state).
 */
@Composable
internal fun TextValueField(
    value: TextValue,
    scope: BlockScope,
    fieldWidth: Dp,
    offersResults: Boolean = true,
    onValueChange: (TextValue) -> Unit,
): Unit = Row(
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val kind = TextValueKind.of(value)
    val kindButton: @Composable () -> Unit = {
        ValueKindButton(
            selected = kind,
            label = Res.string.text_value_kind,
            options = TextValueKind.entries.filter {
                it == kind || ((offersResults || it != TextValueKind.RESULT) && (scope.interacts || it != TextValueKind.OFFERED))
            },
            optionText = { stringResource(it.title) },
            optionIcon = { it.icon },
            onSelected = { onValueChange(it.create()) },
            isInField = kind == TextValueKind.FIXED,
        )
    }
    if (kind != TextValueKind.FIXED) kindButton()
    when (value) {
        is TextValue.Fixed -> BufferedTextField(
            modifier = Modifier.width(fieldWidth),
            value = value.text,
            onValueChange = { onValueChange(TextValue.Fixed(it)) },
            placeholder = stringResource(Res.string.block_parameter_text),
            leading = kindButton,
        )
        is TextValue.Property -> PropertyChoice(PropertyReference(value.property, PropertyKind.TEXT, value.manager), scope) {
            onValueChange(TextValue.Property(property = it.name, manager = it.manager))
        }
        is TextValue.Item -> ListItemFields(
            list = PropertyReference(value.property, PropertyKind.TEXT_LIST, value.manager),
            position = value.position,
            scope = scope,
            offersRandom = offersResults,
            offersResults = offersResults,
            onListChange = { onValueChange(value.copy(property = it.name, manager = it.manager)) },
            onPositionChange = { onValueChange(value.copy(position = it)) },
        )
        is TextValue.Result -> CustomBlockCallFields(value.call, CustomBlockResult.TEXT, scope) { onValueChange(value.withCall(it)) }
        TextValue.Offered -> Unit
    }
}

/**
 * What a text field holds, as its menu offers the choice.
 */
internal enum class TextValueKind {
    FIXED,
    PROPERTY,
    ITEM,
    RESULT,
    OFFERED,
    ;

    fun create(): TextValue = when (this) {
        FIXED -> TextValue.Fixed("")
        PROPERTY -> TextValue.Property()
        ITEM -> TextValue.Item()
        RESULT -> TextValue.Result()
        OFFERED -> TextValue.Offered
    }

    val icon
        get() = when (this) {
            FIXED -> Res.drawable.ic_text
            PROPERTY -> Res.drawable.ic_property
            ITEM -> Res.drawable.ic_list
            RESULT -> Res.drawable.ic_custom_block
            OFFERED -> Res.drawable.ic_select
        }

    val title
        get() = when (this) {
            FIXED -> Res.string.text_value_fixed
            PROPERTY -> Res.string.text_value_property
            ITEM -> Res.string.value_item
            RESULT -> Res.string.value_result
            OFFERED -> Res.string.text_value_offered
        }

    companion object {
        fun of(value: TextValue) = when (value) {
            is TextValue.Fixed -> FIXED
            is TextValue.Property -> PROPERTY
            is TextValue.Item -> ITEM
            is TextValue.Result -> RESULT
            TextValue.Offered -> OFFERED
        }
    }
}

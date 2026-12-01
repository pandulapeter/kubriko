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
import com.pandulapeter.kubrikoCreator.ui.components.MenuIconButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_parameter_text
import kubriko.creator.generated.resources.ic_custom_block
import kubriko.creator.generated.resources.ic_property
import kubriko.creator.generated.resources.ic_text
import kubriko.creator.generated.resources.text_value_fixed
import kubriko.creator.generated.resources.text_value_kind
import kubriko.creator.generated.resources.text_value_property
import kubriko.creator.generated.resources.value_result
import org.jetbrains.compose.resources.stringResource

/**
 * A text a Block or a condition takes: a fixed one, typed in a field [fieldWidth] wide, a text Property's value, or what a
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
) = Row(
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val kind = TextValueKind.of(value)
    MenuIconButton(
        icon = kind.icon,
        label = Res.string.text_value_kind,
        options = TextValueKind.entries.filter { offersResults || it != TextValueKind.RESULT || kind == TextValueKind.RESULT },
        optionText = { stringResource(it.title) },
        optionIcon = { it.icon },
        onSelected = { if (it != kind) onValueChange(it.create()) },
    )
    when (value) {
        is TextValue.Fixed -> BufferedTextField(
            modifier = Modifier.width(fieldWidth),
            value = value.text,
            onValueChange = { onValueChange(TextValue.Fixed(it)) },
            placeholder = stringResource(Res.string.block_parameter_text),
        )
        is TextValue.Property -> PropertyChoice(PropertyReference(value.property, PropertyKind.TEXT, value.manager), scope) {
            onValueChange(TextValue.Property(property = it.name, manager = it.manager))
        }
        is TextValue.Result -> CustomBlockCallFields(value.call, CustomBlockResult.TEXT, scope) { onValueChange(value.withCall(it)) }
    }
}

/**
 * What a text field holds, as its menu offers the choice.
 */
internal enum class TextValueKind {
    FIXED,
    PROPERTY,
    RESULT,
    ;

    fun create(): TextValue = when (this) {
        FIXED -> TextValue.Fixed("")
        PROPERTY -> TextValue.Property()
        RESULT -> TextValue.Result()
    }

    val icon
        get() = when (this) {
            FIXED -> Res.drawable.ic_text
            PROPERTY -> Res.drawable.ic_property
            RESULT -> Res.drawable.ic_custom_block
        }

    val title
        get() = when (this) {
            FIXED -> Res.string.text_value_fixed
            PROPERTY -> Res.string.text_value_property
            RESULT -> Res.string.value_result
        }

    companion object {
        fun of(value: TextValue) = when (value) {
            is TextValue.Fixed -> FIXED
            is TextValue.Property -> PROPERTY
            is TextValue.Result -> RESULT
        }
    }
}

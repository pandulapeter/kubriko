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

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ListBlock
import com.pandulapeter.kubrikoCreator.actors.ListChange
import com.pandulapeter.kubrikoCreator.actors.NumberRole
import com.pandulapeter.kubrikoCreator.ui.components.MenuButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_parameter_value
import kubriko.creator.generated.resources.list_change_add
import kubriko.creator.generated.resources.list_change_clear
import kubriko.creator.generated.resources.list_change_remove
import kubriko.creator.generated.resources.list_change_remove_first
import kubriko.creator.generated.resources.list_change_remove_last
import org.jetbrains.compose.resources.stringResource

/**
 * What [block] does to its list, and the value it adds or removes, if it takes one.
 */
@Composable
internal fun ListChangeFields(
    block: ListBlock,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
) {
    MenuButton(
        label = stringResource(block.change.title),
        options = ListChange.entries,
        optionText = { stringResource(it.title) },
        onSelected = { onBlockChange(block.withChange(it)) },
    )
    if (!block.change.takesValue) return
    when (block) {
        is ListBlock.ChangeNumberList -> NumberValueField(
            label = Res.string.block_parameter_value,
            value = block.value,
            scope = scope,
            role = NumberRole.VALUE,
            onValueChange = { onBlockChange(block.copy(value = it)) },
        )
        is ListBlock.ChangeTextList -> TextValueField(block.value, scope, fieldWidth = 180.dp) { onBlockChange(block.copy(value = it)) }
    }
}

private val ListChange.title
    get() = when (this) {
        ListChange.ADD -> Res.string.list_change_add
        ListChange.REMOVE -> Res.string.list_change_remove
        ListChange.REMOVE_FIRST -> Res.string.list_change_remove_first
        ListChange.REMOVE_LAST -> Res.string.list_change_remove_last
        ListChange.CLEAR -> Res.string.list_change_clear
    }

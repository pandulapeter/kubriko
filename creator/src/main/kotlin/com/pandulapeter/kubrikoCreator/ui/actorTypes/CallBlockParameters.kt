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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.CustomBlockSignature
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.ToggleValue
import com.pandulapeter.kubrikoCreator.actors.signaturesOf
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_parameter_value
import kubriko.creator.generated.resources.block_property_of_manager
import kubriko.creator.generated.resources.custom_block_choose
import org.jetbrains.compose.resources.stringResource

/**
 * A custom Block a call can choose: one the type has or inherits ([manager] null), or a Manager type's.
 */
internal data class CallableCustomBlock(
    val signature: CustomBlockSignature,
    val manager: String?,
) {
    /**
     * A call of it, giving its parameters nothing yet, so each gets its starting value.
     */
    fun toCall() = BlockDefinition.CallBlock(block = signature.name, manager = manager)

    /**
     * Whether it is the custom Block [event] is, which calling would run again from inside itself.
     */
    fun isCalledFrom(event: EventDefinition) = event.type.isCustomBlock && manager == null && event.name == signature.name
}

/**
 * The custom Blocks the Blocks of [scope] can call: the type's own and inherited ones, then each other Manager type's.
 */
internal fun callableCustomBlocks(scope: BlockScope): List<CallableCustomBlock> =
    scope.customBlocks.map { CallableCustomBlock(it, manager = null) } +
        scope.managerTypes.filter { it.name != scope.typeName }.flatMap { manager -> signaturesOf(manager).map { CallableCustomBlock(it, manager.name) } }

/**
 * [block] calling [callable] instead, keeping what it gave the parameters the new one has of the same kind.
 */
internal fun BlockDefinition.CallBlock.calling(callable: CallableCustomBlock) = copy(
    block = callable.signature.name,
    manager = callable.manager,
    arguments = arguments.filter { argument -> callable.signature.parameters.any { it.name == argument.parameter && PropertyKind.of(it) == argument.kind } },
)

/**
 * [block] giving [parameter] [argument], in place of what it gave it before.
 */
internal fun BlockDefinition.CallBlock.withArgument(parameter: PropertyDefinition, argument: BlockArgument) = copy(
    arguments = arguments.filter { it.parameter != parameter.name } + argument,
)

/**
 * The parameters of a call Block: which custom Block it calls, and a value for each of its parameters, showing the
 * parameter's starting value until the call gives it another.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CallBlockParameters(
    block: BlockDefinition.CallBlock,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    val callables = callableCustomBlocks(scope)
    val chosen = callables.firstOrNull { it.signature.name == block.block && it.manager == block.manager }

    @Composable
    fun nameOf(callable: CallableCustomBlock) = callable.manager?.let { stringResource(Res.string.block_property_of_manager, callable.signature.name, it) } ?: callable.signature.name
    SearchableChoiceButton(
        label = when {
            chosen != null -> nameOf(chosen)
            block.block.isNotEmpty() -> missingChoiceLabel(block.block)
            else -> stringResource(Res.string.custom_block_choose)
        },
        options = callables,
        optionText = { nameOf(it) },
        onSelected = { onBlockChange(block.calling(it)) },
        isMissing = chosen == null && block.block.isNotEmpty(),
    )
    chosen?.signature?.parameters?.forEach { parameter ->
        val argument = block.arguments.firstOrNull { it.parameter == parameter.name && it.kind == PropertyKind.of(parameter) } ?: BlockArgument.defaultOf(parameter)
        if (argument != null) ArgumentField(parameter, argument, scope) { onBlockChange(block.withArgument(parameter, it)) }
    }
}

/**
 * The value a call gives [parameter], named after it.
 */
@Composable
private fun ArgumentField(
    parameter: PropertyDefinition,
    argument: BlockArgument,
    scope: BlockScope,
    onArgumentChange: (BlockArgument) -> Unit,
) = Row(
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(
        text = parameter.name,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    when (argument) {
        is BlockArgument.Number -> NumberValueField(
            label = Res.string.block_parameter_value,
            value = argument.value,
            scope = scope,
            onValueChange = { onArgumentChange(argument.copy(value = it)) },
        )
        is BlockArgument.Text -> TextValueField(argument.value, scope, fieldWidth = 140.dp) { onArgumentChange(argument.copy(value = it)) }
        is BlockArgument.Toggle -> ToggleValueField(argument.value, scope, onValueChange = { onArgumentChange(argument.copy(value = it)) }) { isOn ->
            Switch(checked = isOn, onCheckedChange = { onArgumentChange(argument.copy(value = ToggleValue.Fixed(it))) })
        }
        is BlockArgument.Color -> ColorValueField(
            value = argument.value,
            scope = scope,
            onValueChange = { onArgumentChange(argument.copy(value = it)) },
        )
    }
}

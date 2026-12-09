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

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_remove_new_actor_value
import kubriko.creator.generated.resources.block_new_actor_give_value
import kubriko.creator.generated.resources.ic_close
import org.jetbrains.compose.resources.stringResource

/**
 * The values a Block adding an Actor gives the new Actor's Properties, each with a button taking it back, and a choice of the
 * Properties it could still give one, as siblings in the row around them. The other Properties keep their starting values.
 */
@Composable
internal fun NewActorValues(
    block: BlockDefinition.AddActor,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
) {
    val properties = scope.propertiesOfNew(block)
    val arrivals = rememberArrivals()
    block.arguments.forEachIndexed { index, argument ->
        key(argument.parameter) {
            val property = properties.firstOrNull { it.name == argument.parameter && PropertyKind.of(it) == argument.kind }
            Row(modifier = Modifier.fadesInOnArrival(arrivals), verticalAlignment = Alignment.CenterVertically) {
                if (property == null) {
                    Text(
                        text = missingChoiceLabel(argument.parameter),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    ArgumentField(property, argument, scope) { changed -> onBlockChange(block.copy(arguments = block.arguments.mapIndexed { i, it -> if (i == index) changed else it })) }
                }
                IconActionButton(
                    icon = Res.drawable.ic_close,
                    label = stringResource(Res.string.action_remove_new_actor_value, argument.parameter),
                    onClick = { onBlockChange(block.copy(arguments = block.arguments.filterIndexed { i, _ -> i != index })) },
                    isSmall = true,
                )
            }
        }
    }
    val remaining = properties.filter { property -> BlockArgument.defaultOf(property) != null && block.arguments.none { it.parameter == property.name } }
    if (remaining.isNotEmpty()) {
        SearchableChoiceButton(
            label = stringResource(Res.string.block_new_actor_give_value),
            options = remaining,
            optionText = { it.name },
            onSelected = { property -> BlockArgument.defaultOf(property)?.let { onBlockChange(block.copy(arguments = block.arguments + it)) } },
        )
    }
}

/**
 * [this] Block adding an Actor of [actorType] instead, keeping the values for the Properties that type has too.
 */
internal fun BlockDefinition.AddActor.adding(actorType: ActorTypeValue, scope: BlockScope) = copy(actorType = actorType).let { changed ->
    val properties = scope.propertiesOfNew(changed)
    changed.copy(arguments = arguments.filter { argument -> properties.any { it.name == argument.parameter && PropertyKind.of(it) == argument.kind } })
}

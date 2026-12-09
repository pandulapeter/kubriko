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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEvents
import com.pandulapeter.kubrikoCreator.actors.EventReceivers
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.ui.components.MenuButton
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.custom_event_choose
import kubriko.creator.generated.resources.send_next_frame
import kubriko.creator.generated.resources.send_to_actors_of_type
import kubriko.creator.generated.resources.send_to_everyone
import kubriko.creator.generated.resources.send_to_this
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The parameters of a Send Block: which custom Event it sends, who receives it (an Actor type's Actors naming the type),
 * and a field for each of the custom Event's parameters, showing its starting value until the Send gives it another.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SendEventParameters(
    block: BlockDefinition.SendEvent,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    val customEvents = scope.customEvents.values.sortedBy { it.name }
    val chosen = scope.customEvents[block.event]
    SearchableChoiceButton(
        label = when {
            chosen != null -> chosen.name
            block.event.isNotEmpty() -> missingChoiceLabel(block.event)
            else -> stringResource(Res.string.custom_event_choose)
        },
        options = customEvents,
        optionText = { it.name },
        onSelected = { onBlockChange(block.sending(it)) },
        isMissing = chosen == null && block.event.isNotEmpty(),
    )
    MenuButton(
        label = block.to.text(scope),
        options = receiversOffered(scope, block.to),
        optionText = { it.text(scope) },
        onSelected = { to -> onBlockChange(block.copy(to = to, actorType = if (to == EventReceivers.ACTORS_OF_TYPE) block.actorType else null)) },
    )
    if (block.to == EventReceivers.ACTORS_OF_TYPE) {
        ActorTypeChoice(block.actorType.orEmpty(), scope.actorTypeNames) { onBlockChange(block.copy(actorType = it)) }
    }
    chosen?.parameters?.forEach { parameter ->
        key(parameter.name) {
            val argument = block.arguments.firstOrNull { it.parameter == parameter.name && it.kind == PropertyKind.of(parameter) } ?: BlockArgument.defaultOf(parameter)
            argument?.let {
                ArgumentField(parameter, it, scope) { changed ->
                    onBlockChange(block.copy(arguments = block.arguments.filter { argument -> argument.parameter != parameter.name } + changed))
                }
            }
        }
    }
    if (scope.eventType?.let { CustomEvents.isSentNextFrame(it, scope.kind) } == true) {
        Text(
            text = stringResource(Res.string.send_next_frame),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Who a Send in [scope] can send to: this Actor only from an Actor type's Blocks, and the other Actor only where there
 * is one; [current] stays offered, so a misplaced choice still shows as chosen.
 */
internal fun receiversOffered(scope: BlockScope, current: EventReceivers) = EventReceivers.entries.filter { to ->
    to == current || when (to) {
        EventReceivers.EVERYONE, EventReceivers.ACTORS_OF_TYPE -> true
        EventReceivers.OTHER -> scope.otherActor != null
        EventReceivers.THIS -> scope.kind == BlockTypeKind.ACTOR
    }
}

/**
 * [this] Send sending [customEvent] instead, keeping what it gave the parameters the new one has of the same kind.
 */
internal fun BlockDefinition.SendEvent.sending(customEvent: CustomEventDefinition) = copy(
    event = customEvent.name,
    arguments = arguments.filter { argument -> customEvent.parameters.any { it.name == argument.parameter && PropertyKind.of(it) == argument.kind } },
)

@Composable
private fun EventReceivers.text(scope: BlockScope): String = when (this) {
    EventReceivers.EVERYONE -> stringResource(Res.string.send_to_everyone)
    EventReceivers.ACTORS_OF_TYPE -> stringResource(Res.string.send_to_actors_of_type)
    EventReceivers.OTHER -> sendToOtherText(scope)
    EventReceivers.THIS -> stringResource(Res.string.send_to_this)
}

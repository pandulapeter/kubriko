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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.EventType
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_add_choice
import kubriko.creator.generated.resources.action_add_line
import kubriko.creator.generated.resources.beat_blocks_empty
import kubriko.creator.generated.resources.block_wait_for_event
import kubriko.creator.generated.resources.block_wait_until
import kubriko.creator.generated.resources.conversation_blocks_empty
import kubriko.creator.generated.resources.event_blocks_empty
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What an Event of [type] says while it has no Blocks: how to add one, or, for a conversation and a beat, what it does without any,
 * with the Blocks it most likely starts with a click away ([onBlockAdded]).
 */
@Composable
internal fun EventWithoutBlocks(type: EventType, modifier: Modifier = Modifier, onBlockAdded: (BlockDefinition) -> Unit) = Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(6.dp),
) {
    Text(
        text = stringResource(
            when (type) {
                EventType.CONVERSATION -> Res.string.conversation_blocks_empty
                EventType.BEAT -> Res.string.beat_blocks_empty
                else -> Res.string.event_blocks_empty
            },
        ),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val firstBlocks = firstBlocksOf(type)
    if (firstBlocks.isNotEmpty()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            firstBlocks.forEach { (kind, label) ->
                OutlinedButton(onClick = { onBlockAdded(kind.createDefault()) }) { Text(stringResource(label)) }
            }
        }
    }
}

/**
 * The kinds of Blocks an Event of [type] most likely starts with, and what adding each is called.
 */
private fun firstBlocksOf(type: EventType): List<Pair<BlockKind, StringResource>> = when (type) {
    EventType.CONVERSATION -> listOf(BlockKind.SAY to Res.string.action_add_line, BlockKind.CHOICE to Res.string.action_add_choice)
    EventType.BEAT -> listOf(BlockKind.WAIT_UNTIL to Res.string.block_wait_until, BlockKind.WAIT_FOR_EVENT to Res.string.block_wait_for_event)
    else -> emptyList()
}

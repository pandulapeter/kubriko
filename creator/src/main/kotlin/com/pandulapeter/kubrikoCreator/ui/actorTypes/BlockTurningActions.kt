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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_put_blocks_back
import kubriko.creator.generated.resources.action_put_blocks_back_everywhere
import kubriko.creator.generated.resources.action_put_blocks_back_places
import kubriko.creator.generated.resources.action_turn_into_block
import kubriko.creator.generated.resources.ic_custom_block
import kubriko.creator.generated.resources.ic_undo
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The Blocks a [TurnIntoBlockDialog] was opened on, the first of them [offset] before the one whose menu opened it.
 */
private class TurnedRun(private val offset: Int, private val blocks: List<BlockDefinition>) {

    /**
     * Where they are among [current], where the one whose menu it was is at [index] now, or null once they are no longer as they were.
     */
    fun rangeIn(current: List<BlockDefinition>, index: Int): IntRange? =
        (index - offset).let { it until it + blocks.size }.takeIf { it.first >= 0 && it.last <= current.lastIndex && current.slice(it) == blocks }
}

/**
 * What the menu of the one of [blocks] with [key] offers to do with custom Blocks: to turn the [run] of them it is for into one,
 * which is asked about in a dialog shown from here, and for a call of one, to put its Blocks back.
 *
 * @param index Which of [blocks] the menu is of, whose [scopes] are each one's own.
 * @param actions What changes [blocks], which [list] may not show yet as the menu opens.
 * @param isOpen Whether the menu is open, when it says how many places a change is made in.
 */
@Composable
internal fun blockTurningActions(
    blocks: List<BlockDefinition>,
    scopes: List<BlockScope>,
    index: Int,
    run: IntRange,
    key: Long,
    actions: BlockRangeActions,
    isOpen: Boolean,
    list: BlockListState,
): List<ContextAction> {
    val turning = LocalBlockTurning.current ?: return emptyList()
    val scope = scopes[index]
    var turned by remember(key) { mutableStateOf<TurnedRun?>(null) }
    turned?.let { opened ->
        val range = opened.rangeIn(blocks, index)
        LaunchedEffect(range == null) { if (range == null) turned = null }
        if (range != null) {
            TurnIntoBlockDialog(
                blocks = blocks.slice(range),
                scopes = scopes.slice(range),
                owners = turning.ownersFor(scope.typeName),
                previewOf = { turning.preview(actions.turning(range, it.name, it.owner, it.parameters, it.replacesElsewhere)) },
                onTurn = { actions.turnIntoBlock(actions.turning(range, it.name, it.owner, it.parameters, it.replacesElsewhere)) },
                onDismiss = { turned = null },
            )
        }
    }
    val isCall = run.first == run.last && (blocks[index] as? BlockDefinition.CallBlock)?.let { it.block.isNotEmpty() && scope.customBlockOf(it.block, it.manager)?.word == null } == true
    val places = if (isCall && isOpen) remember(turning, actions, blocks, index) { turning.placesOf(actions.puttingBack(index, everywhere = true)) } else 0
    return listOfNotNull(
        if (blocks.canBeCopied(run) && turning.ownersFor(scope.typeName).isNotEmpty()) {
            ContextAction(stringResource(Res.string.action_turn_into_block), Res.drawable.ic_custom_block, isSeparated = true) { turned = TurnedRun(index - run.first, blocks.slice(run)) }
        } else {
            null
        },
        if (isCall) ContextAction(stringResource(Res.string.action_put_blocks_back), Res.drawable.ic_undo) { list.putBlocksBack(key, everywhere = false) } else null,
        if (isCall) {
            ContextAction(
                label = if (places > 0) pluralStringResource(Res.plurals.action_put_blocks_back_places, places, places) else stringResource(Res.string.action_put_blocks_back_everywhere),
                icon = Res.drawable.ic_undo,
            ) { list.putBlocksBack(key, everywhere = true) }
        } else {
            null
        },
    )
}

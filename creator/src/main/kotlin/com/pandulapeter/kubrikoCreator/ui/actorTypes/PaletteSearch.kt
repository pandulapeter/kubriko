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

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.ui.components.CompactTextField
import com.pandulapeter.kubrikoCreator.ui.components.clearedByEscape
import com.pandulapeter.kubrikoCreator.ui.components.matchingOptions
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_palette_search
import org.jetbrains.compose.resources.stringResource

/**
 * A Block the palette offers, and the [tab] it is found in.
 *
 * @param isTyped Whether it has what was typed in the search in its fields, so that it reads as its whole sentence.
 */
internal data class PaletteBlock(
    val block: BlockDefinition,
    val tab: PaletteTab,
    val isTyped: Boolean = false,
) {
    /**
     * Whether [other] is this Block with other values in its fields.
     */
    fun isLike(other: BlockDefinition): Boolean = BlockKind.of(block) == BlockKind.of(other) &&
        (block !is BlockDefinition.CallBlock || (other is BlockDefinition.CallBlock && block.block == other.block && block.manager == other.manager))
}

/**
 * Every Block of [tabs], each once: a custom Block, which the Custom Blocks tab lists wherever it is, is named by the
 * category it is in.
 */
internal fun blocksOfEveryTab(tabs: List<PaletteTab>, entriesOf: (PaletteTab) -> List<BlockDefinition>): List<PaletteBlock> = tabs
    .sortedBy { it == PaletteTab.BuiltIn(BlockCategory.CUSTOM) }
    .flatMap { tab -> entriesOf(tab).map { PaletteBlock(it, tab) } }
    .distinctBy { it.block }

/**
 * Those of [blocks] whose title, as the palette shows it, or whose custom Block's own name matches [query], the closest
 * first.
 */
@Composable
internal fun matchingBlocks(query: String, blocks: List<PaletteBlock>, customBlocks: List<CallableCustomBlock>): List<PaletteBlock> {
    val titles = blocks.associateWith { paletteTitleOf(it.block, customBlocks).text }
    return remember(query, titles) {
        matchingOptions(
            query = query.trim(),
            options = blocks,
            titleOf = titles::getValue,
            alsoMatching = { (it.block as? BlockDefinition.CallBlock)?.block },
        )
    }
}

/**
 * Each of [typed] that is one of [blocks] with values of its own, the nearest [MAXIMUM_TYPED] of them.
 */
internal fun typedAmong(typed: List<BlockDefinition>, blocks: List<PaletteBlock>) = typed.asSequence()
    .mapNotNull { block -> blocks.firstOrNull { it.isLike(block) }?.copy(block = block, isTyped = true) }
    .take(MAXIMUM_TYPED)
    .toList()

private const val MAXIMUM_TYPED = 12

/**
 * The field that searches the Blocks of every category at once.
 */
@Composable
internal fun PaletteSearchField(query: String, onQueryChange: (String) -> Unit) = CompactTextField(
    modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 6.dp).clearedByEscape(query) { onQueryChange("") },
    value = query,
    onValueChange = onQueryChange,
    placeholder = stringResource(Res.string.block_palette_search),
    isClearable = true,
)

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
import androidx.compose.runtime.remember
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.context.TypeNotation
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlock
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocks
import com.pandulapeter.kubrikoCreator.ui.text
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.my_block_category
import kubriko.creator.generated.resources.my_block_icon
import kubriko.creator.generated.resources.my_block_local
import kubriko.creator.generated.resources.my_block_name
import kubriko.creator.generated.resources.my_block_parameter
import kubriko.creator.generated.resources.my_block_result
import kubriko.creator.generated.resources.my_block_sentence
import org.jetbrains.compose.resources.stringResource

/**
 * Everything [block] is as text, a line for each thing that can differ and one for each of its Blocks, which read as sentences that name
 * those of [library] they call.
 */
@Composable
internal fun myBlockText(block: MyBlock, library: MyBlocks): String {
    val definition = block.definition
    val scope = remember(block, library) { library.with(listOf(block)).scope.forEvent(definition) }
    val writer = rememberSentenceWriter(scope)
    val lines = buildList {
        add(stringResource(Res.string.my_block_name, block.name))
        definition.description?.let(::add)
        definition.sentence?.let { add(stringResource(Res.string.my_block_sentence, it)) }
        definition.category?.let { add(stringResource(Res.string.my_block_category, it)) }
        definition.icon?.let { add(stringResource(Res.string.my_block_icon, stringResource(it.title))) }
        definition.parameters.forEach { add(stringResource(Res.string.my_block_parameter, TypeNotation.of(it))) }
        definition.result?.let { add(stringResource(Res.string.my_block_result, stringResource(it.kind.title))) }
        definition.locals.forEach { add(stringResource(Res.string.my_block_local, TypeNotation.of(it))) }
        val nesting = BlockNesting.of(definition.blocks).first
        definition.blocks.forEachIndexed { index, block -> add(INDENT.repeat(nesting[index].depth) + writer.sentenceOf(block).text()) }
    }
    return lines.joinToString("\n")
}

private const val INDENT = "    "

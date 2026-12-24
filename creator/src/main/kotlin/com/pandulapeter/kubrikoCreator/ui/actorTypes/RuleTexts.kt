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
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.ListedRule
import com.pandulapeter.kubrikoCreator.actors.RuleSection
import com.pandulapeter.kubrikoCreator.actors.sentences.SentenceWriter
import com.pandulapeter.kubrikoCreator.ui.text
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.rule_always
import kubriko.creator.generated.resources.rule_unless
import kubriko.creator.generated.resources.rules_of_parent
import org.jetbrains.compose.resources.stringResource

/**
 * What the rule does, its Event's Blocks being [blocks]: the state it switches to, or the rules of [parent] it stands for.
 */
@Composable
internal fun ListedRule.titleIn(blocks: List<BlockDefinition>, parent: String?, sentences: SentenceWriter): String = when (val block = blocks[blockIndex]) {
    is BlockDefinition.SwitchState -> sentences.sentenceOf(block).text()
    else -> stringResource(Res.string.rules_of_parent, parent.orEmpty())
}

/**
 * When the rule is reached, its Event's Blocks being [blocks]: each section it is in, outermost first.
 */
@Composable
internal fun ListedRule.conditionsIn(blocks: List<BlockDefinition>, sentences: SentenceWriter): String =
    if (sections.isEmpty()) stringResource(Res.string.rule_always) else sections.map { it.textIn(blocks, sentences) }.joinToString(", ")

@Composable
private fun RuleSection.textIn(blocks: List<BlockDefinition>, sentences: SentenceWriter): String {
    val opener = blocks[index]
    return if (isOtherwise && opener is BlockDefinition.If) stringResource(Res.string.rule_unless, sentences.sentenceOf(opener.condition).text()) else sentences.sentenceOf(opener).text()
}

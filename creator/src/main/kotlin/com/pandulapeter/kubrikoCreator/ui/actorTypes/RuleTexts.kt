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
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.ListedRule
import com.pandulapeter.kubrikoCreator.actors.RuleSection
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import com.pandulapeter.kubrikoCreator.actors.fixedKey
import com.pandulapeter.kubrikoCreator.actors.phrase
import com.pandulapeter.kubrikoCreator.actors.sentence
import com.pandulapeter.kubrikoCreator.ui.text
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.rule_always
import kubriko.creator.generated.resources.rule_if
import kubriko.creator.generated.resources.rule_nothing_chosen
import kubriko.creator.generated.resources.rule_repeated
import kubriko.creator.generated.resources.rule_switch
import kubriko.creator.generated.resources.rule_switch_kept
import kubriko.creator.generated.resources.rule_unless
import kubriko.creator.generated.resources.rule_with_actors
import kubriko.creator.generated.resources.rule_with_named_actors
import kubriko.creator.generated.resources.rules_of_parent
import kubriko.creator.generated.resources.state_choose
import kubriko.creator.generated.resources.with_actors_name
import org.jetbrains.compose.resources.stringResource

/**
 * What the rule does, its Event's Blocks being [blocks]: the state it switches to, or the rules of [parent] it stands for.
 */
@Composable
internal fun ListedRule.titleIn(blocks: List<BlockDefinition>, parent: String?): String = when (val block = blocks[blockIndex]) {
    is BlockDefinition.SwitchState -> {
        val state = block.state.ifEmpty { stringResource(Res.string.state_choose) }
        if (block.minimumSeconds != null) stringResource(Res.string.rule_switch_kept, state) else stringResource(Res.string.rule_switch, state)
    }
    else -> stringResource(Res.string.rules_of_parent, parent.orEmpty())
}

/**
 * When the rule is reached, its Event's Blocks being [blocks]: each section it is in, outermost first.
 */
@Composable
internal fun ListedRule.conditionsIn(blocks: List<BlockDefinition>): String =
    if (sections.isEmpty()) stringResource(Res.string.rule_always) else sections.map { it.textIn(blocks) }.joinToString(", ")

@Composable
private fun RuleSection.textIn(blocks: List<BlockDefinition>): String = when (val opener = blocks[index]) {
    is BlockDefinition.If -> {
        val keyNames = opener.condition.keys().associateWith { it.text() }
        stringResource(if (isOtherwise) Res.string.rule_unless else Res.string.rule_if, opener.condition.sentence(keyNames::getValue).text())
    }
    is BlockDefinition.WithActors -> opener.ruleText()
    else -> stringResource(Res.string.rule_repeated)
}

@Composable
private fun BlockDefinition.WithActors.ruleText(): String {
    val nothing = stringResource(Res.string.rule_nothing_chosen)
    val actors = stringResource(which.title)
    val type = actorType.ifEmpty { nothing }
    if (which != WhichActors.NAMED) return stringResource(Res.string.rule_with_actors, actors, type)
    val named = name?.takeIf { it != TextValue.Fixed("") }?.phrase()?.text() ?: nothing
    return stringResource(Res.string.rule_with_named_actors, actors, type, stringResource(Res.string.with_actors_name), named)
}

/**
 * The keys a condition checks, those of the ones it combines too.
 */
private fun ConditionDefinition.keys(): List<KeyChoice> = when (this) {
    is ConditionDefinition.KeyHeld -> listOfNotNull(key.fixedKey)
    is ConditionDefinition.Combined -> conditions.flatMap { it.keys() }
    else -> emptyList()
}

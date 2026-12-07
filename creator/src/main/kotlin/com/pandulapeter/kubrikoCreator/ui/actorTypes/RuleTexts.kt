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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionKind
import com.pandulapeter.kubrikoCreator.actors.ListedRule
import com.pandulapeter.kubrikoCreator.actors.RuleSection
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.condition_state_of_other
import kubriko.creator.generated.resources.rule_always
import kubriko.creator.generated.resources.rule_if
import kubriko.creator.generated.resources.rule_if_subject
import kubriko.creator.generated.resources.rule_repeated
import kubriko.creator.generated.resources.rule_switch
import kubriko.creator.generated.resources.rule_switch_kept
import kubriko.creator.generated.resources.rule_unless
import kubriko.creator.generated.resources.rule_unless_subject
import kubriko.creator.generated.resources.rule_with_actors
import kubriko.creator.generated.resources.rules_of_parent
import kubriko.creator.generated.resources.state_choose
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
        val kind = stringResource(ConditionKind.of(opener.condition).title).replaceFirstChar(Char::lowercaseChar)
        when (val subject = opener.condition.subject()) {
            null -> stringResource(if (isOtherwise) Res.string.rule_unless else Res.string.rule_if, kind)
            else -> stringResource(if (isOtherwise) Res.string.rule_unless_subject else Res.string.rule_if_subject, kind, subject)
        }
    }
    is BlockDefinition.WithActors -> stringResource(Res.string.rule_with_actors, opener.actorType)
    else -> stringResource(Res.string.rule_repeated)
}

/**
 * The Property, Actor type, state, or custom Block a condition is about, as its card names it after its kind, a state of
 * the other Actor with its type.
 */
@Composable
private fun ConditionDefinition.subject(): String? = when (this) {
    is ConditionDefinition.Number -> property
    is ConditionDefinition.Text -> property
    is ConditionDefinition.Toggle -> property
    is ConditionDefinition.NumberList -> property
    is ConditionDefinition.TextList -> property
    is ConditionDefinition.ListCount -> property
    is ConditionDefinition.ActorCount -> actorType
    is ConditionDefinition.Distance -> (actorType as? ActorTypeValue.Fixed)?.name
    is ConditionDefinition.CanSee -> actorType
    is ConditionDefinition.InState -> state.ifEmpty { null }?.let { state -> actorType?.let { stringResource(Res.string.condition_state_of_other, state, it) } ?: state }
    is ConditionDefinition.Result -> block
    else -> null
}?.ifEmpty { null }

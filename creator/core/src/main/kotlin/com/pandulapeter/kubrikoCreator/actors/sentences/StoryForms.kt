/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.sentences

import com.pandulapeter.kubrikoCreator.actors.BeatCheck
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.StoryBlock
import com.pandulapeter.kubrikoCreator.actors.Storylines
import com.pandulapeter.kubrikoCreator.actors.TimeBlock

/**
 * Reads the Blocks and conditions about the project's storylines, for [BlockForms] and [ConditionForms]: what a beat goes on with
 * only among the beats of its own, and the conditions only in a project that has any, so that no other is offered them.
 */
internal class StoryForms(private val scope: BlockScope) {
    private val ownBeats = scope.managerTypes.firstOrNull { it.name == scope.typeName && scope.kind == BlockTypeKind.MANAGER }?.let(Storylines::beatNamesOf).orEmpty()
    private val beats = Storylines.beatNamesOf(scope.managerTypes)

    val blocks: SentenceRule<BlockDefinition> = anyOf(
        if (scope.customEvents.isEmpty()) anyOf() else form(BlockPhrase.WAIT_FOR_EVENT, nameOf(scope.customEvents.keys)) { TimeBlock.WaitForEvent(it) },
        if (ownBeats.isEmpty()) anyOf() else form(BlockPhrase.GO_TO_BEAT, nameOf(ownBeats)) { StoryBlock.GoToBeat(it) },
        if (ownBeats.isEmpty()) anyOf() else form(BlockPhrase.END_STORY) { StoryBlock.EndStory },
    )

    val conditions: SentenceRule<ConditionDefinition> = if (beats.isEmpty()) {
        anyOf()
    } else {
        anyOf(
            condition(ConditionPhrase.AT_BEAT, BeatCheck.AT, isSo = true),
            condition(ConditionPhrase.NOT_AT_BEAT, BeatCheck.AT, isSo = false),
            condition(ConditionPhrase.BEAT_REACHED, BeatCheck.REACHED, isSo = true),
            condition(ConditionPhrase.BEAT_NOT_REACHED, BeatCheck.REACHED, isSo = false),
            condition(ConditionPhrase.BEAT_FINISHED, BeatCheck.FINISHED, isSo = true),
            condition(ConditionPhrase.BEAT_NOT_FINISHED, BeatCheck.FINISHED, isSo = false),
        )
    }

    private fun condition(phrase: ConditionPhrase, check: BeatCheck, isSo: Boolean): SentenceRule<ConditionDefinition> = form(phrase, nameOf(beats)) { ConditionDefinition.Beat(it, check, isSo) }

    private fun nameOf(names: Collection<String>) = NameRule(names.map { it to it } + (UNCHOSEN to "")) or names.singleOrNull().orEmpty()
}

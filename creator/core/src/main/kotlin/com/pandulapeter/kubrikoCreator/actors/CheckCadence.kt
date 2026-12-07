/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

/**
 * How often, in seconds, an if Block checks a condition using an expensive hand-written function ([KotlinWord.isExpensive])
 * until it says otherwise ([BlockDefinition.If.checkedEvery]).
 */
public val DEFAULT_CHECK_CADENCE: NumberValue = NumberValue.Fixed(0.25f)

/**
 * Whether [block] runs its Blocks only as its condition becomes true ([BlockDefinition.If.whenBecomesTrue]) where it is,
 * which keeps its answer as a cadence does, so it works where one could be.
 */
public fun BlockScope.watchesForChange(block: BlockDefinition.If): Boolean = block.whenBecomesTrue && keepsAnswers

/**
 * Why an if Block running as its condition becomes true can't be where this scope is, or null if it can.
 */
public val BlockScope.becomesTrueProblem: PlacementProblem? get() = PlacementProblem.BECOMES_TRUE_WHERE_NOTHING_IS_WATCHED.takeUnless { keepsAnswers }

/**
 * Whether an if Block here runs once each time its Event does, every frame, so an answer it keeps is the last frame's.
 */
private val BlockScope.keepsAnswers get() = eventType == EventType.EVERY_FRAME && !isRepeated

/**
 * The seconds between the checks of [block]'s condition, whose answer holds in between, 0 for every frame; null where it is
 * checked each time the Block runs. Only an Event that runs every frame has a cadence, and only where its Blocks run once
 * each time, since one answer holds for all of them.
 */
public fun BlockScope.checkCadenceOf(block: BlockDefinition.If): NumberValue? = when {
    !keepsAnswers -> null
    block.checkedEvery != null -> block.checkedEvery
    block.customBlockCalls.any { customBlockCalledBy(it)?.word?.isExpensive == true } -> DEFAULT_CHECK_CADENCE
    else -> null
}

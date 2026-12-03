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
 * The seconds between the checks of [block]'s condition, whose answer holds in between, 0 for every frame; null where it is
 * checked each time the Block runs. Only an Event that runs every frame has a cadence, and only where its Blocks run once
 * each time, since one answer holds for all of them.
 */
public fun BlockScope.checkCadenceOf(block: BlockDefinition.If): NumberValue? = when {
    eventType != EventType.EVERY_FRAME || isRepeated -> null
    block.checkedEvery != null -> block.checkedEvery
    block.customBlockCalls.any { customBlockCalledBy(it)?.word?.isExpensive == true } -> DEFAULT_CHECK_CADENCE
    else -> null
}

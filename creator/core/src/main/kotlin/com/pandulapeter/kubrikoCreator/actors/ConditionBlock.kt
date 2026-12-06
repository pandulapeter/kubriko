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

import kotlinx.serialization.Serializable

/**
 * A Block that checks a condition, so whatever reads, renames, or drops what a condition names reaches every such Block
 * through this rather than through one kind of Block.
 */
@Serializable
public sealed interface ConditionBlock : BlockDefinition {
    public val condition: ConditionDefinition
}

/**
 * [this] Block checking [condition] instead.
 */
public fun ConditionBlock.withCondition(condition: ConditionDefinition): ConditionBlock = when (this) {
    is BlockDefinition.If -> copy(condition = condition)
    is TimeBlock.WaitUntil -> copy(condition = condition)
}

/**
 * The condition [this] Block checks, if it checks one.
 */
public val BlockDefinition.checkedCondition: ConditionDefinition?
    get() = (this as? ConditionBlock)?.condition

/**
 * The indices of [blocks] that go when the Block at [index] goes with what it checks: its section, if it opens one,
 * otherwise itself alone.
 */
public fun extentOf(blocks: List<BlockDefinition>, index: Int): IntRange =
    if (blocks[index].opensSection) BlockNesting.sectionOf(blocks, index) else index..index

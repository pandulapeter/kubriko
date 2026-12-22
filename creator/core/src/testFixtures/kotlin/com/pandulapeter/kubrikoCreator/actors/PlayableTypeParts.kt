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
 * A number Property of each of [names], starting at 0.
 */
internal fun numbers(vararg names: String): List<PropertyDefinition> = names.map { PropertyDefinition.Number(it) }

/**
 * The Blocks of an every-frame Event running [blocks] once the `order` Property is [number], which they then clear: how a
 * test makes a type of [PlayableTypes] run a Block.
 */
internal fun order(number: Int, vararg blocks: BlockDefinition): List<BlockDefinition> = listOf(
    BlockDefinition.If(ConditionDefinition.Number("order", Comparison.EQUAL, NumberValue.Fixed(number.toFloat()))),
    *blocks,
    BlockDefinition.SetNumber("order"),
    BlockDefinition.End,
)

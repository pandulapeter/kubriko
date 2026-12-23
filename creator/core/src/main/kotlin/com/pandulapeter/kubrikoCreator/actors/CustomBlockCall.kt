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
 * A call of a custom Block: which one it calls (one the type has or inherits, or [manager]'s) and what it gives its
 * parameters.
 */
public data class CustomBlockCall(
    val block: String,
    val manager: String?,
    val arguments: List<BlockArgument>,
)

/**
 * What calls a custom Block: a callBlock Block, which runs it, or a value or a condition working out its result.
 */
public interface CallsCustomBlock {
    public val block: String
    public val manager: String?
    public val arguments: List<BlockArgument>

    /**
     * What it reads of the custom Block: its result of this kind, or null for a callBlock Block, which only runs it.
     */
    public val readsResult: CustomBlockResult? get() = null
}

/**
 * The call [this] makes.
 */
public val CallsCustomBlock.call: CustomBlockCall get() = CustomBlockCall(block, manager, arguments)

/**
 * [this] Block making [call] instead.
 */
public fun BlockDefinition.CallBlock.withCall(call: CustomBlockCall): BlockDefinition.CallBlock = BlockDefinition.CallBlock(call.block, call.manager, call.arguments)

/**
 * Every call [this] Block makes, its own and those of the values and conditions it takes, however deep, in order.
 */
public val BlockDefinition.customBlockCalls: List<CallsCustomBlock>
    get() = buildList {
        (this@customBlockCalls as? BlockDefinition.CallBlock)?.let(::add)
        withValues(CallCollector(this))
    }

/**
 * Every call [this] condition makes, those of the conditions it combines and the values it takes too.
 */
public val ConditionDefinition.customBlockCalls: List<CallsCustomBlock>
    get() = buildList { withValues(CallCollector(this)) }

/**
 * [this] Block with every call it makes ([customBlockCalls]) replaced by what [change] makes of it, given what the call
 * reads of the custom Block.
 */
public fun BlockDefinition.withCustomBlockCalls(change: (CustomBlockCall, CustomBlockResult?) -> CustomBlockCall): BlockDefinition {
    val transform = object : ValueTransform {
        override fun call(call: CustomBlockCall, result: CustomBlockResult?) = change(call, result)
    }
    val changed = withValues(transform)
    return if (changed is BlockDefinition.CallBlock) changed.withCall(change(changed.call, null)) else changed
}

/**
 * Collects every call the values reach into [calls].
 */
private class CallCollector(private val calls: MutableList<CallsCustomBlock>) : ValueTransform {
    override fun number(value: NumberValue, role: NumberRole) = value.also { if (it is NumberValue.Result) calls += it }

    override fun text(value: TextValue) = value.also { if (it is TextValue.Result) calls += it }

    override fun condition(condition: ConditionDefinition) = condition.also { if (it is ConditionDefinition.Result) calls += it }
}

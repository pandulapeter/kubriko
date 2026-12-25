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
 * What comes of putting the Blocks of a custom Block where one of its calls is ([withBlocksOfCall]).
 */
public sealed interface CallInlining {

    /**
     * The Event with them there.
     *
     * @param range Where they are now, which is empty for a custom Block without Blocks.
     */
    public data class Done(val event: EventDefinition, val range: IntRange) : CallInlining

    public data class Refused(val problem: Problem) : CallInlining

    public sealed interface Problem {

        /**
         * They work out a result, run the parent's Blocks, or return in Kotlin, which means something else in another Event, or
         * there are none, since it is written in Kotlin.
         */
        public data object OnlyInCustomBlock : Problem

        /**
         * They need the parameter [name] to be a value of its own, which a local value of its kind can't be.
         */
        public data class Parameter(val name: String) : Problem

        /**
         * They switch states, which the Event, one deciding the state, would take for rules.
         */
        public data object Decides : Problem
    }
}

/**
 * [this] Event with the call at [index] replaced by the Blocks of [customBlock], the custom Block it calls, which read what the call
 * gives the parameters: a fixed value or a value of the Event's own itself, or else a local value set to it first, as it is worked
 * out once for each call. [scope] is the type's, and no local value gets one of the names of [taken], the type's Properties.
 */
public fun EventDefinition.withBlocksOfCall(index: Int, customBlock: EventDefinition, scope: BlockScope, taken: Collection<String>): CallInlining {
    val call = blocks[index] as BlockDefinition.CallBlock
    if (customBlock.kotlinBody || customBlock.blocks.any(::meansSomethingElseOutside)) return CallInlining.Refused(CallInlining.Problem.OnlyInCustomBlock)
    if (type == EventType.DECIDE_STATE && customBlock.blocks.any { it is BlockDefinition.SwitchState }) return CallInlining.Refused(CallInlining.Problem.Decides)
    val nesting = BlockNesting.of(customBlock.blocks).first
    val inlined = InlinedBlocks(customBlock.withBlocksKept(isKept = { nesting[it].role != BlockNesting.Role.STRAY }), scope.ownValuesOf(this), taken, scope.kind)
    customBlock.parameters.forEach { parameter ->
        val argument = call.arguments.firstOrNull { it.parameter == parameter.name } ?: BlockArgument.defaultOf(parameter)
        if (argument == null || !inlined.give(parameter, argument)) return CallInlining.Refused(CallInlining.Problem.Parameter(parameter.name))
    }
    val isStartedAgain = isRepeatedAround(blocks, index)
    customBlock.locals.forEach { inlined.keep(it, isStartedAgain) }
    val added = inlined.result
    val changed = withBlocks(blocks.take(index) + added + blocks.drop(index + 1)) { places -> places.take(index) + added.map { Place() } + places.drop(index + 1) }
    val range = index until index + added.size
    return CallInlining.Done(changed.copy(locals = locals + inlined.locals).checkingEachTime(range, scope), range)
}

/**
 * [this] Event with the conditions of its Blocks at [range] checked each time they run, as a custom Block's are.
 */
private fun EventDefinition.checkingEachTime(range: IntRange, scope: BlockScope): EventDefinition {
    val scopes = scope.forEvent(this).scopesOf(blocks)
    return withBlocksKept(isKept = { true }) { index, block ->
        if (index !in range || block !is BlockDefinition.If || scopes[index].checkCadenceOf(block) == null) return@withBlocksKept block
        block.copy(checkedEvery = null).let { if (scopes[index].checkCadenceOf(it) == null) it else it.copy(checkedEvery = NumberValue.Fixed(0f)) }
    }
}

private fun meansSomethingElseOutside(block: BlockDefinition) = block is BlockDefinition.ResultNumber || block is BlockDefinition.ResultText || block is BlockDefinition.ResultToggle ||
    block == BlockDefinition.RunParentEvent || block.returnsInKotlin

/**
 * The Blocks of [customBlock] on their way into another Event, whose own values are [ownValues].
 */
private class InlinedBlocks(customBlock: EventDefinition, private val ownValues: List<PropertyDefinition>, taken: Collection<String>, private val kind: BlockTypeKind) {
    private var body = (customBlock.parameters + customBlock.locals).fold(customBlock) { event, value -> event.withOwnValueRenamed(value.name, passing(value.name)) }
    private val setup = mutableListOf<BlockDefinition>()
    private val takenNames = (taken + ownValues.map { it.name }).toMutableList()
    val locals = mutableListOf<PropertyDefinition>()
    val result: List<BlockDefinition> get() = setup + body.blocks + List(BlockNesting.of(body.blocks).second) { BlockDefinition.End }

    /**
     * Has the Blocks read [argument] where they read [parameter], returning whether they can.
     */
    fun give(parameter: PropertyDefinition, argument: BlockArgument): Boolean {
        val name = passing(parameter.name)
        val canBeLocal = PropertyKind.of(parameter) in LocalValues.KINDS
        if (!body.usesOwnValue(name)) {
            // What the argument calls still has to run.
            if (!argument.callsCustomBlock) return true
            return canBeLocal.also { if (it) settingTo(keepAs(parameter), argument)?.let(setup::add) }
        }
        val isChanged = body.changesOwnValue(name)
        val read = argument.property?.takeIf { it.manager == null }?.name
        val fixed = argument.withParameter(name).asFixedParameter()
        when {
            read != null && !isChanged && ownValues.any { it.name == read } -> body = body.withOwnValueRenamed(name, read)
            fixed != null && !isChanged && !isOwnValueCheckedOrNamedInKotlin(body, name) && !isShownInText(name) -> body = body.withOwnValueRemoved(fixed)
            canBeLocal -> settingTo(keepAs(parameter), argument)?.let(setup::add)
            else -> return false
        }
        return true
    }

    private fun isShownInText(name: String) = body.blocks.any { block -> block is TemplateBlock && PropertyPlaceholders.find(block.template).any { it.manager == null && it.name == name } }

    /**
     * Has the Event hold the custom Block's own [local] value, set to what it starts as first if it [isStartedAgain].
     */
    fun keep(local: PropertyDefinition, isStartedAgain: Boolean) {
        val name = keepAs(local)
        if (isStartedAgain) BlockArgument.defaultOf(local)?.let { settingTo(name, it) }?.let(setup::add)
    }

    private fun keepAs(value: PropertyDefinition): String {
        val name = PropertyNaming.freeName(value.name, takenNames, kind)
        takenNames += name
        locals += value.withName(name)
        body = body.withOwnValueRenamed(passing(value.name), name)
        return name
    }

    private fun settingTo(name: String, argument: BlockArgument): BlockDefinition? = when (argument) {
        is BlockArgument.Number -> BlockDefinition.SetNumber(name, argument.value)
        is BlockArgument.Text -> BlockDefinition.SetText(name, argument.value)
        is BlockArgument.Toggle -> BlockDefinition.SetToggle(name, argument.value)
        else -> null
    }

    private companion object {
        /**
         * What the custom Block's own value [name] is called until it has its name in the Event, where no value is called that.
         */
        fun passing(name: String) = "${name}BeingPutBack"
    }
}

private val BlockArgument.callsCustomBlock: Boolean get() = BlockDefinition.CallBlock(block = "", arguments = listOf(this)).customBlockCalls.size > 1

/**
 * The Property [this] argument gives as it is, if it does.
 */
private val BlockArgument.property: PropertyReference?
    get() = when (this) {
        is BlockArgument.Number -> (value as? NumberValue.Property)?.propertyReference
        is BlockArgument.Text -> (value as? TextValue.Property)?.propertyReference
        is BlockArgument.Toggle -> value.propertyReference
        is BlockArgument.Color -> value.propertyReference
        is BlockArgument.ActorType -> value.propertyReference
        is BlockArgument.Sound -> value.propertyReference
        is BlockArgument.Music -> value.propertyReference
        is BlockArgument.Scene -> value.propertyReference
        is BlockArgument.Key -> value.propertyReference
        is BlockArgument.Actor, is BlockArgument.Place -> null
    }

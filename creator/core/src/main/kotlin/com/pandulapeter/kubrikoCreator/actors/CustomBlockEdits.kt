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
 * Which calls of a type reach a custom Block: those naming no Manager type, for one the type has or inherits, or those
 * naming [manager] (from the Manager type itself, also those naming none).
 */
public data class CustomBlockCallers(
    val name: String,
    val manager: String?,
) {
    /**
     * Whether [call], made in a type called [typeName], calls this custom Block.
     */
    public fun isCalledBy(typeName: String, call: CustomBlockCall): Boolean = isCalledBy(typeName, call.block, call.manager)

    /**
     * Whether [called], a custom Block named in a type called [typeName], is this one.
     */
    internal fun isCalledBy(typeName: String, called: NameUse): Boolean = isCalledBy(typeName, called.name, called.owner)

    private fun isCalledBy(typeName: String, block: String, calledManager: String?) = block == name && (calledManager == manager || (manager == typeName && calledManager == null))

    /**
     * Whether [block] in a type called [typeName] makes a call of this custom Block, itself or in a value it takes.
     */
    public fun isCalledBy(typeName: String, block: BlockDefinition): Boolean = block.customBlockCalls.any { isCalledBy(typeName, it.call) }

    /**
     * The receiver Kotlin in a type called [typeName] calls the custom Block's function on: none (or `this`) for its own,
     * or the Manager type's field.
     */
    internal fun receiverIn(typeName: String) = if (manager == null || manager == typeName) null else BlockScope.managerFieldOf(manager)
}

/**
 * [this] type with its custom Blocks called [oldName] called [newName].
 */
public fun BlockTypeDefinition.withCustomBlockDeclarationRenamed(oldName: String, newName: String): BlockTypeDefinition =
    withNames(renaming(NamedKind.CUSTOM_BLOCK, oldName, newName) { it.role == NameRole.DECLARES })

/**
 * [this] type with the calls of [callers] (in Blocks, conditions, and the values they take) calling [newName] instead, its
 * Kotlin calling the function too (only where it calls it, so a local of the same name keeps its name).
 */
public fun BlockTypeDefinition.withCustomBlockCallsRenamed(callers: CustomBlockCallers, newName: String): BlockTypeDefinition =
    withNames(renaming(NamedKind.CUSTOM_BLOCK, callers.name, newName) { it.role != NameRole.DECLARES && callers.isCalledBy(name, it) })
        .withKotlinCode { KotlinIdentifiers.withRenamed(it, callers.name, newName, callers.receiverIn(name), isCallOnly = true) }

/**
 * [this] type with the parameter [oldName] of its custom Blocks called [customBlock] called [newName], their Blocks (and
 * Kotlin) reading and changing it following.
 */
public fun BlockTypeDefinition.withParameterRenamed(customBlock: String, oldName: String, newName: String): BlockTypeDefinition = withCustomBlockEvents(customBlock) { event ->
    event.copy(
        parameters = event.parameters.map { if (it.name == oldName) it.withName(newName) else it },
        sentence = event.sentence?.let { CustomBlockSentence.withParameterRenamed(it, oldName, newName) },
    ).withOwnValueRenamed(oldName, newName)
}

/**
 * [this] type with the calls of [callers] giving the parameter [newName] what they gave [oldName].
 */
public fun BlockTypeDefinition.withArgumentsRenamed(callers: CustomBlockCallers, oldName: String, newName: String): BlockTypeDefinition =
    withNames(renaming(NamedKind.PARAMETER, oldName, newName) { use -> use.of?.let { it.kind == NamedKind.CUSTOM_BLOCK && callers.isCalledBy(name, it) } == true })

/**
 * [this] type with the parameter [parameter] of its custom Blocks called [customBlock] replaced by [replacement] (of its
 * kind, at its place): its starting value changed.
 */
public fun BlockTypeDefinition.withParameterReplaced(customBlock: String, parameter: String, replacement: PropertyDefinition): BlockTypeDefinition =
    withCustomBlockEvents(customBlock) { event -> event.copy(parameters = event.parameters.map { if (it.name == parameter) replacement else it }) }

/**
 * [this] type with [parameter] added to its custom Blocks called [customBlock] at [index] (the end, when out of range).
 */
public fun BlockTypeDefinition.withParameterInserted(customBlock: String, index: Int, parameter: PropertyDefinition): BlockTypeDefinition =
    withCustomBlockEvents(customBlock) { event -> event.copy(parameters = event.parameters.toMutableList().apply { add(index.coerceIn(0, size), parameter) }) }

/**
 * [this] type without the parameter [parameter] of its custom Blocks called [customBlock]: their Blocks reading it read
 * its starting value instead, show it as text in a Log Block, and those setting it are gone. A condition checking it and
 * Kotlin naming it aren't changed, which the command removing it refuses. Its sentence names it as a word.
 */
public fun BlockTypeDefinition.withParameterRemoved(customBlock: String, parameter: String): BlockTypeDefinition = withCustomBlockEvents(customBlock) { event ->
    val removed = event.parameters.firstOrNull { it.name == parameter } ?: return@withCustomBlockEvents event
    event.copy(
        parameters = event.parameters - removed,
        sentence = event.sentence?.let { CustomBlockSentence.withParameterAsText(it, parameter) },
    ).withOwnValueRemoved(removed)
}

/**
 * [this] type without the arguments the calls of [callers] give the parameter [parameter].
 */
public fun BlockTypeDefinition.withArgumentsRemoved(callers: CustomBlockCallers, parameter: String): BlockTypeDefinition = withBlocks { block ->
    block.withCustomBlockCalls { call, _ -> if (callers.isCalledBy(name, call)) call.copy(arguments = call.arguments.filter { it.parameter != parameter }) else call }
}

/**
 * [this] type's custom Blocks called [customBlock] changed by [change]: what they say about themselves, never their name
 * or parameters, which every call follows.
 */
public fun BlockTypeDefinition.withCustomBlockDetails(customBlock: String, change: (EventDefinition) -> EventDefinition): BlockTypeDefinition =
    withCustomBlockEvents(customBlock, change)

private fun BlockTypeDefinition.withCustomBlockEvents(customBlock: String, change: (EventDefinition) -> EventDefinition) = withEvents(
    events.map { if (it.type.isCustomBlock && it.name == customBlock) change(it) else it },
)

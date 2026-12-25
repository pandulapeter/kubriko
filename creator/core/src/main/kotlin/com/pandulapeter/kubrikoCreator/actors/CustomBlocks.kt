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
 * A custom Block a call can reach: what it is called, what it takes, and what it does in one line.
 *
 * @param owner The type that declares it: for an Actor type's inherited one, the nearest ancestor that does.
 * @param replacesInherited Whether an ancestor of [owner] declares one of its name too, which [owner]'s replaces.
 * @param word The hand-written function it is, rather than a custom Block; [owner] is then its file.
 * @param otherActorType The Actor type the other Actor where it is called has to be of, or null if it needs none.
 */
public data class CustomBlockSignature(
    val owner: String,
    val name: String,
    val parameters: List<PropertyDefinition>,
    val description: String?,
    val replacesInherited: Boolean = false,
    val sentence: String? = null,
    val category: String? = null,
    val icon: CustomBlockIcon? = null,
    val result: CustomBlockResult? = null,
    val kotlinBody: Boolean = false,
    val word: KotlinWord? = null,
    val otherActorType: String? = null,
) {
    /**
     * The palette category it is in, or null for one of the project's own, named by [category].
     */
    val paletteCategory: PaletteCategory? get() = if (category == null) PaletteCategory.CUSTOM else PaletteCategory.of(category)
}

/**
 * The custom Blocks [this] type declares itself, in order, without an unnamed one a file edited by hand may hold.
 */
public val BlockTypeDefinition.customBlocks: List<EventDefinition>
    get() = events.filter { it.type.isCustomBlock && it.name != null }

/**
 * The custom Blocks the Blocks of [definition] call without naming a Manager type: a Manager type's own, or an Actor
 * type's own and those it inherits ([ActorTypeFamily.eventsOf], so a child's replaces its parent's of the same name),
 * the first of each name only.
 */
public fun customBlocksCalledBy(definition: BlockTypeDefinition, family: ActorTypeFamily): List<CustomBlockSignature> {
    val events = if (definition is ActorTypeDefinition) family.eventsOf(definition.name) { if (it == definition.name) definition else family.definitionOf(it) } else definition.events
    val owners = if (definition is ActorTypeDefinition) listOf(definition.name) + family.ancestorsOf(definition.name) else listOf(definition.name)
    return events.filter { it.type.isCustomBlock }.mapNotNull { event -> event.name?.let { name -> name to event } }
        .distinctBy { it.first }
        .map { (name, event) ->
            val declarers = owners.filter { owner -> (if (owner == definition.name) definition else family.definitionOf(owner))?.customBlocks?.any { it.name == name } == true }
            signatureOf(declarers.firstOrNull() ?: definition.name, event, replacesInherited = declarers.size > 1)
        }
}

/**
 * The custom Blocks [definition] declares, as calls see them.
 */
public fun signaturesOf(definition: BlockTypeDefinition): List<CustomBlockSignature> =
    definition.customBlocks.distinctBy { it.name }.map { signatureOf(definition.name, it, replacesInherited = false) }

private fun signatureOf(owner: String, event: EventDefinition, replacesInherited: Boolean) = CustomBlockSignature(
    owner = owner,
    name = checkNotNull(event.name),
    parameters = event.parameters,
    description = event.description,
    replacesInherited = replacesInherited,
    sentence = event.sentence,
    category = event.category,
    icon = event.icon,
    result = event.result,
    kotlinBody = event.kotlinBody,
    otherActorType = event.trigger.otherActorType,
)

/**
 * Whether [parameters] take the same values as [other]: the same names, of the same kinds, in the same order, which every
 * custom Block of one name in a family has, since its generated function is declared once for all of them.
 */
public fun haveSameSignature(parameters: List<PropertyDefinition>, other: List<PropertyDefinition>): Boolean =
    parameters.size == other.size && parameters.indices.all { parameters[it].name == other[it].name && PropertyKind.of(parameters[it]) == PropertyKind.of(other[it]) }

/**
 * The type that owns the custom Block [name] that [typeName] calls as its own: a Manager type itself, or the topmost type
 * of an Actor type's ancestors (or itself) declaring it, whose children's replace it; for an Actor type none of which
 * does, the stand-in of the project custom Blocks when [types] hold one declaring it ([StandIn.addedTo]);
 * [typeName] otherwise. A hand-written function's is [KotlinWord.OWNER].
 */
public fun customBlockOwnerOf(typeName: String, name: String, types: List<BlockTypeDefinition>, family: ActorTypeFamily): String =
    customBlockOwnerOf(typeName, name, family) { wanted -> types.firstOrNull { it.name == wanted } }

/**
 * [customBlockOwnerOf], finding the types by their names through [typeNamed].
 */
internal fun customBlockOwnerOf(typeName: String, name: String, family: ActorTypeFamily, typeNamed: (String) -> BlockTypeDefinition?): String {
    if (KotlinWord.isNamedBy(name)) return KotlinWord.OWNER
    val definition = typeNamed(typeName) as? ActorTypeDefinition ?: return typeName
    return (family.ancestorsOf(definition.name).reversed() + definition.name)
        .firstOrNull { candidate -> (if (candidate == typeName) definition else family.definitionOf(candidate))?.customBlocks?.any { it.name == name } == true }
        ?: ProjectCustomBlocks.TYPE_NAME.takeIf { typeNamed(it)?.customBlocks?.any { block -> block.name == name } == true }
        ?: typeName
}

/**
 * The types declaring the custom Block [name] that [owner] owns ([customBlockOwnerOf]): [owner] and, for an Actor type,
 * its descendants replacing it, among [types].
 */
public fun customBlockDeclarersOf(owner: String, name: String, types: List<BlockTypeDefinition>, family: ActorTypeFamily): List<String> {
    val candidates = if (types.firstOrNull { it.name == owner } is ActorTypeDefinition) family.familyOf(owner) else listOf(owner)
    return candidates.filter { candidate -> types.firstOrNull { it.name == candidate }?.customBlocks?.any { it.name == name } == true }
}

/**
 * The types whose Blocks reach the custom Blocks [owner] owns without naming a Manager type: [owner] and, for
 * an Actor type, its descendants (which inherit it unless one of them replaced it, whose calls still reach the same
 * custom Block); for the stand-in of the project custom Blocks, every Actor type.
 */
public fun customBlockCallersOf(owner: String, types: List<BlockTypeDefinition>, family: ActorTypeFamily): List<String> = when {
    owner == ProjectCustomBlocks.TYPE_NAME -> types.filterIsInstance<ActorTypeDefinition>().map { it.name }
    types.firstOrNull { it.name == owner } is ActorTypeDefinition -> family.familyOf(owner)
    else -> listOf(owner)
}

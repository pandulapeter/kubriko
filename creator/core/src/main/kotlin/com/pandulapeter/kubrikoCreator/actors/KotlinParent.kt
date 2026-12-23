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
 * A hand-written class of the project that types can have as their parent, named by its [qualifiedName]: the generated class
 * of a Manager type, or of the topmost Actor type of a family, extends it.
 *
 * @param path The file it is in, from the project's root.
 * @param kind The kind of type that can extend it.
 * @param properties Its abstract properties, which the type has to have as Properties.
 * @param memberNames What else it declares, which the type's Properties and custom Blocks can't be called.
 * @param types It and the other hand-written classes and interfaces it is, whose members the types extending it have.
 * @param overrides Those of the functions Kubriko calls that it has, which the generated ones call first: by name, an input
 * function with overloads by the key of the one it overrides (`InputFunction.key`).
 * @param bodyParameter The parameter its constructor takes the Actor's body as, if any.
 * @param hasBody Whether it keeps that body itself.
 * @param isDrawn Whether it says itself what its Actors look like, rather than leaving that to their type.
 * @param hasCollisionMask Whether it has its own collision mask, which moves with its Actor.
 * @param inputTraits The Traits it hears input with, whose plugins the game then uses.
 * @param appearance What it reads of how their type says its Actors look: their color and opacity.
 */
public data class KotlinParent(
    val qualifiedName: String,
    val path: String,
    val kind: BlockTypeKind = BlockTypeKind.ACTOR,
    val properties: List<PropertyDefinition> = emptyList(),
    val memberNames: Set<String> = emptySet(),
    val overrides: Set<String> = emptySet(),
    val types: Set<String> = setOf(qualifiedName),
    val bodyParameter: String? = null,
    val hasBody: Boolean = false,
    val isDrawn: Boolean = false,
    val hasCollisionMask: Boolean = false,
    val inputTraits: Set<String> = emptySet(),
    val appearance: Set<String> = emptySet(),
) {
    /**
     * The name of something of one of [types], the one whose parent this is and those inheriting from it, that this class leaves
     * no room for, or null when it can be their parent.
     */
    public fun clashWith(types: List<BlockTypeDefinition>): String? {
        val kinds = properties.associate { it.name to PropertyKind.of(it) }
        return types.firstNotNullOfOrNull { type ->
            type.properties.firstOrNull { it.name in memberNames || kinds[it.name]?.let { kind -> kind != PropertyKind.of(it) } == true }?.name
                ?: type.customBlocks.mapNotNull { it.name }.firstOrNull { it in allNames }
        }
    }

    /**
     * The names of everything it declares, which a custom Block can't have.
     */
    public val allNames: Set<String> get() = memberNames + properties.map { it.name }

    /**
     * The Properties [type] lacks to have this class as its parent.
     */
    public fun propertiesMissingFrom(type: BlockTypeDefinition): List<PropertyDefinition> = properties.filter { property -> type.properties.none { it.name == property.name } }

    public companion object {

        /**
         * [types] with only the sprites their Actors are drawn as: those of a family one of [parents] draws aren't.
         */
        public fun <T : BlockTypeDefinition> withSpritesDrawn(types: List<T>, parents: List<KotlinParent>): List<T> {
            if (parents.none { it.isDrawn }) return types
            val family = ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>())
            val isDrawnByRoot = HashMap<String, Boolean>()
            @Suppress("UNCHECKED_CAST")
            return types.map { type ->
                val isDrawn = type is ActorTypeDefinition && isDrawnByRoot.getOrPut(family.rootOf(type.name)) { of(type, family, parents)?.isDrawn == true }
                if (isDrawn) type.copy(sprite = null, tintsSprite = null) as T else type
            }
        }

        /**
         * The one of [parents] that [type] extends, an Actor type with the rest of its [family], or null when it has none it can.
         */
        public fun of(type: BlockTypeDefinition, family: ActorTypeFamily, parents: List<KotlinParent>): KotlinParent? {
            val parent = nameFor(type, family) ?: return null
            val types = if (type is ActorTypeDefinition) family.familyOf(family.rootOf(type.name)).mapNotNull(family::definitionOf) else listOf(type)
            return parents.firstOrNull { it.kind == type.kind && it.qualifiedName == parent && it.clashWith(types) == null }
        }

        /**
         * The hand-written class [type] says it extends, an Actor type through the topmost one of its [family].
         */
        public fun nameFor(type: BlockTypeDefinition, family: ActorTypeFamily): String? =
            (if (type is ActorTypeDefinition) family.definitionOf(family.rootOf(type.name)) else type)?.kotlinParent

        /**
         * Whether [parent] names a hand-written class rather than an Actor type, whose names have no package.
         */
        public fun isNamedBy(parent: String): Boolean = '.' in parent

        /**
         * [types] as code is generated from them: each with every Property the one of [parents] it names needs, and without a
         * hand-written parent it can't have, so that the game still compiles.
         */
        internal fun applyTo(types: List<BlockTypeDefinition>, parents: List<KotlinParent>): List<BlockTypeDefinition> {
            if (types.none { it.kotlinParent != null }) return types
            val family = ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>())
            return withSpritesDrawn(types, parents).map { type ->
                if (type.kotlinParent == null) return@map type
                val parent = of(type, family, parents)
                if (parent == null) type.withParent(null) else type.withProperties(parent.propertiesMissingFrom(type) + type.properties)
            }
        }
    }
}

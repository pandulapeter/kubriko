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
 * A hand-written class of the project that Actor types can have as their parent, named by its [qualifiedName]: the generated
 * class of the topmost type of a family extends it.
 *
 * @param path The file it is in, from the project's root.
 * @param properties Its abstract properties, which the Actor type has to have as Properties.
 * @param memberNames What else it declares, which the Actor type's Properties and custom Blocks can't be called.
 * @param types It and the other hand-written classes and interfaces it is, whose members the types extending it have.
 * @param overrides Those of the functions Kubriko calls that it has, which the generated ones call first.
 */
public data class KotlinParent(
    val qualifiedName: String,
    val path: String,
    val properties: List<PropertyDefinition> = emptyList(),
    val memberNames: Set<String> = emptySet(),
    val overrides: Set<String> = emptySet(),
    val types: Set<String> = setOf(qualifiedName),
) {
    /**
     * The name of one of [types], a whole family with the one whose parent this is first, that this class leaves no room
     * for, or null when it can be their parent.
     */
    public fun clashWith(types: List<ActorTypeDefinition>): String? {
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
    public fun propertiesMissingFrom(type: ActorTypeDefinition): List<PropertyDefinition> = properties.filter { property -> type.properties.none { it.name == property.name } }

    public companion object {

        /**
         * Whether [parent] names a hand-written class rather than an Actor type, whose names have no package.
         */
        public fun isNamedBy(parent: String): Boolean = '.' in parent

        /**
         * [types] as code is generated from them: each with every Property the one of [parents] it names needs, and without a
         * hand-written parent it can't have, so that the game still compiles.
         */
        internal fun applyTo(types: List<BlockTypeDefinition>, parents: List<KotlinParent>): List<BlockTypeDefinition> {
            if (types.none { it is ActorTypeDefinition && it.parent?.let(::isNamedBy) == true }) return types
            val family = ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>())
            return types.map { type ->
                val name = (type as? ActorTypeDefinition)?.parent?.takeIf(::isNamedBy) ?: return@map type
                val parent = parents.firstOrNull { it.qualifiedName == name && it.clashWith(family.familyOf(type.name).mapNotNull(family::definitionOf)) == null }
                if (parent == null) type.copy(parent = null) else type.copy(properties = parent.propertiesMissingFrom(type) + type.properties)
            }
        }
    }
}

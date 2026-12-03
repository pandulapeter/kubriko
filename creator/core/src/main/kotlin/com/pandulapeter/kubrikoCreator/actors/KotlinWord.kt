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
 * A hand-written Kotlin function of the project that says what it is called in Blocks (`@BlockSentence`), which every type
 * it fits calls as it calls a custom Block.
 *
 * @param qualifiedName The function's package and name, which calls name it by, so no custom Block shares it.
 * @param receiver The class it extends (`Positionable`), or null for a function of its own.
 * @param path The file it is in, from the project's root.
 */
public data class KotlinWord(
    val qualifiedName: String,
    val receiver: String?,
    val path: String,
    val parameters: List<Parameter>,
    val sentence: String,
    val category: String? = null,
    val icon: CustomBlockIcon? = null,
    val description: String? = null,
    val result: CustomBlockResult? = null,
) {
    /**
     * @param kotlinType The type the function takes, which the value a Block gives is converted to.
     */
    public data class Parameter(
        val definition: PropertyDefinition,
        val kotlinType: String,
    )

    /**
     * What the function is called in code.
     */
    public val functionName: String get() = qualifiedName.substringAfterLast('.')

    /**
     * The function as calls see it.
     */
    public val signature: CustomBlockSignature
        get() = CustomBlockSignature(
            owner = path,
            name = qualifiedName,
            parameters = parameters.map { it.definition },
            description = description,
            sentence = sentence,
            category = category,
            icon = icon,
            result = result,
            word = this,
        )

    public companion object {

        /**
         * What owns the words where a custom Block's type does: no type can have this name, as [ProjectCustomBlocks.TYPE_NAME].
         */
        public const val OWNER: String = "kotlin"

        /**
         * Whether a call naming [name] calls a word rather than a custom Block, whose names have no package.
         */
        public fun isNamedBy(name: String): Boolean = '.' in name

        /**
         * What every generated class of each kind is, so that a function extending one of these can be called on it.
         */
        private val receivers = mapOf(
            BlockTypeKind.ACTOR to setOf("Actor", "Positionable", "Visible", "Batched"),
            BlockTypeKind.MANAGER to setOf("Manager"),
        )

        /**
         * Those of [words] the Blocks of the type [typeName] of [kind] can call: one extending a generated class only where
         * the Blocks are generated into that class or one extending it, which for a type with children is its base class.
         */
        public fun signaturesCalledBy(typeName: String, kind: BlockTypeKind, family: ActorTypeFamily, words: List<KotlinWord>): List<CustomBlockSignature> {
            if (words.isEmpty()) return emptyList()
            val classes = receivers.getValue(kind) +
                (if (family.hasChildren(typeName)) typeName + BlockTypeNaming.BASE_SUFFIX else typeName) +
                (if (kind == BlockTypeKind.ACTOR) family.ancestorsOf(typeName).map { it + BlockTypeNaming.BASE_SUFFIX } else emptyList())
            return words.filter { it.receiver == null || it.receiver in classes }.map { it.signature }
        }
    }
}

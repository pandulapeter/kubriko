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
 * The project-wide definitions of every [DefinitionKind], in the order each kind keeps them. A kind without any isn't held,
 * so sets of the same definitions are equal.
 */
public class DefinitionSets private constructor(private val byKind: Map<DefinitionKind<*>, List<Any>>) {

    /**
     * The definitions of [kind].
     */
    @Suppress("UNCHECKED_CAST")
    public operator fun <T : Any> get(kind: DefinitionKind<T>): List<T> = byKind[kind].orEmpty() as List<T>

    /**
     * These with [definitions] as those of [kind].
     */
    public fun <T : Any> with(kind: DefinitionKind<T>, definitions: List<T>): DefinitionSets = DefinitionSets(if (definitions.isEmpty()) byKind - kind else byKind + (kind to definitions))

    /**
     * Those of the kinds the code generated for a type reads.
     */
    internal fun readByTypeCode() = DefinitionSets(byKind.filterKeys { it.isReadByTypeCode })

    override fun equals(other: Any?): Boolean = other is DefinitionSets && other.byKind == byKind

    override fun hashCode(): Int = byKind.hashCode()

    override fun toString(): String = byKind.toString()

    public companion object {
        public val EMPTY: DefinitionSets = DefinitionSets(emptyMap())
    }
}

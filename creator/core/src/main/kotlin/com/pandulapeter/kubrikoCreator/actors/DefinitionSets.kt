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
     * What [transform] makes of the kind and name of each definition.
     */
    public fun <R> mapNames(transform: (kind: DefinitionKind<*>, name: String) -> R): List<R> = DefinitionKinds.all.flatMap { kind -> namesOf(kind).map { transform(kind, it) } }

    /**
     * Those whose kind and name [isKept] says yes to.
     */
    public fun filter(isKept: (kind: DefinitionKind<*>, name: String) -> Boolean): DefinitionSets {
        fun <T : Any> DefinitionSets.filtered(kind: DefinitionKind<T>) = with(kind, get(kind).filter { isKept(kind, checkNotNull(kind.nameOf(it))) })
        return DefinitionKinds.all.fold(this) { sets, kind -> sets.filtered(kind) }
    }

    /**
     * These with every name they use replaced by what [transform] makes of it; their own names stay as they are.
     */
    public fun withNames(transform: NameTransform): DefinitionSets {
        fun <T : Any> DefinitionSets.renamed(kind: DefinitionKind<T>) = with(kind, get(kind).map { kind.withNames(it, transform) })
        return DefinitionKinds.all.fold(this) { sets, kind -> sets.renamed(kind) }
    }

    /**
     * Those [other] doesn't hold as they are here.
     */
    public operator fun minus(other: DefinitionSets): DefinitionSets {
        fun <T : Any> DefinitionSets.without(kind: DefinitionKind<T>) = with(kind, get(kind) - other[kind].toSet())
        return DefinitionKinds.all.fold(this) { sets, kind -> sets.without(kind) }
    }

    /**
     * Those of the kinds the code generated for a type reads.
     */
    internal fun readByTypeCode() = DefinitionSets(byKind.filterKeys { it.isReadByTypeCode })

    private fun <T : Any> namesOf(kind: DefinitionKind<T>) = get(kind).map { checkNotNull(kind.nameOf(it)) }

    override fun equals(other: Any?): Boolean = other is DefinitionSets && other.byKind == byKind

    override fun hashCode(): Int = byKind.hashCode()

    override fun toString(): String = byKind.toString()

    public companion object {
        public val EMPTY: DefinitionSets = DefinitionSets(emptyMap())
    }
}

/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.myBlocks

import com.pandulapeter.kubrikoCreator.actors.CustomBlockCallers
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.MyBlockOrigin
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.customBlockCalls
import com.pandulapeter.kubrikoCreator.actors.haveSameSignature
import com.pandulapeter.kubrikoCreator.actors.withCustomBlockCallsRenamed
import com.pandulapeter.kubrikoCreator.actors.withCustomBlockDeclarationRenamed
import com.pandulapeter.kubrikoCreator.project.contentHashOf
import kotlinx.serialization.json.Json

/**
 * One of the user's own Blocks: a custom Block that names nothing of a project but others of them, which it calls by the
 * names they have in the library.
 */
public class MyBlock private constructor(
    /** The custom Block, with no [EventDefinition.origin]. */
    public val definition: EventDefinition,
) {
    public val name: String = definition.name.orEmpty()

    /**
     * What tells this content of it from any other, the same in every Kubriko Creator that reads the same content.
     */
    public val version: String by lazy { contentHashOf(json.encodeToString(EventDefinition.serializer(), definition).encodeToByteArray()).take(VERSION_LENGTH) }

    /**
     * What a copy of it as it is now says it is one of.
     */
    public val origin: MyBlockOrigin get() = MyBlockOrigin(name, version)

    /**
     * The others it calls.
     */
    public val calledNames: Set<String> get() = definition.calledCustomBlocks

    /**
     * Whether what calls [other] can call this one instead: it takes and gives the same.
     */
    public fun isCalledLike(other: EventDefinition): Boolean = haveSameSignature(definition.parameters, other.parameters) && definition.result == other.result

    override fun equals(other: Any?): Boolean = other is MyBlock && other.definition == definition

    override fun hashCode(): Int = definition.hashCode()

    override fun toString(): String = "MyBlock($name, $version)"

    public companion object {
        private const val VERSION_LENGTH = 16

        /**
         * Leaves out what has its default, so that a field a later Kubriko Creator adds changes no version.
         */
        private val json = Json { explicitNulls = false }

        /**
         * [definition] as one of the user's own Blocks, each project custom Block in [libraryNames] called what it is there.
         */
        public fun of(definition: EventDefinition, libraryNames: Map<String, String> = emptyMap()): MyBlock =
            MyBlock(definition.withProjectBlocksRenamed(libraryNames).copy(origin = null))
    }
}

/**
 * The project custom Blocks [this] one calls.
 */
public val EventDefinition.calledCustomBlocks: Set<String>
    get() = blocks.flatMap { block -> block.customBlockCalls.filter { it.manager == null }.map { it.block } }.filterTo(LinkedHashSet()) { it.isNotEmpty() }

/**
 * [this] project custom Block with it and those it calls, in Kotlin too, called what [names] says, all at once, so that two
 * can exchange their names.
 */
public fun EventDefinition.withProjectBlocksRenamed(names: Map<String, String>): EventDefinition {
    val renamed = names.filter { (old, new) -> old != new }.entries.toList()
    if (renamed.isEmpty()) return this
    fun rename(event: EventDefinition, old: String, new: String) = ProjectCustomBlocks.standIn(listOf(event))
        .withCustomBlockDeclarationRenamed(old, new)
        .withCustomBlockCallsRenamed(CustomBlockCallers(old, manager = null), new)
        .events.single()
    // Through names no custom Block has, so that none takes the place of one still to be renamed.
    fun passing(index: Int) = "renamed_$index"
    val passed = renamed.foldIndexed(this) { index, event, (old, _) -> rename(event, old, passing(index)) }
    return renamed.foldIndexed(passed) { index, event, (_, new) -> rename(event, passing(index), new) }
}

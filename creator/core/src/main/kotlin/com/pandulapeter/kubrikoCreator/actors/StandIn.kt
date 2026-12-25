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
 * The types standing in for the project-wide definitions made of Blocks, so that whatever changes, follows, or shows a type's
 * Events does the same with them.
 *
 * @param typeName What the commands call it, which no type can be called.
 */
public enum class StandIn(
    public val typeName: String,
    private val make: (List<EventDefinition>) -> BlockTypeDefinition,
) {
    PROJECT_BLOCKS(ProjectCustomBlocks.TYPE_NAME, ProjectCustomBlocks::standIn),
    CONVERSATIONS(Conversations.TYPE_NAME, Conversations::standIn),
    ;

    /**
     * The kind of the definitions it stands in for.
     */
    public val kind: DefinitionKind<EventDefinition>
        get() = when (this) {
            PROJECT_BLOCKS -> DefinitionKinds.PROJECT_BLOCKS
            CONVERSATIONS -> DefinitionKinds.CONVERSATIONS
        }

    /**
     * The kind of Events it holds, the only one.
     */
    public val eventType: EventType
        get() = when (this) {
            PROJECT_BLOCKS -> EventType.CUSTOM_BLOCK
            CONVERSATIONS -> EventType.CONVERSATION
        }

    /**
     * The type standing in for [definitions], in their order.
     */
    public fun of(definitions: List<EventDefinition>): BlockTypeDefinition = make(definitions)

    /**
     * The one standing in for those of its kind among [definitions].
     */
    public fun of(definitions: DefinitionSets): BlockTypeDefinition = make(definitions[kind])

    public companion object {

        /**
         * The one the commands call [typeName], or null if that is no stand-in's name.
         */
        public fun called(typeName: String): StandIn? = entries.firstOrNull { it.typeName == typeName }

        /**
         * [types] with the stand-in of every kind [definitions] have any of among them, for what follows references across the
         * project, which then reaches what the project-wide definitions name too.
         */
        public fun addedTo(types: List<BlockTypeDefinition>, definitions: DefinitionSets): List<BlockTypeDefinition> =
            entries.filter { definitions[it.kind].isNotEmpty() }.let { used -> if (used.isEmpty()) types else types + used.map { it.of(definitions) } }

        /**
         * [definitions] with those of each kind a stand-in is among [types] for replaced by its Events.
         */
        public fun takenFrom(types: List<BlockTypeDefinition>, definitions: DefinitionSets): DefinitionSets =
            types.fold(definitions) { sets, type -> called(type.name)?.let { sets.with(it.kind, type.events) } ?: sets }
    }
}

/**
 * Whether [this] is one of the types standing in for project-wide definitions ([StandIn]) rather than one of the project's.
 */
public val BlockTypeDefinition.isStandIn: Boolean get() = StandIn.called(name) != null

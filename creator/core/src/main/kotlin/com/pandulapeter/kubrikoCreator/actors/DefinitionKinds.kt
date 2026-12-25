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
 * Every [DefinitionKind] a project has.
 */
public object DefinitionKinds {

    /**
     * The project's own custom Blocks ([ProjectCustomBlocks]), each the Event of one.
     */
    public val PROJECT_BLOCKS: DefinitionKind<EventDefinition> = DefinitionKind(
        id = "block",
        directory = DefinitionPaths.PROJECT_BLOCKS_DIRECTORY,
        serializer = EventDefinition.serializer(),
        nameOf = { block -> block.name?.takeIf { block.type.isCustomBlock } },
        isValidName = CustomBlockNaming::isValid,
        notOfKind = "It isn't a custom Block.",
        namedAs = NamedKind.CUSTOM_BLOCK,
        withNames = { block, transform -> block.withNames(transform) },
        standInOf = { block -> ProjectCustomBlocks.standIn(listOf(block)) },
        // Event indices address them, in the editor and in the undo history.
        followed = List<EventDefinition>::eventsFollowing,
        sharesNamesWithTypes = false,
        isReadByTypeCode = false,
    )

    /**
     * The project's custom Events ([CustomEvents]).
     */
    public val CUSTOM_EVENTS: DefinitionKind<CustomEventDefinition> = DefinitionKind(
        id = "event",
        directory = DefinitionPaths.CUSTOM_EVENTS_DIRECTORY,
        serializer = CustomEventDefinition.serializer(),
        nameOf = CustomEventDefinition::name,
        isValidName = CustomEventNaming::isValid,
        notOfKind = "It isn't a custom Event.",
        namedAs = NamedKind.CUSTOM_EVENT,
        withNames = { event, transform -> event.withNames(transform) },
        standInOf = { null },
        followed = null,
        sharesNamesWithTypes = true,
        isReadByTypeCode = true,
    )

    /**
     * The members of the project's cast ([CastMembers]).
     */
    public val CAST: DefinitionKind<CastMemberDefinition> = DefinitionKind(
        id = "castMember",
        directory = DefinitionPaths.CAST_DIRECTORY,
        serializer = CastMemberDefinition.serializer(),
        nameOf = CastMemberDefinition::name,
        isValidName = CastMemberNaming::isValid,
        notOfKind = "It isn't a member of the cast.",
        // Blocks name one where they name a type, whose names no member has.
        namedAs = NamedKind.TYPE,
        withNames = { member, transform -> member.withNames(transform) },
        standInOf = { null },
        followed = null,
        sharesNamesWithTypes = true,
        isReadByTypeCode = true,
    )

    /**
     * All of them, in the order their files are read. Below the kinds, which have to be set before it.
     */
    public val all: List<DefinitionKind<*>> = listOf(PROJECT_BLOCKS, CUSTOM_EVENTS, CAST)

    /**
     * Those whose definitions no type, and none of each other, can be called as.
     */
    public val sharingNamesWithTypes: List<DefinitionKind<*>> = all.filter { it.sharesNamesWithTypes }
}

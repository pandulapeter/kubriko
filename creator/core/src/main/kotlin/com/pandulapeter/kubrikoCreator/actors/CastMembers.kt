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
 * The cast of a project: the particular Actors its Blocks, and its story, name. A member's Actor is of the member's Actor type
 * and says in its saved state which member it is ([PROPERTY]); at most one Actor in the game is the member at a time.
 */
public object CastMembers {

    /**
     * The folder in `.kubriko` that holds one file per member.
     */
    public const val FOLDER: String = "cast"

    /**
     * What an Actor saves the name of the member it is as, and is called in the generated Actor classes, so it is a reserved
     * Property name.
     */
    public const val PROPERTY: String = "castMember"

    internal val property = PropertyDefinition.Text(PROPERTY)

    /**
     * Those of [members] the game can have, by name: their type is among [family]'s, isn't only a parent, and has the Properties
     * they have values for, the rest of which are left out.
     */
    internal fun playable(members: List<CastMemberDefinition>, family: ActorTypeFamily): Map<String, CastMemberDefinition> = members
        .filter { member -> CastMemberNaming.isValid(member.name) && family.definitionOf(member.name) == null && family.definitionOf(member.actorType)?.isOnlyParent == false }
        .associate { member ->
            val properties = family.propertiesOf(member.actorType)
            val values = member.values.filter { value -> properties.any { it.name == value.name && PropertyKind.of(it) == PropertyKind.of(value) } }.distinctBy { it.name }
            member.name to if (values == member.values) member else member.copy(values = values)
        }
}

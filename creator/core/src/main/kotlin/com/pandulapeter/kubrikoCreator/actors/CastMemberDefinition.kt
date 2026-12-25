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

import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One of the project's cast ([CastMembers]): one particular Actor of its type, wherever it is, which Blocks name as they name
 * a type.
 *
 * @param name Its name, a type name ([CastMemberNaming]), since Blocks name it where they name a type.
 * @param actorType The Actor type its Actor is of.
 * @param title What the player sees it called, in the game's own language, or null for its [name].
 * @param description Who it is, in one line.
 * @param portrait The sprite showing it where it speaks, by its path from `composeResources`, or null for none.
 * @param values What Properties of its type it has other values for, wherever it is placed.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@Description("A member of the cast: one particular Actor of a type, such as the smith among the villagers, at most once in the game. Blocks, values, and conditions name it where they name an Actor type; it is placed in a Scene as an Actor of its type whose castMember is its name.")
public data class CastMemberDefinition(
    @Description("Its name, like an Actor type's, which no type has: Smith.")
    @SerialName("name") val name: String,
    @Description("The Actor type it is of.")
    @SerialName("actorType") val actorType: String = "",
    @Description("What the player sees it called: The old smith. Its name when left out.")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("title") val title: String? = null,
    @Description("Who it is, in one short line.")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("description") val description: String? = null,
    @Description("The image showing it where it speaks: its path from composeResources, like drawable/smith.png.")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("portrait") val portrait: String? = null,
    @Description("The Properties of its type this one has other values for, each with the kind and the name the type gives it, and its value as initialValue. They win over what a Scene says.")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("values") val values: List<PropertyDefinition> = emptyList(),
)

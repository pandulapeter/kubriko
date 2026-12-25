/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NamedKind
import com.pandulapeter.kubrikoCreator.actors.renaming
import com.pandulapeter.kubrikoCreator.actors.withManagerPropertyRenamed
import com.pandulapeter.kubrikoCreator.actors.withOtherPropertyRenamed
import com.pandulapeter.kubrikoCreator.actors.withPropertyUsesRenamed
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.FollowedPlaces
import com.pandulapeter.kubrikoCreator.commands.definitionsChangedBy
import com.pandulapeter.kubrikoCreator.commands.scenes.scenesChangedBy
import com.pandulapeter.kubrikoCreator.commands.typesChangedBy
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.scenes.withValueRenamed

/**
 * What names the Property of the type [owner] by the name [from] where nothing else is called that, as it is once it names
 * it [to], as the Property is called now: the Blocks, texts, and Kotlin of the other types, and the values the Scenes and the
 * cast keep.
 */
internal fun CommandContext.placesNamingProperty(owner: String, from: String, to: String): FollowedPlaces {
    val definition = requireBlockTypes[owner] ?: return FollowedPlaces()
    val family = model.family
    val members = if (definition is ManagerTypeDefinition) setOf(owner) else family.familyOf(owner).toSet()
    if (members.any { member -> requireType(member).properties.any { it.name == from } }) return FollowedPlaces()
    val words = requireBlockTypes.words.value
    val types = typesChangedBy { type ->
        if (definition is ManagerTypeDefinition) {
            type.withManagerPropertyRenamed(owner, from, to)
        } else {
            (if (type.name in members) type.withPropertyUsesRenamed(from, to) else type).withOtherPropertyRenamed(members, from, to, words, family)
        }
    }
    return FollowedPlaces(
        types = types,
        definitions = if (definition is ManagerTypeDefinition) DefinitionSets.EMPTY else definitionsChangedBy(renaming(NamedKind.PROPERTY, from, to) { it.owner in members }),
        onDisk = {
            FollowedPlaces(
                scenes = scenesChangedBy { actor ->
                    // A value kept by the name the Property has is its own, and the other is left over from another one.
                    val state = if (actor.typeId in members) SceneDocument.withStateChanged(actor.state) { if (to in it) it else it.withValueRenamed(from, to) } else null
                    if (state == null) actor else actor.copy(state = state)
                },
            )
        },
    )
}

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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.timerNames
import com.pandulapeter.kubrikoCreator.actors.timerSharersOf
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.FollowedPlaces
import com.pandulapeter.kubrikoCreator.commands.typesChangedBy

/**
 * The types sharing the Timers of [typeName] ([timerSharersOf]).
 */
internal fun CommandContext.timerSharersOf(typeName: String): List<String> =
    timerSharersOf(typeName, requireBlockTypes.types.value, ActorTypeFamily(requireBlockTypes.actorTypes.value))

/**
 * What [change] changes of the types sharing the Timers of [typeName], and so its routines, while there is such a type.
 */
internal fun CommandContext.placesInTimerSharers(typeName: String, change: (BlockTypeDefinition) -> BlockTypeDefinition): FollowedPlaces {
    if (requireBlockTypes[typeName] == null) return FollowedPlaces()
    val sharers = timerSharersOf(typeName).toSet()
    return FollowedPlaces(types = typesChangedBy { if (it.name in sharers) change(it) else it })
}

/**
 * The Timers [typeName] uses, with those of every type sharing them.
 */
internal fun CommandContext.timerNamesOf(typeName: String): List<String> = timerSharersOf(typeName).flatMap { requireType(it).timerNames }.distinct()

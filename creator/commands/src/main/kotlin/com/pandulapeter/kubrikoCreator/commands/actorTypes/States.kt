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
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames

internal fun CommandContext.actorTypeFamily() = ActorTypeFamily(requireBlockTypes.actorTypes.value)

/**
 * The states of the family of the Actor type [typeName], which no two of its types may name alike.
 */
internal fun CommandContext.familyStatesOf(typeName: String): List<String> = actorTypeFamily().familyStatesOf(typeName)

/**
 * Why [state] isn't one of the states the Actor type [typeName] can be in ([ActorTypeFamily.statesOf]).
 */
internal fun CommandContext.validateStateOf(typeName: String, state: String): Rejection? {
    val states = actorTypeFamily().statesOf(typeName)
    return if (state in states) null else SimilarNames.rejection(LookupProblem.STATE_UNKNOWN, LookupProblem.STATE_UNKNOWN_SIMILAR, state, states, typeName, state)
}

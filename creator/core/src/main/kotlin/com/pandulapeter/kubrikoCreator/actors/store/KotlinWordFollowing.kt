/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition

/**
 * [types] calling the hand-written functions, and their parameters, what they are called now.
 */
public fun BlockTypes.withWordsFollowed(types: List<BlockTypeDefinition>): List<BlockTypeDefinition> {
    val family = ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>())
    return types.map { type ->
        val properties = if (type is ActorTypeDefinition) family.propertiesOf(type.name) else type.properties
        wordHistory.value.followedIn(type, words.value, properties.mapTo(HashSet()) { it.name })
    }
}

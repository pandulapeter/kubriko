/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition

/**
 * Finds the beats no way through their storyline leads to ([StorylineWays]).
 */
internal object StorylineChecks {

    fun of(types: List<BlockTypeDefinition>): List<HealthFinding> = types.flatMap { type ->
        StorylineWays.of(type).filterNot { it.isReached }.map { beat ->
            HealthFinding(HealthFinding.Kind.BEAT_NEVER_REACHED, RelationSubject.Beat(beat.name), place = RelationPlace.Type(type.name, beat.eventIndex))
        }
    }
}

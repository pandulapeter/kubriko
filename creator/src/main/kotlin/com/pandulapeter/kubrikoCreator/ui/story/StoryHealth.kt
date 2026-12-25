/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.story

import com.pandulapeter.kubrikoCreator.context.BeatWays
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject

/**
 * Those of the findings of a storyline that are about its [beat] or something in it.
 */
internal fun List<HealthFinding>.aboutBeat(beat: BeatWays): List<HealthFinding> =
    filter { it.subject == RelationSubject.Beat(beat.name) || (it.place as? RelationPlace.Type)?.eventIndex == beat.eventIndex }

/**
 * Those of the findings of [storyline] that are about none of its beats.
 */
internal fun List<HealthFinding>.aboutNoBeat(storyline: Storyline): List<HealthFinding> = storyline.beats.flatMapTo(HashSet()) { aboutBeat(it) }.let { ofBeats -> filter { it !in ofBeats } }

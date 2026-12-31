/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.actors.SoundFormat
import com.pandulapeter.kubrikoCreator.actors.SoundProblem
import com.pandulapeter.kubrikoCreator.commands.resources.ResourceFile

/**
 * Finds the sounds Android doesn't play all of, however they came into the project.
 */
internal object SoundChecks {

    /**
     * Blocks.
     */
    fun of(resources: List<ResourceFile>): List<HealthFinding> = resources.filter { ResourceKind.of(it.path) == ResourceKind.SOUND }.sortedBy { it.path }.flatMap { (path, file) ->
        val format = SoundFormat.of(file) ?: return@flatMap emptyList()
        format.problems.map { problem ->
            when (problem) {
                SoundProblem.SAMPLE_RATE -> HealthFinding(HealthFinding.Kind.SOUND_SAMPLE_RATE, RelationSubject.Resource(path), format.sampleRate.toString())
                SoundProblem.LENGTH -> HealthFinding(HealthFinding.Kind.SOUND_TOO_LONG, RelationSubject.Resource(path), format.secondsText, format.secondsOnAndroidText)
            }
        }
    }
}

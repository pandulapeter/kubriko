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
import java.io.File

/**
 * Finds the sounds Android doesn't play all of and the music the desktop doesn't play, however they came into the project.
 */
internal object SoundChecks {

    /**
     * Blocks.
     */
    fun of(resources: List<ResourceFile>): List<HealthFinding> = resources.sortedBy { it.path }.flatMap { (path, file) ->
        when (ResourceKind.of(path)) {
            ResourceKind.SOUND -> soundFindings(path, file)
            ResourceKind.MUSIC -> listOf(HealthFinding(HealthFinding.Kind.MUSIC_FORMAT, RelationSubject.Resource(path))).filter { file.extension.lowercase() !in ResourceKind.MUSIC.newExtensions && sourceSetOf(path, file) !in sourceSetsOfOtherPlatforms }
            ResourceKind.SPRITE, ResourceKind.FONT, null -> emptyList()
        }
    }

    /**
     * The source set whose `composeResources` folder [file] is in at [path].
     */
    private fun sourceSetOf(path: String, file: File) = generateSequence(file) { it.parentFile }.drop(path.count { it == '/' } + 2).first().name

    /**
     * Those whose resources the desktop never gets.
     */
    private val sourceSetsOfOtherPlatforms = setOf("androidMain", "iosMain", "iosArm64Main", "iosSimulatorArm64Main", "appleMain", "nativeMain", "webMain", "wasmJsMain", "jsMain")

    private fun soundFindings(path: String, file: File): List<HealthFinding> {
        val format = SoundFormat.of(file) ?: return emptyList()
        return format.problems.map { problem ->
            when (problem) {
                SoundProblem.SAMPLE_RATE -> HealthFinding(HealthFinding.Kind.SOUND_SAMPLE_RATE, RelationSubject.Resource(path), format.sampleRate.toString())
                SoundProblem.LENGTH -> HealthFinding(HealthFinding.Kind.SOUND_TOO_LONG, RelationSubject.Resource(path), format.secondsText, format.secondsOnAndroidText)
            }
        }
    }
}

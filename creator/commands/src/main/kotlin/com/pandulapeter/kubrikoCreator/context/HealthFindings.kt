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

import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.resources.knownResourcePaths
import com.pandulapeter.kubrikoCreator.commands.resources.resourceFilesOnDisk
import com.pandulapeter.kubrikoCreator.commands.scenes.firstSceneSettings
import kotlinx.coroutines.withContext

/**
 * What about the open project is worth a look ([HealthChecks]), among every Scene, those that can't be read too, each
 * once: two Events of a type may give the same one, which is then at the first.
 */
public suspend fun CommandContext.healthFindings(): List<HealthFinding> {
    val project = model.withWordsFollowed()
    val types = project.typesWithStandIns
    val sceneCounts = sceneCounts(types, withMusic = true)
    val (firstScene, screenplay) = withContext(ioDispatcher) { firstSceneSettings(this@healthFindings.project.rootDirectory)?.firstScene to screenplayFindings(project) }
    val handWritten = withContext(ioDispatcher) { handWrittenKotlin() }
    val findings = HealthChecks.of(types, ProjectRelations.of(project, sceneCounts.types), scenes.names(), audioFiles(), sceneCounts.music, firstScene, sceneCounts.savedAudio, sceneCounts.actorNames, handWritten.values, spriteAndFontPaths(), this.screenplay.namesOnceKnown()) +
        withContext(ioDispatcher) { SceneEditorLookupChecks.of(types) { handWritten + generatedKotlinChangedByHand() } } + KotlinSentenceChecks.of(project) + screenplay +
        withContext(ioDispatcher) { SoundChecks.of(resourceFilesOnDisk()) }
    return findings.distinctBy { it.copy(place = null) }
}

/**
 * What in the open project names something that no longer exists ([MissingReferenceChecks]).
 */
public suspend fun CommandContext.missingReferences(): List<HealthFinding> {
    val project = model.withWordsFollowed()
    val types = project.typesWithStandIns
    val sceneCounts = sceneCounts(types, withMusic = true)
    return withContext(ioDispatcher) { MissingReferenceChecks.of(types, ProjectRelations.of(project, sceneCounts.types), scenes.names(), audioFiles(), sceneCounts.music, sceneCounts.savedAudio, spriteAndFontPaths(), this@missingReferences.screenplay.namesOnceKnown()) }
}

/**
 * The paths from `composeResources` of the sprites and fonts the last scan found, those of the game's other modules too,
 * or null if they aren't known.
 */
private fun CommandContext.spriteAndFontPaths(): Set<String>? = knownResourcePaths()?.let { paths -> paths.toSet() + spriteFiles()?.paths.orEmpty() + fontFiles()?.paths.orEmpty() }

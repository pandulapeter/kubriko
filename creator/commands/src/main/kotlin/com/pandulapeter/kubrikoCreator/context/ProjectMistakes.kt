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

import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeFileProblem
import com.pandulapeter.kubrikoCreator.actors.store.UnreadableBlockTypeFile
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.context.rules.ProjectRules
import com.pandulapeter.kubrikoCreator.context.rules.ProjectSurroundings
import com.pandulapeter.kubrikoCreator.context.rules.RuleProject
import com.pandulapeter.kubrikoCreator.foundation.englishWith
import com.pandulapeter.kubrikoCreator.scenes.SceneFileProblem
import kotlinx.coroutines.withContext

/**
 * What is wrong in the project's files that the editor would have refused, which only a file edited outside its commands
 * can hold.
 */
internal suspend fun CommandContext.projectMistakes(): List<ProjectMistake> {
    catchUpWithFiles()
    val current = model
    val surroundings = ProjectSurroundings(this).taken()
    return withContext(ioDispatcher) {
        val rules = RuleProject(current.withWordsFollowed(), surroundings)
        surroundings.unreadableFiles.map(::mistakeOf) + ruleMistakes(rules) + sentencesTaken(rules.model) + unreadableScenes(surroundings)
    }
}

private fun mistakeOf(file: UnreadableBlockTypeFile): ProjectMistake {
    val reason = when (val problem = file.problem) {
        is BlockTypeFileProblem.Unparsable -> "can't be read: ${problem.message}"
        is BlockTypeFileProblem.Unopened -> "can't be opened, so it is read again in a while: ${problem.message}"
        is BlockTypeFileProblem.NameMismatch -> "holds \"${problem.name}\", which has to be the file's name."
        is BlockTypeFileProblem.InvalidName -> "\"${problem.name}\" can't be a name here."
        is BlockTypeFileProblem.ReservedName -> "\"${problem.name}\" is a name Kubriko or the generated code uses."
        is BlockTypeFileProblem.NameReservedOnWindows -> "\"${problem.name}\" is a name Windows keeps for a device, so the file can't be checked out there."
        is BlockTypeFileProblem.InvalidPropertyName -> "\"${problem.name}\" can't be a Property's name, or is there twice."
        is BlockTypeFileProblem.DuplicateName -> "has the same name as ${problem.otherPaths.joinToString()}, so none of them is loaded."
    }
    return ProjectMistake(file.path, place = "", reason)
}

private fun sentencesTaken(project: ProjectModel) = KotlinSentenceChecks.of(project).map { ProjectMistake(it.detail.orEmpty(), place = "", it.toString()) }

private fun unreadableScenes(surroundings: ProjectSurroundings) = surroundings.sceneNames.mapNotNull { name ->
    val path = surroundings.pathOfScene(name)
    when (val problem = surroundings.scenes.problemOf(name)) {
        is SceneFileProblem.Unparsable -> ProjectMistake(path, place = "", "can't be read: ${problem.reason}")
        is SceneFileProblem.StateNotAnObject -> ProjectMistake(path, place = "", "the state of the Actor ${problem.actorId} isn't a JSON object written as a string.")
        null -> null
    }
}

private fun ruleMistakes(project: RuleProject) = ProjectRules.brokenIn(project).map { (path, place, rejection) ->
    ProjectMistake(path, place, rejection.reason.englishWith(rejection.arguments), isNameMissing = rejection.reason.isMissingName, problem = rejection.reason)
}.groupBy { it.path }.values.flatten()

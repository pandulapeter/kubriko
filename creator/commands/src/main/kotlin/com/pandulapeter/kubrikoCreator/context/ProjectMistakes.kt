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
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.scenes.pathOfScene
import com.pandulapeter.kubrikoCreator.context.rules.ProjectRules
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
    return withContext(ioDispatcher) {
        val project = model.withWordsFollowed()
        unreadableFiles() + ruleMistakes(project) + sentencesTaken(project) + unreadableScenes()
    }
}

private fun CommandContext.unreadableFiles() = blockTypes?.unreadableFiles?.value.orEmpty().map { file ->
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
    ProjectMistake(file.path, place = "", reason)
}

private fun sentencesTaken(project: ProjectModel) = KotlinSentenceChecks.of(project).map { ProjectMistake(it.detail.orEmpty(), place = "", it.toString()) }

private fun CommandContext.unreadableScenes() = scenes.names().mapNotNull { name ->
    val path = pathOfScene(name)
    when (val problem = scenes.problemOf(name)) {
        is SceneFileProblem.Unparsable -> ProjectMistake(path, place = "", "can't be read: ${problem.reason}")
        is SceneFileProblem.StateNotAnObject -> ProjectMistake(path, place = "", "the state of the Actor ${problem.actorId} isn't a JSON object written as a string.")
        null -> null
    }
}

private fun CommandContext.ruleMistakes(project: ProjectModel) = ProjectRules.brokenIn(RuleProject(this, project)).map { (path, place, rejection) ->
    ProjectMistake(path, place, rejection.reason.englishWith(rejection.arguments), isNameMissing = rejection.reason.isMissingName, problem = rejection.reason)
}.groupBy { it.path }.values.flatten()

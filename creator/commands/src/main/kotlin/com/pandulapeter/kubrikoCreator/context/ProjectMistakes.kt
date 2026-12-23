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

import com.pandulapeter.kubrikoCreator.actors.ActorAppearance
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeFileProblem
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.BlockScopes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.sharedCustomBlockNames
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateEachBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateFamilyCustomBlocks
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateFont
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateInteractor
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateKotlinProperties
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateNewParent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateOneRoutinePerState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateSize
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateSprite
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateText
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
        unreadableFiles() + typeMistakes(project) + sentencesTaken(project) + unreadableScenes()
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
    val path = scenes.fileOf(name).relativeTo(project.rootDirectory).invariantSeparatorsPath
    when (val problem = scenes.problemOf(name)) {
        is SceneFileProblem.Unparsable -> ProjectMistake(path, place = "", "can't be read: ${problem.reason}")
        is SceneFileProblem.StateNotAnObject -> ProjectMistake(path, place = "", "the state of the Actor ${problem.actorId} isn't a JSON object written as a string.")
        null -> null
    }
}

private fun CommandContext.typeMistakes(project: ProjectModel): List<ProjectMistake> {
    val scopes = BlockScopes(this, project)
    return project.typesWithProjectBlocks.flatMap { mistakesIn(it, project, scopes) }
}

private fun CommandContext.mistakesIn(type: BlockTypeDefinition, project: ProjectModel, scopes: BlockScopes): List<ProjectMistake> = buildList {
    val isShared = type.name == ProjectCustomBlocks.TYPE_NAME
    val scope = scopes.of(type)
    val path = if (isShared) DefinitionPaths.PROJECT_BLOCKS_DIRECTORY else DefinitionPaths.definitionPath(type)
    fun check(place: String, rejection: Rejection?) {
        if (rejection != null) add(ProjectMistake(path, place, rejection.reason.englishWith(rejection.arguments), isNameMissing = rejection.reason.isMissingName))
    }
    type.parent?.let { check(" parent", validateNewParent(type.name, it, listOf(type), project.family) ?: validateKotlinProperties(type)) }
    if (type is ActorTypeDefinition && !isShared) {
        check("", validateSize(type.width ?: ActorAppearance().width, type.height ?: ActorAppearance().height))
        type.sprite?.ifEmpty { null }?.let { check(" sprite", validateSprite(it)) }
        check("", validateFamilyCustomBlocks(project.family, type.name))
        check(" interacts", validateInteractor(type, project.actorTypes))
    }
    type.properties.forEachIndexed { index, property -> check(" properties[$index]", validateProperty(property, type.properties.take(index), type.kind)) }
    val sharedNames = if (type is ActorTypeDefinition && !isShared) sharedCustomBlockNames() else emptyList()
    type.events.forEachIndexed { eventIndex, event ->
        val place = if (isShared) "/${event.name}.json" else " events[$eventIndex]"
        val otherNames = type.events.filterIndexed { index, other -> index != eventIndex && other.type.isCustomBlock }.mapNotNull { it.name } + sharedNames
        check(place, validateEvent(event.copy(blocks = emptyList()), scope, otherNames) ?: validateOneRoutinePerState(event, type.events.take(eventIndex), type.name))
        validateEachBlock(event, scope).forEachIndexed { index, rejection -> check("$place${if (isShared) " " else "."}blocks[$index]", rejection) }
    }
    (type as? ManagerTypeDefinition)?.texts?.forEachIndexed { index, text -> check(" texts[$index]", validateText(text, scope) ?: text.fontFile?.let(::validateFont)) }
}

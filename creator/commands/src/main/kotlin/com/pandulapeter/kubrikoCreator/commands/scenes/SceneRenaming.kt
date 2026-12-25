/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.scenes

import com.pandulapeter.kubrikoCreator.actors.NamedKind
import com.pandulapeter.kubrikoCreator.actors.SavedNames
import com.pandulapeter.kubrikoCreator.actors.renaming
import com.pandulapeter.kubrikoCreator.actors.withNames
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.FollowedPlaces
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.definitionsChangedBy
import com.pandulapeter.kubrikoCreator.commands.followInTypes
import com.pandulapeter.kubrikoCreator.commands.project.SetProjectSettings
import com.pandulapeter.kubrikoCreator.commands.savesGames
import com.pandulapeter.kubrikoCreator.commands.screenplay.markdownFollowing
import com.pandulapeter.kubrikoCreator.commands.screenplay.projectPathOf
import com.pandulapeter.kubrikoCreator.commands.typesChangedBy
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.context.handWrittenKotlin
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.GameSettings
import com.pandulapeter.kubrikoCreator.project.GradlePropertiesFile
import com.pandulapeter.kubrikoCreator.screenplay.PathMove
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Moves each Scene of [renamed] (each old name with its new one), leaving what names them ([followScenes]). It stops at
 * the first Scene that can't be moved, moving back the ones moved before it, so that nothing changes.
 *
 * @return The Scene that couldn't be moved, or null if every one was.
 * @throws IOException When a Scene's description couldn't be moved, or what saved games call them couldn't be written, with nothing changed either.
 */
@EditorMutation
internal suspend fun CommandContext.moveScenes(renamed: Map<String, String>): String? {
    val savesGames = savesGames()
    val notMoved = moveFiles(renamed, isNotedForSavedGames = savesGames)
    // No type may name the Scenes, while what saves the game always does.
    if (notMoved == null && savesGames) blockTypes?.regenerate()
    return notMoved
}

@EditorMutation
private suspend fun CommandContext.moveFiles(renamed: Map<String, String>, isNotedForSavedGames: Boolean): String? = withContext(ioDispatcher) {
    val moved = ArrayList<String>()
    fun moveBack() = moved.asReversed().forEach { scenes.move(renamed.getValue(it), it) }
    for ((oldName, newName) in renamed) {
        val isMoved = try {
            scenes.move(oldName, newName)
        } catch (exception: IOException) {
            moveBack()
            throw exception
        }
        if (!isMoved) {
            moveBack()
            return@withContext oldName
        }
        moved += oldName
    }
    if (isNotedForSavedGames) {
        try {
            savedNames.change { names -> renamed.entries.fold(names) { changed, (oldName, newName) -> changed.renamed(SavedNames.Kind.SCENE, oldName, newName, owner = null) } }
        } catch (exception: IOException) {
            moveBack()
            throw exception
        }
    }
    null
}

/**
 * Makes the goToScene Blocks and the game's first Scene naming a Scene of [renamed] (each old name with its new one) name
 * its new name, and says in the console which hand-written Kotlin files still name the old one; the types, the settings,
 * and the Kotlin are each gone through once, however many Scenes moved.
 *
 * @return What puts back those it changed as they were.
 */
@EditorMutation
internal suspend fun CommandContext.followScenes(renamed: Map<String, String>): List<Invocation<*>> {
    if (renamed.isEmpty()) return emptyList()
    val restoring = followInTypes(renaming(NamedKind.SCENE, renamed)) + listOfNotNull(followFirstScene(renamed))
    reportScenesNamedInCode(renamed)
    return restoring
}

/**
 * What names a Scene as one of [renamed]' keys, as it is once it names its value, what the Scene is called now.
 */
internal suspend fun CommandContext.placesNamingScenes(renamed: Map<String, String>): FollowedPlaces {
    if (renamed.isEmpty()) return FollowedPlaces()
    val renaming = renaming(NamedKind.SCENE, renamed)
    return withContext(ioDispatcher) {
        val firstScene = try {
            firstSceneSettings(project.rootDirectory)?.firstScene
        } catch (_: IOException) {
            null
        }
        FollowedPlaces(
            types = typesChangedBy { it.withNames(renaming) },
            definitions = definitionsChangedBy(renaming),
            markdown = markdownFollowing(renamed.map { (from, to) -> PathMove(projectPathOf(scenes.movedFileOf(to, from)), projectPathOf(scenes.fileOf(to))) }),
            firstScene = firstScene?.let(renamed::get),
        )
    }
}

/**
 * Says in the console which hand-written Kotlin files still name a Scene of [renamed], looking through each file once for
 * all of them.
 */
private suspend fun CommandContext.reportScenesNamedInCode(renamed: Map<String, String>) {
    val namesByPath = withContext(ioDispatcher) {
        handWrittenKotlin().mapValues { (_, text) -> quotedTexts(text).filter { it in renamed } }
    }
    renamed.forEach { (oldName, newName) ->
        namesByPath.filterValues { oldName in it }.keys.sorted().forEach { path ->
            report(ConsoleEntry.Status(CommandProblem.SCENE_NAMED_IN_CODE, isError = true, arguments = listOf(path, oldName, newName)))
        }
    }
}

/**
 * Every piece of [text] between two of its consecutive quotes: each string literal's content, among others, so that a
 * name is in it exactly when [text] holds the name in quotes.
 */
internal fun quotedTexts(text: String): Set<String> = text.split('"').drop(1).dropLast(1).toSet()

/**
 * Makes the game start from the Scene's new name if it starts from one of [renamed], saying so in the console if it can't.
 *
 * @return What makes it start from the old name again, or null if it starts from none of them.
 */
@EditorMutation
private suspend fun CommandContext.followFirstScene(renamed: Map<String, String>): Invocation<*>? {
    var firstScene: String? = null
    return try {
        withContext(ioDispatcher) {
            val settings = firstSceneSettings(project.rootDirectory) ?: return@withContext null
            val newName = renamed[settings.firstScene] ?: return@withContext null
            firstScene = settings.firstScene
            editing(listOf(GradlePropertiesFile.NAME)) {
                GameSettings.write(project.rootDirectory, settings.copy(firstScene = newName), listOf(GameSettings.FIRST_SCENE))
            }
            Invocation(SetProjectSettings, SetProjectSettings.Input(firstScene = settings.firstScene))
        }
    } catch (exception: IOException) {
        report(ConsoleEntry.Status(CommandProblem.FIRST_SCENE_NOT_FOLLOWED, isError = true, arguments = listOf(firstScene ?: renamed.keys.first(), exception.message ?: exception.toString())))
        null
    }
}

/**
 * The game's settings, if its build reads them and its first Scene is one it can read.
 */
internal fun firstSceneSettings(rootDirectory: File) = GameSettings.read(rootDirectory)?.takeIf { GameSettings.FIRST_SCENE !in it.invalidKeys }?.settings

/**
 * Why the Scene [name] couldn't be moved.
 */
internal fun sceneNotMoved(name: String) = Rejection(CommandProblem.SCENE_NOT_MOVED, name)

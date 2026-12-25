/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.actors.SavedNames
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.store.SavedNamesFile
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import java.io.File
import java.io.IOException

/**
 * Lets the games saved so far still be read once something they hold is called something else. Kubriko Creator's own building block;
 * not a tool.
 */
@OptIn(EditorMutation::class)
internal object RenameInSavedGames : WriteCommand<RenameInSavedGames.Input> {
    override val name = "rename_in_saved_games"
    override val description = ""
    override val inputSerializer: KSerializer<Input> = NotATool("RenameInSavedGames")

    override fun target(context: CommandContext, input: Input): CommandTarget? = null

    override fun validate(context: CommandContext, input: Input): Rejection? = null

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        context.renameInSavedGames(input)?.let { return Applied.failed(it) }
        context.blockTypes?.regenerate()
        return Applied(inverse = Invocation(RenameInSavedGames, input.reversed))
    }

    /**
     * @param owner The type declaring the Property, for one of those.
     */
    data class Input(
        val kind: SavedNames.Kind,
        val oldName: String,
        val newName: String,
        val owner: String? = null,
    ) {
        val reversed get() = copy(oldName = newName, newName = oldName)

        fun noted(names: SavedNames): SavedNames = names.renamed(kind, oldName, newName, owner)
    }
}

/**
 * Makes [change], which renames what [renamed] says, noting it for the games saved so far, if the game saves any. Nothing is left
 * noted of a change that fails, and undoing it notes the name it goes back to.
 */
internal suspend fun CommandContext.followedBySavedGames(renamed: RenameInSavedGames.Input, change: suspend () -> Applied): Applied {
    if (!savesGames()) return change()
    return notingInSavedGames(note = renamed::noted, takeBack = renamed.reversed::noted, undone = Invocation(RenameInSavedGames, renamed.reversed), change)
}

/**
 * Makes [change] once [note] is made in what saved games call the project's things, which [takeBack] undoes if the change fails, and
 * [undone] with the change once it is undone.
 */
internal suspend fun CommandContext.notingInSavedGames(note: (SavedNames) -> SavedNames, takeBack: (SavedNames) -> SavedNames, undone: Invocation<*>, change: suspend () -> Applied): Applied {
    changeSavedNames(note)?.let { return Applied.failed(it) }
    val applied = try {
        change()
    } catch (exception: Exception) {
        withContext(NonCancellable) { changeSavedNames(takeBack) }
        throw exception
    }
    if (applied.failure != null) {
        changeSavedNames(takeBack)
        return applied
    }
    return applied.copy(inverse = applied.inverse?.thenRestoring(listOf(undone)))
}

/**
 * Notes that each sound or music file of [renames] (from `composeResources`) moved to its value, for the games saved so far, if the game
 * saves any, saying in the console when it couldn't.
 *
 * @return What notes that they moved back.
 */
internal suspend fun CommandContext.followInSavedGames(renames: Map<String, String>): List<Invocation<*>> {
    val renamed = renames.filterKeys { ResourceKind.of(it) == ResourceKind.SOUND || ResourceKind.of(it) == ResourceKind.MUSIC }
        .map { (from, to) -> RenameInSavedGames.Input(SavedNames.Kind.FILE, from, to) }
    if (renamed.isEmpty() || !savesGames()) return emptyList()
    val noted = renamed.takeWhile { input ->
        val problem = renameInSavedGames(input)
        if (problem != null) report(ConsoleEntry.Status(problem.reason, isError = true, arguments = problem.arguments))
        problem == null
    }
    blockTypes?.regenerate()
    return noted.asReversed().map { Invocation(RenameInSavedGames, it.reversed) }
}

/**
 * Whether the game saves its progress, which it does through a generated class only then there.
 */
internal suspend fun CommandContext.savesGames(): Boolean {
    val location = blockTypes?.codeLocation ?: return false
    return withContext(ioDispatcher) { File(project.rootDirectory, "${location.directoryOf(ActorTypeCodeGenerator.GENERATED_PACKAGE)}/${GeneratedNames.PROGRESS}.kt").isFile }
}

/**
 * Notes [renamed], returning why it couldn't be, with nothing changed.
 */
private suspend fun CommandContext.renameInSavedGames(renamed: RenameInSavedGames.Input): Rejection? =
    changeSavedNames(renamed::noted)

/**
 * Makes [change] to what saved games call the project's things, or returns why it can't be written.
 */
@OptIn(EditorMutation::class)
internal suspend fun CommandContext.changeSavedNames(change: (SavedNames) -> SavedNames): Rejection? = withContext(ioDispatcher) {
    try {
        savedNames.change(change)
        null
    } catch (exception: IOException) {
        Rejection(CommandProblem.KOTLIN_BODY_NOT_WRITTEN, SavedNamesFile.FILE, exception.message ?: exception.toString())
    }
}

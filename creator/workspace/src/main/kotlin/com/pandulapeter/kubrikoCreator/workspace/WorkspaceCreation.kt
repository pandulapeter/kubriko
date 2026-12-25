/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BeatNaming
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.Storylines
import com.pandulapeter.kubrikoCreator.actors.asNew
import com.pandulapeter.kubrikoCreator.code.FileNaming
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.code.CreateFile
import com.pandulapeter.kubrikoCreator.commands.code.RenameFile
import com.pandulapeter.kubrikoCreator.commands.managerTypes.CreateManagerType
import com.pandulapeter.kubrikoCreator.commands.scenes.CreateScene
import com.pandulapeter.kubrikoCreator.commands.scenes.DuplicateScene
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreateDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreatePage
import com.pandulapeter.kubrikoCreator.commands.screenplay.MoveDocument
import com.pandulapeter.kubrikoCreator.screenplay.DocumentNaming

/**
 * Creates what the sidebar names in place, each through its command, and shows it once it exists; moves a document so
 * that it stays shown wherever it goes.
 */
public class WorkspaceCreation internal constructor(
    private val commands: CommandExecutor,
    private val selection: SelectionController,
) {

    /**
     * Creates an empty Actor type and selects it, closing the Scene shown.
     *
     * @return Why [name] can't be used, or null if the Actor type is being created.
     */
    public fun createActorType(name: String): Rejection? = commands.dispatchIfValid(Invocation(CreateActorType, ActorTypeDefinition(name = name))) { selection.selectType(name) }

    /**
     * Creates an empty Manager type and selects it, closing the Scene shown.
     *
     * @return Why [name] can't be used, or null if the Manager type is being created.
     */
    public fun createManagerType(name: String): Rejection? = commands.dispatchIfValid(Invocation(CreateManagerType, ManagerTypeDefinition(name = name))) { selection.selectType(name) }

    /**
     * Creates a Manager type with a first beat, which makes it a storyline, and shows it among them, closing the Scene shown.
     *
     * @return Why [name] can't be used, or null if the storyline is being created.
     */
    public fun createStoryline(name: String): Rejection? {
        val takenNames = Storylines.beatNamesOf(commands.context.blockTypes?.types?.value.orEmpty())
        val firstBeat = EventDefinition(EventType.BEAT, name = BeatNaming.freeName(BeatNaming.DEFAULT_NAME, takenNames))
        return commands.dispatchIfValid(Invocation(CreateManagerType, ManagerTypeDefinition(name = name, events = listOf(firstBeat)))) { selection.openStory(name) }
    }

    /**
     * Copies the type [name] as it is into the same folder, and selects the copy, closing the Scene shown. The Blocks of the copy
     * go on naming what the original's do, the original itself included. Only one Actor type of a game can interact with
     * what Actors offer, so the copy of that one doesn't. A copy that is refused is reported.
     *
     * @param onCreated Given the copy's name once it is selected, which it isn't when the user went on to something else
     *   ([ifAwaited]).
     */
    public fun duplicateType(name: String, onCreated: (copyName: String) -> Unit): Unit = selection.leaving {
        // Only now, since leaving the type applies what was still being typed into it.
        commands.context.blockTypes?.get(name)?.let { definition ->
            val copyName = freeTypeNameFor(name)
            val invocation = when (val copy = definition.asNew()) {
                is ActorTypeDefinition -> Invocation(CreateActorType, copy.copy(name = copyName, interacts = null))
                is ManagerTypeDefinition -> Invocation(CreateManagerType, copy.copy(name = copyName))
            }
            commands.dispatch(
                invocation = invocation,
                onSuccess = ifAwaited {
                    selection.selectType(copyName)
                    onCreated(copyName)
                },
            )
        }
    }

    private fun freeTypeNameFor(name: String): String {
        val takenNames = commands.context.blockTypes?.takenNames.orEmpty() + commands.context.handWrittenActorTypes.typeIds
        return freeCopyName(name, TYPE_COPY_SUFFIX, numberSeparator = "") { copy -> takenNames.any { it.equals(copy, ignoreCase = true) } }
    }

    /**
     * Creates an empty Scene.
     *
     * @return Why [name] can't be used, or null if the Scene is being created.
     */
    public fun createScene(name: String): Rejection? = commands.dispatchIfValid(Invocation(CreateScene, CreateScene.Input(name)))

    /**
     * Copies the Scene [name] with its description into the same folder. The copy isn't shown, as a new Scene isn't, and
     * one that is refused is reported.
     *
     * @param onCreated Given the copy's name once there is one, unless the user went on to something else ([ifAwaited]).
     */
    public fun duplicateScene(name: String, onCreated: (copyName: String) -> Unit) {
        // What was just done in the Scene shown may still wait to be applied.
        if (selection.current.value == WorkspaceSelection.Scene(name)) selection.openEdits.commitAll()
        val takenNames = commands.context.scenes.names()
        val copyName = freeCopyName(name, SCENE_COPY_SUFFIX, numberSeparator = "-") { copy -> takenNames.any { it.equals(copy, ignoreCase = true) } }
        commands.dispatch(Invocation(DuplicateScene, DuplicateScene.Input(name, copyName)), onSuccess = ifAwaited { onCreated(copyName) })
    }

    /**
     * [show] for a copy asked for now, doing nothing if something else is shown once there is one, as behind an AI's change: the
     * user is doing something else by then, and would have the focus taken from it.
     */
    private fun ifAwaited(show: () -> Unit): () -> Unit {
        val shown = selection.current.value
        return { if (selection.current.value == shown) show() }
    }

    /**
     * Creates a page of the screenplay titled after its name, and shows it.
     *
     * @return Why [name] can't be used, or null if the page is being created.
     */
    public fun createPage(name: String): Rejection? =
        commands.dispatchIfValid(Invocation(CreatePage, CreatePage.Input(name, "# ${name.substringAfterLast('/')}\n"))) { selection.openPage(name) }

    /**
     * Creates a document called [name] (which may name folders too, as `notes/combat`) in [folder] (an empty string for
     * the project's root), titled after its name, and shows it.
     *
     * @return Why [name] can't be used, or null if the document is being created.
     */
    public fun createDocument(folder: String, name: String): Rejection? {
        val path = DocumentNaming.pathOf(folder, name)
        return commands.dispatchIfValid(Invocation(CreateDocument, CreateDocument.Input(path, "# ${DocumentNaming.nameOf(path)}\n"))) { selection.openDocument(path) }
    }

    /**
     * Moves the document at [path] to [newPath], showing it there if it was shown, since the move takes its old path
     * away (which closes what shows it) before the move's result comes back.
     *
     * @return Why it can't be moved there, or null if it is being moved.
     */
    public fun moveDocument(path: String, newPath: String): Rejection? {
        val wasShown = selection.current.value == WorkspaceSelection.Document(path)
        return commands.dispatchIfValid(Invocation(MoveDocument, MoveDocument.Input(path, newPath))) { if (wasShown) selection.openDocument(newPath) }
    }

    /**
     * Creates a Kotlin file called [name] (`.kt` added unless it has it, folders in it too) in [folder] of the project, whose
     * package is [packageName], and opens it in the code editor.
     *
     * @return Why it can't be called that, or null if it is being created.
     */
    public fun createKotlinFile(folder: String, packageName: String, name: String): Rejection? {
        FileNaming.kotlinFolderProblemOf(name)?.let { return Rejection(it) }
        return create(FileNaming.kotlinPathOf(folder, name), FileNaming.kotlinTextOf(packageName, name))
    }

    /**
     * Creates an empty text file called [name], folders in it too, in [folder] of the project, and opens it in the code editor.
     *
     * @return Why it can't be called that, or null if it is being created.
     */
    public fun createFile(folder: String, name: String): Rejection? = create(FileNaming.pathOf(folder, name), text = "")

    /**
     * Calls the file at [path] [newName], a Kotlin file staying one. The code editor follows it.
     *
     * @return Why it can't be called that, or null if it is being renamed.
     */
    public fun renameFile(path: String, newName: String): Rejection? = commands.dispatchIfValid(Invocation(RenameFile, RenameFile.Input(path, FileNaming.renamedPathOf(path, newName))))

    private fun create(path: String, text: String) = commands.dispatchIfValid(Invocation(CreateFile, CreateFile.Input(path, text))) { selection.openCode(path) }

    private companion object {
        const val TYPE_COPY_SUFFIX = "Copy"
        const val SCENE_COPY_SUFFIX = "-copy"
    }
}

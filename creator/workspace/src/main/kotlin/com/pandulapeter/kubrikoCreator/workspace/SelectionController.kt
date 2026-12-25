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
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypesController
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneEditingController
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneEditingState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The only place that pairs selecting a type with closing the Scene shown, and opening a Scene, a page, or a document with deselecting
 * the rest, so that the workspace's center shows one of them at most.
 *
 * @param sceneOf The Scene file of the given name, or null if there is none.
 */
public class SelectionController internal constructor(
    private val blockTypes: BlockTypesController?,
    private val sceneEditing: SceneEditingController,
    private val sceneOf: (name: String) -> ProjectResource?,
    scope: CoroutineScope,
) {
    private val openText = MutableStateFlow<WorkspaceSelection?>(null)
    private val _revealed = MutableStateFlow<Reveal?>(null)

    /**
     * The place the center lights up in what it shows, if one was asked for, until something else is shown.
     */
    public val revealed: StateFlow<Reveal?> = _revealed.asStateFlow()

    /**
     * What the user is changing on the screen that isn't applied yet, which leaving what the center shows applies first.
     */
    public val openEdits: OpenEdits = OpenEdits()

    /**
     * What is asked before the center shows something else, the project closes, or Creator quits, while what it shows
     * holds changes not saved yet (the sprite editor's): it calls the given continuation once they are saved or
     * discarded, or never when the user stays. Null while there is nothing to ask about.
     */
    public var leaveGuard: ((proceed: () -> Unit) -> Unit)? = null

    /**
     * Whether leaving what the center shows would ask first ([leaveGuard], [openEdits]), so that following the AI's steps
     * doesn't.
     */
    public val isLeaveGuarded: Boolean get() = leaveGuard != null || openEdits.asksBeforeLeaving

    /**
     * Runs [proceed] once leaving what the center shows is fine: at once, or after the [openEdits] were applied and
     * [leaveGuard] asked.
     */
    public fun leaving(proceed: () -> Unit): Unit = openEdits.leave { leaveGuard?.invoke(proceed) ?: proceed() }

    /**
     * One value for the center, the sidebar highlight, and the AI panel. A shown Scene wins over a type name left behind.
     */
    public val current: StateFlow<WorkspaceSelection> = combine(blockTypes?.selectedName ?: flowOf(null), sceneEditing.state, openText, ::selectionOf)
        .stateIn(scope, SharingStarted.Eagerly, selectionNow())

    init {
        // The center can change without this controller (a deleted type deselects itself), and a place left behind
        // would light up again when its type or Scene is shown next. What is shown now is asked about, since current tells of
        // it a moment late, when a place may have been asked for in what was opened since.
        scope.launch { current.collect { if (_revealed.value?.place?.isIn(selectionNow()) == false) _revealed.value = null } }
    }

    /**
     * Whether there is a type called [name] for [selectType] to show.
     */
    public fun hasType(name: String): Boolean = blockTypes?.get(name) != null

    /**
     * Where the Event called [event] is among those of the type [type], or null if there is no such Event.
     */
    public fun eventIndexOf(type: String, event: String): Int? = blockTypes?.get(type)?.events?.indexOfFirst { it.name == event }?.takeIf { it >= 0 }

    /**
     * Whether there is a Scene called [name] for [openScene] to show.
     */
    public fun hasScene(name: String): Boolean = sceneOf(name) != null

    /**
     * Shows [selection], returning false, with nothing changed, for a type or a Scene that is gone.
     */
    public fun show(selection: WorkspaceSelection): Boolean {
        when (selection) {
            is WorkspaceSelection.BlockType -> return selectType(selection.name)
            is WorkspaceSelection.Scene -> return openScene(selection.name)
            is WorkspaceSelection.Page -> openPage(selection.name)
            is WorkspaceSelection.Document -> openDocument(selection.path)
            is WorkspaceSelection.Code -> openCode(selection.path)
            is WorkspaceSelection.Sprite -> openSprite(selection.path)
            WorkspaceSelection.CustomEvents -> openCustomEvents()
            WorkspaceSelection.Cast -> openCast()
            WorkspaceSelection.Story -> openStory()
            WorkspaceSelection.GameMap -> openGameMap()
            WorkspaceSelection.None -> clear()
        }
        return true
    }

    /**
     * Shows the type [name], closing the Scene shown, and lights up [place] in it, if given.
     *
     * @return False, changing nothing, when there is no such type.
     */
    public fun selectType(name: String, place: RevealedPlace.InType? = null): Boolean {
        if (blockTypes?.get(name) == null) return false
        leaving {
            sceneEditing.close()
            openText.value = null
            blockTypes.select(name)
            _revealed.value = place?.takeIf { it.type == name }?.let(::Reveal)
        }
        return true
    }

    /**
     * Shows the Scene [name] unless it is shown already, deselecting the type, and lights up the Actors of [actorIds] in
     * it, if any.
     *
     * @return False, changing nothing, when there is no such Scene file.
     */
    public fun openScene(name: String, actorIds: List<String> = emptyList()): Boolean {
        val scene = sceneOf(name) ?: return false
        val reveal = actorIds.takeIf { it.isNotEmpty() }?.let { Reveal(RevealedPlace.InScene(name, it)) }
        if (sceneEditing.state.value.sceneName == name) {
            _revealed.value = reveal
            return true
        }
        leaving {
            blockTypes?.select(null)
            openText.value = null
            sceneEditing.open(scene)
            _revealed.value = reveal
        }
        return true
    }

    /**
     * Shows the page [name] of the screenplay, closing the Scene and deselecting the type.
     */
    public fun openPage(name: String): Unit = openText(WorkspaceSelection.Page(name))

    /**
     * Shows the document at [path] in the page editor, closing the Scene and deselecting the type.
     */
    public fun openDocument(path: String): Unit = openText(WorkspaceSelection.Document(path))

    /**
     * Shows the text file at [path] in the code editor, closing the Scene and deselecting the type, with the caret in [line]
     * and [column] of it, if given.
     */
    public fun openCode(path: String, line: Int? = null, column: Int? = null): Unit =
        openRevealing(WorkspaceSelection.Code(path), line?.let { Reveal(RevealedPlace.InCode(path, it, column)) })

    /**
     * Shows the sprite at [path] (from `composeResources`) in the sprite editor, closing the Scene and deselecting the type.
     */
    public fun openSprite(path: String): Unit = openText(WorkspaceSelection.Sprite(path))

    /**
     * Shows the sprite at [newPath] in place of the one at [path], where its file was moved ([followMoved]).
     */
    public fun followSprite(path: String, newPath: String): Unit = followMoved(WorkspaceSelection.Sprite(path), WorkspaceSelection.Sprite(newPath))

    /**
     * Shows the page, document, or sprite [to] in place of [from], where its file was moved, if that is shown, without
     * leaving it: it is the same one, whose changes stay, and could no longer be saved where it was.
     */
    public fun followMoved(from: WorkspaceSelection, to: WorkspaceSelection) {
        if (openText.value == from) openText.value = to
    }

    /**
     * Shows nothing in place of the page or document [gone], if that is shown, unless what was typed into it isn't saved: it
     * stays then, for its editor to offer that.
     */
    public fun closeGone(gone: WorkspaceSelection) {
        if (openText.value == gone && !isLeaveGuarded) clear()
    }

    /**
     * Shows nothing in place of the sprite at [path], if that is shown, without asking the [leaveGuard], which is let go
     * of: the sprite is gone, so there is nothing its changes could be saved to.
     */
    public fun closeGoneSprite(path: String) {
        if (openText.value != WorkspaceSelection.Sprite(path)) return
        leaveGuard = null
        openText.value = null
    }

    /**
     * Shows the Game map, closing the Scene and deselecting the type.
     */
    public fun openGameMap(): Unit = openText(WorkspaceSelection.GameMap)

    /**
     * Shows the project's custom Events, closing the Scene and deselecting the type, and the custom Event [name] among
     * them, if given.
     */
    public fun openCustomEvents(name: String? = null): Unit = openRevealing(WorkspaceSelection.CustomEvents, name?.let { Reveal(RevealedPlace.CustomEvent(it)) })

    /**
     * Shows the project's cast, closing the Scene and deselecting the type, and the member [name] of it, if given.
     */
    public fun openCast(name: String? = null): Unit = openRevealing(WorkspaceSelection.Cast, name?.let { Reveal(RevealedPlace.CastMember(it)) })

    /**
     * Shows the game's storylines, closing the Scene and deselecting the type, and the [storyline] among them, or its
     * [beat], if given.
     */
    public fun openStory(storyline: String? = null, beat: String? = null): Unit = openRevealing(WorkspaceSelection.Story, storyline?.let { Reveal(RevealedPlace.Storyline(it, beat)) })

    private fun openRevealing(selection: WorkspaceSelection, reveal: Reveal?) {
        if (current.value == selection) {
            _revealed.value = reveal
            return
        }
        leaving {
            sceneEditing.close()
            blockTypes?.select(null)
            openText.value = selection
            _revealed.value = reveal
        }
    }

    /**
     * Shows nothing: closes the Scene and deselects the type.
     */
    public fun clear(): Unit = leaving {
        sceneEditing.close()
        blockTypes?.select(null)
        openText.value = null
        _revealed.value = null
    }

    private fun openText(selection: WorkspaceSelection) {
        if (current.value == selection) return
        leaving {
            sceneEditing.close()
            blockTypes?.select(null)
            openText.value = selection
            _revealed.value = null
        }
    }

    private fun selectionNow() = selectionOf(blockTypes?.selectedName?.value, sceneEditing.state.value, openText.value)

    private fun selectionOf(selectedName: String?, state: SceneEditingState, text: WorkspaceSelection?): WorkspaceSelection =
        state.sceneName?.let(WorkspaceSelection::Scene) ?: text ?: selectedName?.let(WorkspaceSelection::BlockType) ?: WorkspaceSelection.None

    private fun RevealedPlace.isIn(selection: WorkspaceSelection) = when (this) {
        is RevealedPlace.InType -> selection == WorkspaceSelection.BlockType(type)
        is RevealedPlace.InScene -> selection == WorkspaceSelection.Scene(scene)
        is RevealedPlace.CustomEvent -> selection == WorkspaceSelection.CustomEvents
        is RevealedPlace.CastMember -> selection == WorkspaceSelection.Cast
        is RevealedPlace.Storyline -> selection == WorkspaceSelection.Story
        is RevealedPlace.InCode -> selection == WorkspaceSelection.Code(path)
    }
}

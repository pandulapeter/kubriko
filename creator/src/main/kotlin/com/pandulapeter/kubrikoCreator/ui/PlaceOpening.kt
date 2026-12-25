/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.code.CodeLanguage
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.targetOf
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.screenplay.Mention
import com.pandulapeter.kubrikoCreator.workspace.RevealedPlace
import com.pandulapeter.kubrikoCreator.workspace.SelectionController

/**
 * Goes to a place of the project in the editor, lighting it up there, from anything that names one. Every function
 * changes nothing and returns false for a place that is gone or that the editor has no view of.
 *
 * @param selection What the center shows, or null for an opener that goes nowhere, as in a preview or a test.
 * @param codeLocation Where the code of the project's types is generated, or null for a project without them.
 * @param onOpenGameSettings Opens the game's settings, which the center has no view of.
 */
@Stable
internal class PlaceOpening(
    private val selection: SelectionController? = null,
    private val codeLocation: GeneratedCodeLocation? = null,
    private val onOpenGameSettings: () -> Unit = {},
) {
    /**
     * Whether [open] has somewhere to go for [target], for a row to tell whether it can be clicked.
     */
    fun canOpen(target: CommandTarget?): Boolean = selection != null && when (target) {
        is CommandTarget.BlockType -> selection.hasType(target.name)
        is CommandTarget.Scene -> selection.hasScene(target.name)
        is CommandTarget.SceneDescription -> selection.hasScene(target.name)
        is CommandTarget.Page, is CommandTarget.Document, is CommandTarget.CustomEvent, is CommandTarget.CastMember -> true
        is CommandTarget.File -> editableSpriteAt(target.path) != null || targetAt(target.path)?.let(::canOpen) == true || isCode(target.path)
        CommandTarget.VersionControl, CommandTarget.Game, CommandTarget.Project, null -> false
    }

    fun open(target: CommandTarget): Boolean {
        if (selection == null || !canOpen(target)) return false
        when (target) {
            is CommandTarget.BlockType -> selection.selectType(target.name, RevealedPlace.InType(target.name, target.eventIndex, target.blockIndex))
            is CommandTarget.Scene -> selection.openScene(target.name, target.actorIds)
            is CommandTarget.SceneDescription -> selection.openScene(target.name)
            is CommandTarget.Page -> selection.openPage(target.name)
            is CommandTarget.Document -> selection.openDocument(target.path)
            is CommandTarget.CustomEvent -> selection.openCustomEvents(target.name)
            is CommandTarget.CastMember -> selection.openCast(target.name)
            is CommandTarget.File -> openPath(target.path)
            CommandTarget.VersionControl, CommandTarget.Game, CommandTarget.Project -> Unit
        }
        return true
    }

    fun open(place: RelationPlace): Boolean = selection?.open(place) == true

    /**
     * Whether [openCast] has somewhere to go.
     */
    val canOpenCast: Boolean get() = selection != null

    /**
     * Goes to the cast as a whole, rather than to one of its members.
     */
    fun openCast(): Boolean {
        selection?.openCast()
        return selection != null
    }

    /**
     * Whether [openStory] has somewhere to go.
     */
    val canOpenStory: Boolean get() = selection != null

    /**
     * Goes to the Story overview, and the [storyline] in it, or its [beat], if given.
     */
    fun openStory(storyline: String? = null, beat: String? = null): Boolean {
        selection?.openStory(storyline, beat)
        return selection != null
    }

    fun open(place: HealthFindingPlace): Boolean = when (place) {
        is HealthFindingPlace.Type -> open(CommandTarget.BlockType(place.name))
        is HealthFindingPlace.Scene -> open(CommandTarget.Scene(place.name))
        is HealthFindingPlace.Page -> open(CommandTarget.Page(place.name))
        is HealthFindingPlace.CustomEvent -> open(CommandTarget.CustomEvent(place.name))
        is HealthFindingPlace.CastMember -> open(CommandTarget.CastMember(place.name))
        is HealthFindingPlace.Conversation -> open(CommandTarget.BlockType(Conversations.TYPE_NAME, eventIndex = selection?.eventIndexOf(Conversations.TYPE_NAME, place.name)))
        HealthFindingPlace.GameSettings -> (selection != null).also { if (it) onOpenGameSettings() }
    }

    /**
     * Goes to the Event, Block, or Scene [finding] is at, to the Property it is about, or else to where it is fixed.
     */
    fun open(finding: HealthFinding): Boolean =
        finding.place?.let { open(it) } == true || (finding.subject as? RelationSubject.Property)?.let { open(it) } == true || finding.owner?.let { open(it) } == true

    private fun open(property: RelationSubject.Property): Boolean =
        selection?.selectType(property.owner, RevealedPlace.InType(property.owner, property = property.name)) == true

    /**
     * Opens what the file at [path], a path from the project's root, holds: a type (by its definition or its generated
     * code), a Scene, a page, a document, a sprite, a custom Event, a member of the cast, a conversation or custom Block the
     * project's types share, or any other text.
     */
    fun openPath(path: String): Boolean {
        val sprite = editableSpriteAt(path) ?: return targetAt(path)?.let { open(it) } == true || openCode(path)
        selection?.openSprite(sprite)
        return selection != null
    }

    /**
     * Opens the file at [path], a path from the project's root, in the code editor, at [line] if given, unless it isn't known
     * to be text.
     */
    fun openCode(path: String, line: Int? = null): Boolean = selection?.openInCode(path, line) == true

    private fun targetAt(path: String): CommandTarget? {
        codeLocation?.typeGeneratedInto(path)?.let { type -> return CommandTarget.BlockType(type) }
        val name = path.substringAfterLast('/').substringBeforeLast('.')
        DefinitionKinds.all.firstOrNull { if (it.hasFolders) it.holds(path) && path.endsWith(".json") else it.pathOf(name) == path }?.let { kind -> return targetOf(kind, name) }
        return when (val mention = Mention.of(path)) {
            is Mention.ActorType -> CommandTarget.BlockType(mention.name)
            is Mention.ManagerType -> CommandTarget.BlockType(mention.name)
            is Mention.Scene -> CommandTarget.Scene(mention.name)
            is Mention.Page -> CommandTarget.Page(mention.name)
            is Mention.Document -> CommandTarget.Document(mention.path)
            is Mention.Sprite, is Mention.Audio, is Mention.Kotlin, is Mention.OtherFile -> null
        }
    }
}

/**
 * Goes to places of the project, where the workspace provides it; nowhere elsewhere.
 */
internal val LocalPlaceOpening = staticCompositionLocalOf { PlaceOpening() }

/**
 * The [LocalPlaceOpening] of the project whose generated code is at [codeLocation].
 */
@Composable
internal fun rememberPlaceOpening(selection: SelectionController, codeLocation: GeneratedCodeLocation?, onOpenGameSettings: () -> Unit): PlaceOpening {
    val currentOnOpenGameSettings by rememberUpdatedState(onOpenGameSettings)
    return remember(selection, codeLocation) { PlaceOpening(selection, codeLocation) { currentOnOpenGameSettings() } }
}

/**
 * The path from `composeResources` of the sprite at [path], a path from the project's root, if it is one the sprite editor
 * opens.
 */
internal fun editableSpriteAt(path: String): String? = ResourceKind.pathFromComposeResources(path)?.takeIf { ResourceKind.of(it) == ResourceKind.SPRITE }

/**
 * Shows the file at [path], a path from the project's root, in the code editor, at [line] and [column] if given, unless it isn't
 * known to be text ([isCode]).
 */
internal fun SelectionController.openInCode(path: String, line: Int? = null, column: Int? = null): Boolean =
    isCode(path).also { if (it) openCode(path, line, column) }

/**
 * Whether the file at [path] opens in the code editor.
 */
internal fun isCode(path: String): Boolean = CodeLanguage.of(path) != null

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

import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.SearchHit
import com.pandulapeter.kubrikoCreator.context.Usage
import com.pandulapeter.kubrikoCreator.context.UsagePlace
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.scenes.SceneStore
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import com.pandulapeter.kubrikoCreator.workspace.RevealedPlace
import com.pandulapeter.kubrikoCreator.workspace.SelectionController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Shows where [usage] is, lit up: the Event or Block of a type, a Manager type for its texts and Kotlin UI, a Scene with
 * its Actors of [actorIds] selected, a page or document, a hand-written Kotlin or other text file, or a sprite.
 *
 * @return Whether it showed it: false for a type or Scene that is gone since the usage was read, and for a place the
 *   center has no view of (sounds and music, the game's settings), which the caller opens its own
 *   way, if at all.
 */
internal fun SelectionController.open(usage: Usage, actorIds: List<String> = emptyList()): Boolean = open(usage.place, actorIds)

/**
 * Shows [place] as [open] shows a usage's.
 */
internal fun SelectionController.open(place: UsagePlace, actorIds: List<String> = emptyList()): Boolean = when (place) {
    is UsagePlace.InModel -> open(place.place, actorIds)
    is UsagePlace.Markdown -> true.also { PageNaming.nameOf(place.path)?.let(::openPage) ?: openDocument(place.path) }
    is UsagePlace.ResourceFile -> (ResourceKind.of(place.path) == ResourceKind.SPRITE).also { isSprite -> if (isSprite) openSprite(place.path) }
    is UsagePlace.KotlinFile -> openInCode(place.path)
    is UsagePlace.TextFile -> openInCode(place.path)
    UsagePlace.GameSettings -> false
}

/**
 * Shows where [hit] is, a hand-written Kotlin or other text file's at its line.
 */
internal fun SelectionController.open(hit: SearchHit) {
    when (val place = hit.place) {
        is UsagePlace.KotlinFile -> openInCode(place.path, hit.line)
        is UsagePlace.TextFile -> openInCode(place.path, hit.line)
        else -> open(place)
    }
}

/**
 * Shows [place], lit up, with the Actors of [actorIds] selected in a Scene, returning false when its type or Scene is gone.
 */
internal fun SelectionController.open(place: RelationPlace, actorIds: List<String> = emptyList()): Boolean = when (place) {
    is RelationPlace.Type -> selectType(place.name, RevealedPlace.InType(place.name, place.eventIndex, place.blockIndex))
    is RelationPlace.Text -> selectType(place.manager, RevealedPlace.InType(place.manager))
    is RelationPlace.KotlinUi -> selectType(place.manager, RevealedPlace.InType(place.manager))
    is RelationPlace.CustomEvent -> true.also { openCustomEvents(place.name) }
    is RelationPlace.CastMember -> true.also { openCast(place.name) }
    is RelationPlace.Scene -> openScene(place.name, actorIds)
}

/**
 * Goes to where [usage] is, wherever it can be shown ([canBeShown]): in the center ([open]), with the Actors of the
 * type, or the member of the cast, it is about selected in a Scene placing them (a folder delete's usages each name a type in the folder), a hand-written Kotlin file in the code editor, and the game's
 * settings through [onOpenGameSettings]. Reads the Scene off the main thread.
 */
internal suspend fun SelectionController.goTo(usage: Usage, scenes: SceneStore, onOpenGameSettings: () -> Unit) {
    val scene = ((usage.place as? UsagePlace.InModel)?.place as? RelationPlace.Scene)?.name
    val subject = usage.subject
    val actorIds = if (scene != null && (subject is RelationSubject.Type || subject is RelationSubject.CastMember)) {
        val isMeant = { actor: SceneActorEntry -> if (subject is RelationSubject.Type) actor.typeId == subject.name else SceneDocument.castMemberOf(actor.state) == (subject as RelationSubject.CastMember).name }
        withContext(Dispatchers.IO) { scenes.actors(scene)?.filter(isMeant)?.map { it.id }?.filter { it.isNotEmpty() } }.orEmpty()
    } else {
        emptyList()
    }
    if (open(usage, actorIds)) return
    if (usage.place == UsagePlace.GameSettings) onOpenGameSettings()
}

/**
 * Whether [goTo] has somewhere to go for this usage: everywhere but a sound or music file, which Kubriko Creator has no
 * view of and names only by its path from `composeResources`.
 */
internal val Usage.canBeShown: Boolean get() = (place as? UsagePlace.ResourceFile)?.let { ResourceKind.of(it.path) == ResourceKind.SPRITE } ?: true

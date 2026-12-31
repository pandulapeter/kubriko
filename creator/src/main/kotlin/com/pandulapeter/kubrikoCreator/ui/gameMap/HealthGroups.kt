/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.gameMap

import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.ui.HealthFindingPlace
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.owner
import com.pandulapeter.kubrikoCreator.ui.search.shownName
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.ic_actor_type
import kubriko.creator.generated.resources.ic_cast
import kubriko.creator.generated.resources.ic_code
import kubriko.creator.generated.resources.ic_conversation
import kubriko.creator.generated.resources.ic_manager_type
import kubriko.creator.generated.resources.ic_music
import kubriko.creator.generated.resources.ic_page
import kubriko.creator.generated.resources.ic_scene
import kubriko.creator.generated.resources.ic_send
import kubriko.creator.generated.resources.ic_settings
import kubriko.creator.generated.resources.ic_sound
import org.jetbrains.compose.resources.DrawableResource

/**
 * What findings are about, in the order the map groups them: the game itself first, then as the sidebar lists the project.
 */
internal enum class HealthOwnerKind(val icon: DrawableResource, val accent: Accent) {
    GAME(Res.drawable.ic_settings, Accent.EVENT),
    PAGE(Res.drawable.ic_page, Accent.SCREENPLAY),
    ACTOR_TYPE(Res.drawable.ic_actor_type, Accent.CAST),
    MANAGER_TYPE(Res.drawable.ic_manager_type, Accent.CREW),
    SCENE(Res.drawable.ic_scene, Accent.SCENE),
    CUSTOM_EVENT(Res.drawable.ic_send, Accent.EVENT),
    CAST_MEMBER(Res.drawable.ic_cast, Accent.CAST),
    CONVERSATION(Res.drawable.ic_conversation, Accent.EVENT),
    SOUND(Res.drawable.ic_sound, Accent.AUDIO),
    MUSIC(Res.drawable.ic_music, Accent.AUDIO),
    IMAGE(Res.drawable.ic_page, Accent.CODE),
    KOTLIN(Res.drawable.ic_code, Accent.CODE),
}

/**
 * The findings about one part of the game, the one called [name] of its [kind].
 */
internal data class HealthGroup(
    val kind: HealthOwnerKind,
    val name: String,
    val findings: List<HealthFinding>,
) {
    /**
     * Where the group's findings are fixed, or null where nothing is.
     */
    val owner: HealthFindingPlace? get() = findings.first().owner
}

/**
 * [findings] by what they are about, each group's in their own order.
 *
 * @param managerTypes The names of the Manager types, which a finding doesn't tell from Actor types.
 */
internal fun healthGroupsOf(findings: List<HealthFinding>, managerTypes: Set<String>): List<HealthGroup> = findings
    .groupBy { it.ownerKind(managerTypes) to it.ownerName }
    .map { (owner, ofOwner) -> HealthGroup(owner.first, owner.second, ofOwner) }
    .sortedWith(compareBy(HealthGroup::kind).thenBy(String.CASE_INSENSITIVE_ORDER, HealthGroup::name))

private fun HealthFinding.ownerKind(managerTypes: Set<String>) = when (val owner = owner) {
    HealthFindingPlace.GameSettings -> HealthOwnerKind.GAME
    is HealthFindingPlace.Page -> HealthOwnerKind.PAGE
    is HealthFindingPlace.Type -> if (owner.name in managerTypes) HealthOwnerKind.MANAGER_TYPE else HealthOwnerKind.ACTOR_TYPE
    is HealthFindingPlace.Scene -> HealthOwnerKind.SCENE
    is HealthFindingPlace.CustomEvent -> HealthOwnerKind.CUSTOM_EVENT
    is HealthFindingPlace.CastMember -> HealthOwnerKind.CAST_MEMBER
    is HealthFindingPlace.Conversation -> HealthOwnerKind.CONVERSATION
    null -> when (val subject = subject) {
        is RelationSubject.CustomBlock -> HealthOwnerKind.KOTLIN
        is RelationSubject.Resource -> if (ResourceKind.of(subject.path) == ResourceKind.MUSIC) HealthOwnerKind.MUSIC else HealthOwnerKind.SOUND
        else -> HealthOwnerKind.IMAGE
    }
}

private val HealthFinding.ownerName: String
    get() = when (val owner = owner) {
        HealthFindingPlace.GameSettings -> ""
        is HealthFindingPlace.Page -> owner.name
        is HealthFindingPlace.Type -> owner.name
        is HealthFindingPlace.Scene -> owner.name
        is HealthFindingPlace.CustomEvent -> owner.name
        is HealthFindingPlace.CastMember -> owner.name
        is HealthFindingPlace.Conversation -> owner.name
        null -> subject.shownName
    }

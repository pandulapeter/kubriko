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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import kotlinx.coroutines.flow.StateFlow

/**
 * The project's findings ([com.pandulapeter.kubrikoCreator.workspace.ProjectHealth]) by where they show: the screenplay's
 * by the sidebar row they are about (a type, a Scene, or a page), as a quiet hint beside its name, and all of them by
 * where they are fixed ([HealthFindingPlace]).
 */
internal class HealthHints(
    private val rows: Map<Pair<FolderGroup, String>, List<HealthFinding>> = emptyMap(),
    private val places: Map<HealthFindingPlace, List<HealthFinding>> = emptyMap(),
) {
    fun ofRow(group: FolderGroup, name: String): List<HealthFinding> = rows[group to name].orEmpty()

    /**
     * The findings [place] shows.
     */
    fun ofPlace(place: HealthFindingPlace): List<HealthFinding> = places[place].orEmpty()
}

/**
 * The workspace's [HealthHints], none outside one.
 */
internal val LocalHealthHints = compositionLocalOf { HealthHints() }

/**
 * What tells which hints a type gets, and where they show: little enough that an edit in its editor rarely changes it, which
 * would have every row and editor showing hints read them again.
 */
internal data class HintedType(
    val isManager: Boolean,
    val hasEvents: Boolean,
    val hasBlocks: Boolean,
)

/**
 * The [HintedType] of each of [types], by name.
 */
internal fun hintedTypesOf(types: List<BlockTypeDefinition>): Map<String, HintedType> = types.associate { type ->
    type.name to HintedType(isManager = type is ManagerTypeDefinition, hasEvents = type.events.isNotEmpty(), hasBlocks = type.events.any { it.blocks.isNotEmpty() })
}

/**
 * The [HealthHints] of [findings], following them as they change; [types] are the project's.
 */
@Composable
internal fun rememberHealthHints(findings: StateFlow<List<HealthFinding>?>, types: StateFlow<List<BlockTypeDefinition>>?): HealthHints {
    val current = findings.collectAsState().value.orEmpty()
    val definitions = types?.collectAsState()
    val hintedTypes by remember(definitions) { derivedStateOf { hintedTypesOf(definitions?.value.orEmpty()) } }
    return remember(current, hintedTypes) { healthHintsOf(current, hintedTypes) }
}

/**
 * The hints [findings] give: the sidebar's rows only the screenplay's, since the rest belong to the Game map and the
 * editors; and the places all but the Scenes nothing goes to while the first Scene isn't known, since one of those is
 * the first, which would always show one. Neither has what is still being built ([isAboutUnfinished]).
 */
internal fun healthHintsOf(findings: List<HealthFinding>, types: Map<String, HintedType>): HealthHints {
    val shown = findings.filterNot { it.isAboutUnfinished(types) }
    return HealthHints(
        rows = shown.filter { it.kind in screenplayKinds }.groupBy { finding ->
            when (val subject = finding.subject) {
                is RelationSubject.Type -> (if (types[subject.name]?.isManager == true) FolderGroup.MANAGER_TYPES else FolderGroup.ACTOR_TYPES) to subject.name
                is RelationSubject.Scene -> FolderGroup.SCENES to subject.name
                is RelationSubject.Page -> FolderGroup.PAGES to subject.name
                is RelationSubject.Property, is RelationSubject.Image, is RelationSubject.Resource, is RelationSubject.Timer, is RelationSubject.Routine, is RelationSubject.State, is RelationSubject.CustomBlock, is RelationSubject.CustomEvent, is RelationSubject.Folder -> null
            }
        }.filterKeys { it != null }.mapKeys { checkNotNull(it.key) },
        places = shown
            .filterNot { it.kind == HealthFinding.Kind.UNREACHED_SCENE && it.detail == null }
            .groupBy { it.owner }
            .filterKeys { it != null }
            .mapKeys { checkNotNull(it.key) },
    )
}

/**
 * Whether [this] only says that its type isn't finished yet, which whoever is making it knows: that nothing uses a type
 * without Events, or reads a Property of one without Blocks. The Game map says those too.
 */
internal fun HealthFinding.isAboutUnfinished(types: Map<String, HintedType>): Boolean = when (kind) {
    HealthFinding.Kind.UNUSED_ACTOR_TYPE -> (subject as? RelationSubject.Type)?.let { types[it.name]?.hasEvents == false } == true
    HealthFinding.Kind.UNREAD_PROPERTY -> (subject as? RelationSubject.Property)?.let { types[it.owner]?.hasBlocks == false } == true
    else -> false
}

private val screenplayKinds = setOf(
    HealthFinding.Kind.UNMENTIONED,
    HealthFinding.Kind.MENTION_MISSING,
    HealthFinding.Kind.PAGE_WITHOUT_TITLE,
    HealthFinding.Kind.PAGE_WITHOUT_SUMMARY,
    HealthFinding.Kind.PLANNED_MAY_BE_BUILT,
    HealthFinding.Kind.PAGE_IMAGE_MISSING,
)

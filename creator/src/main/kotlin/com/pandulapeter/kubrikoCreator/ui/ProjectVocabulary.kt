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
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypes

/**
 * What the Blocks of every type can use besides the types themselves.
 *
 * @param projectBlocks The project's own custom Blocks, which every Actor type can call and the `project` selection edits.
 * @param customEvents The project's custom Events, which every type's Blocks send and receive.
 * @param customEventFolders Every folder of the custom Events, empty ones too.
 * @param conversations The conversations, which every type's Blocks start and the `conversations` selection edits.
 * @param cast The members of the cast, which every type's Blocks name like a type.
 * @param words The project's hand-written functions its Blocks can call.
 * @param kotlinParents The project's hand-written classes its Actor types can have as their parent.
 */
internal data class ProjectVocabulary(
    val projectBlocks: List<EventDefinition> = emptyList(),
    val customEvents: List<CustomEventDefinition> = emptyList(),
    val customEventFolders: Set<String> = emptySet(),
    val cast: List<CastMemberDefinition> = emptyList(),
    val conversations: List<EventDefinition> = emptyList(),
    val words: List<KotlinWord> = emptyList(),
    val kotlinParents: List<KotlinParent> = emptyList(),
) {
    /**
     * The definitions the types share.
     */
    val definitions: DefinitionSets by lazy {
        DefinitionSets.EMPTY
            .with(DefinitionKinds.PROJECT_BLOCKS, projectBlocks)
            .with(DefinitionKinds.CUSTOM_EVENTS, customEvents)
            .with(DefinitionKinds.CAST, cast)
            .with(DefinitionKinds.CONVERSATIONS, conversations)
    }
}

/**
 * The vocabulary of the project whose types are [blockTypes], as it is now.
 */
@Composable
internal fun vocabularyOf(blockTypes: BlockTypes?) = if (blockTypes == null) {
    ProjectVocabulary()
} else {
    ProjectVocabulary(
        projectBlocks = blockTypes.projectBlocks.collectAsState().value,
        customEvents = blockTypes.customEvents.collectAsState().value,
        customEventFolders = blockTypes.folders.collectAsState().value[DefinitionKinds.CUSTOM_EVENTS].orEmpty(),
        cast = blockTypes.cast.collectAsState().value,
        conversations = blockTypes.definitions(DefinitionKinds.CONVERSATIONS).collectAsState().value,
        words = blockTypes.words.collectAsState().value,
        kotlinParents = blockTypes.kotlinParents.collectAsState().value,
    )
}

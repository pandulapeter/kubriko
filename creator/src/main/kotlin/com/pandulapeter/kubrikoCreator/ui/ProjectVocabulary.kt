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
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypes

/**
 * What the Blocks of every type can use besides the types themselves.
 *
 * @param projectBlocks The project's own custom Blocks, which every Actor type can call and the `project` selection edits.
 * @param customEvents The project's custom Events, which every type's Blocks send and receive.
 * @param words The project's hand-written functions its Blocks can call.
 */
internal data class ProjectVocabulary(
    val projectBlocks: List<EventDefinition> = emptyList(),
    val customEvents: List<CustomEventDefinition> = emptyList(),
    val words: List<KotlinWord> = emptyList(),
)

/**
 * The vocabulary of the project whose types are [blockTypes], as it is now.
 */
@Composable
internal fun vocabularyOf(blockTypes: BlockTypes?) = if (blockTypes == null) {
    ProjectVocabulary()
} else {
    ProjectVocabulary(blockTypes.projectBlocks.collectAsState().value, blockTypes.customEvents.collectAsState().value, blockTypes.words.collectAsState().value)
}

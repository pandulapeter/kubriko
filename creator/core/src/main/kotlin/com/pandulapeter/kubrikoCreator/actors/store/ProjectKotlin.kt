/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.KotlinWordHistory

/**
 * What a project's hand-written Kotlin gives its types.
 *
 * @param words The functions and properties their Blocks can call.
 * @param parents The classes its Actor types can extend.
 * @param managers The Managers some of [words] are members of that the game doesn't create itself.
 * @param history What [words] were before.
 * @param createdPluginManagers The names of the plugins' Managers the game creates itself.
 * @param typeIds The type IDs its own classes register for Scenes, as far as their files say them.
 * @param usesNavigation Whether it names [com.pandulapeter.kubrikoCreator.actors.codegen.NavigationCode]'s file, as a type
 *   converted to code does.
 * @param usesCast Whether it names [com.pandulapeter.kubrikoCreator.actors.codegen.CastCode]'s file.
 * @param usesConversations Whether it names [com.pandulapeter.kubrikoCreator.actors.codegen.ConversationsCode]'s files.
 * @param usesSaving Whether it names [com.pandulapeter.kubrikoCreator.actors.codegen.SavingCode]'s file.
 */
internal data class ProjectKotlin(
    val words: List<KotlinWord>,
    val parents: List<KotlinParent>,
    val managers: List<String> = emptyList(),
    val createdPluginManagers: Set<String> = emptySet(),
    val history: KotlinWordHistory = KotlinWordHistory(),
    val typeIds: List<String> = emptyList(),
    val usesNavigation: Boolean = false,
    val usesCast: Boolean = false,
    val usesConversations: Boolean = false,
    val usesSaving: Boolean = false,
)

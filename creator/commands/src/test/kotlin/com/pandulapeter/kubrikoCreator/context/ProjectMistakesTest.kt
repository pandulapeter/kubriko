/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.EveryBlockTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.scopeOf
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateBlocks
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.foundation.englishWith
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ProjectMistakesTest {

    /**
     * The project has no Scenes, resources, or custom Events, so Blocks of many kinds name what is missing.
     */
    @Test
    fun theCheckOfTheProjectSaysOfEachBlockWhatEditingItWould() = runTest {
        val context = commandContext(*EveryBlockTypes.all.toTypedArray())
        val expected = EveryBlockTypes.all.flatMap { type ->
            type.events.flatMapIndexed { eventIndex, event ->
                event.blocks.indices.mapNotNull { index ->
                    validateBlocks(event, listOf(index), context.scopeOf(type))?.let { "${type.name} events[$eventIndex].blocks[$index] ${it.reason.englishWith(it.arguments)}" }
                }
            }
        }
        assertTrue(expected.size > 3, "$expected")
        assertEquals(expected.sorted(), context.projectMistakes().filter { ".blocks[" in it.place }.map { "${it.path.substringAfterLast('/').removeSuffix(".json")}${it.place} ${it.reason}" }.sorted())
    }
}

/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypes
import java.lang.ref.WeakReference

/**
 * Which definitions of a type the user's changes led to one after the other, so that the user's next change of what was shown a
 * change ago goes with the ones before it, where the same change made after someone else's may have to be refused
 * ([withChangesOf]). Whatever else changes a type (an AI client, an undo, or a file read again) starts it over by leaving another
 * definition than the last one here.
 */
internal class UserEdits {
    private val runs = HashMap<String, List<WeakReference<Any>>>()

    /**
     * Makes the user's [change], noting what it makes of the types of [blockTypes].
     */
    suspend fun <T> recording(blockTypes: BlockTypes?, change: suspend () -> T): T {
        val before = blockTypes.states()
        return change().also { blockTypes.states().forEach { (name, after) -> before[name]?.let { if (it !== after) add(name, it, after) } } }
    }

    /**
     * Whether only the user made [now] of [shown].
     */
    @Synchronized
    fun areAllBetween(shown: BlockTypeDefinition, now: BlockTypeDefinition): Boolean = runs[now.name].orEmpty().let { run ->
        run.lastOrNull()?.get() === now.state && run.any { it.get() === shown.state }
    }

    @Synchronized
    private fun add(name: String, before: Any, after: Any) {
        val run = runs[name]?.takeIf { it.last().get() === before } ?: listOf(WeakReference(before))
        runs[name] = (run + WeakReference(after)).takeLast(MAXIMUM_LENGTH)
    }

    private fun BlockTypes?.states(): Map<String, Any> = if (this == null) emptyMap() else types.value.associate { it.name to it.state } + (ProjectCustomBlocks.TYPE_NAME to projectBlocks.value)

    /**
     * What is the same instance for as long as nothing changes it: the project's own custom Blocks get a new stand-in each time.
     */
    private val BlockTypeDefinition.state: Any get() = if (name == ProjectCustomBlocks.TYPE_NAME) events else this

    private companion object {
        const val MAXIMUM_LENGTH = 100
    }
}

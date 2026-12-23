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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A [BlockTypesController] writing to a real [BlockTypeStore], while something else changes the same files.
 */
@OptIn(ExperimentalCoroutinesApi::class, EditorMutation::class)
class BlockTypesOnDiskTest {
    private val root = testDirectory().also { File(it, ".kubriko/project.json").apply { parentFile.mkdirs() }.writeText("""{ "packageName": "com.example.game" }""") }
    private val store = checkNotNull(BlockTypeStore.open(root))
    private val ball = ActorTypeDefinition(name = "Ball")
    private val ballFile = File(root, ".kubriko/actors/Ball.json")
    private val overwritten = mutableListOf<OverwrittenDefinition>()

    /**
     * Called once the files were read, before the controller has what they held.
     */
    private var onRead: () -> Unit = {}

    private fun TestScope.controller() = BlockTypesController(
        repository = object : BlockTypeRepository by store {
            override fun read() = store.read().also { onRead() }
        },
        scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
        ioDispatcher = UnconfinedTestDispatcher(testScheduler),
        listener = object : BlockTypesListener {
            override fun onSaved(haveTypesChanged: Boolean) = Unit

            override fun onSaveFailed(failure: FailedWrite) = Unit

            override fun onOverwritten(definition: OverwrittenDefinition) {
                overwritten += definition
            }
        },
        writeDelayInMilliseconds = 100,
    ).also { advance(200) }

    private fun TestScope.advance(milliseconds: Long) {
        advanceTimeBy(milliseconds)
        runCurrent()
    }

    @Test
    fun aChangeMadeOutsideIsKeptThoughWhatWasReadOfItWasDropped() = runTest {
        store.save(ball)
        val controller = controller()
        val outside = """{ "name": "Ball", "width": 77 }"""
        ballFile.writeText(outside)
        onRead = {
            onRead = {}
            controller.put(ball.copy(width = 5f))
        }
        controller.reloadFromDisk()
        advance(200)
        assertEquals(listOf("Ball"), overwritten.map { it.name })
        assertEquals(outside, File(root, overwritten.single().keptPath).readText())
        assertEquals(listOf(ball.copy(width = 5f)), controller.types.value)
        assertEquals(listOf(ball.copy(width = 5f)), store.load().types)
    }
}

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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.FolderedKind
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeRepository
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypesController
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A type written outside Kubriko Creator, and reported by the watcher, while a change that takes its name looks on the disk.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChangedOutsideMeanwhileTest {
    private val theirs = ActorTypeDefinition("Bat", width = 500f)

    private val root = testDirectory()
    private val store = File(root, BlockTypeStore.SETTINGS_FILE).apply { parentFile.mkdirs() }.writeText("""{ "packageName": "com.example.game" }""").let { checkNotNull(BlockTypeStore.open(root)) }
    private lateinit var controller: BlockTypesController
    private var look: (() -> Unit)? = null

    /**
     * Whether [look] comes with the first look on the disk, rather than the first at the Actor types' folders.
     */
    private var isLookingAnywhere = false

    private fun onLook() {
        val onLook = look ?: return
        look = null
        onLook()
    }

    private suspend fun TestScope.executor(vararg types: ActorTypeDefinition): CommandExecutor {
        types.forEach { store.save(it, isReplacing = false) }
        controller = blockTypesController(
            repository = object : BlockTypeRepository by store {
                override fun folders(kind: FolderedKind): Set<String> = store.folders(kind).also { if (kind == BlockTypeKind.ACTOR) onLook() }
            },
        )
        controller.awaitWrites()
        val context = commandContext(
            blockTypes = controller,
            rootDirectory = root,
            ioDispatcher = object : CoroutineDispatcher() {
                private val dispatcher = UnconfinedTestDispatcher(testScheduler)

                override fun isDispatchNeeded(context: CoroutineContext): Boolean {
                    if (isLookingAnywhere) onLook()
                    return dispatcher.isDispatchNeeded(context)
                }

                override fun dispatch(context: CoroutineContext, block: Runnable) = dispatcher.dispatch(context, block)
            },
        )
        return CommandExecutor(context, testScope())
    }

    private fun writeTheirs(path: String) {
        val elsewhere = testDirectory()
        File(elsewhere, BlockTypeStore.SETTINGS_FILE).apply { parentFile.mkdirs() }.writeText("""{ "packageName": "com.example.game" }""")
        checkNotNull(BlockTypeStore.open(elsewhere)).save(theirs, isReplacing = false)
        File(elsewhere, ".kubriko/actors/Bat.json").copyTo(File(root, path).apply { parentFile.mkdirs() })
        controller.reloadFromDisk()
    }

    private suspend fun assertTheirsIsKept(path: String, theirText: String) {
        assertNull(look)
        controller.awaitWrites()
        assertEquals(listOf(theirText), File(root, ".kubriko/local/overwritten").walk().filter { it.isFile && it.name.contains("Bat") }.map { it.readText() }.toList())
        controller.reload()
        assertEquals(null, controller.actorType("Bat")?.width)
        assertEquals(listOf("Bat"), controller.types.value.map { it.name })
        assertTrue(File(root, path).isFile)
    }

    @Test
    fun isKeptWhenANewTypeTakesItsPlace() = runTest {
        val executor = executor()
        val path = ".kubriko/actors/foes/Bat.json"
        var theirText = ""
        look = {
            writeTheirs(path)
            theirText = File(root, path).readText()
        }
        assertIs<CommandOutcome.Success>(executor.execute(Invocation(CreateActorType, ActorTypeDefinition("Bat", folder = "foes"))))
        assertTheirsIsKept(path, theirText)
    }

    @Test
    fun isKeptWhenARenamedTypeTakesItsPlace() = runTest {
        val executor = executor(ActorTypeDefinition("Ball"))
        isLookingAnywhere = true
        val path = ".kubriko/actors/Bat.json"
        var theirText = ""
        look = {
            writeTheirs(path)
            theirText = File(root, path).readText()
        }
        assertIs<CommandOutcome.Success>(executor.execute(Invocation(RenameActorType, RenameActorType.Input("Ball", "Bat"))))
        assertTheirsIsKept(path, theirText)
    }
}

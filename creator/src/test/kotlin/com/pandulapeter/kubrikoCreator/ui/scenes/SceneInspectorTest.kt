/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.kubriko.actor.body.PointBody
import com.pandulapeter.kubriko.creator.CreatorEntryPoint
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.sceneEditor.Editable
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import com.pandulapeter.kubriko.serialization.Serializable
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneView
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.WaitingCommands
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class SceneInspectorTest {
    private val view = SceneView(
        object : CreatorEntryPoint {
            override fun createSerializationManager() = EditableMetadata.newSerializationManagerInstance(
                EditableMetadata<NeverCreated>(typeId = UNLINKED, deserializeState = { throw NoSuchMethodError("launch") }, instantiate = { error("Not placed.") }),
                EditableMetadata<NeverCreated>(typeId = THROWING, deserializeState = { error("Broken.") }, instantiate = { error("Not placed.") }),
                EditableMetadata(typeId = PLACED, deserializeState = { PlacedState }, instantiate = { PlacedState }),
            )
        },
    )

    @AfterTest
    fun tearDown() = view.dispose()

    @Test
    fun anActorWhoseClassDoesntLinkNamesTheNewerLibraries() = uiTest {
        showInspectorOf(UNLINKED, newerLibraries = listOf(COROUTINES))
        onNode(hasText(COROUTINES, substring = true)).assertExists()
        saveSnapshot("scene-inspector-unlinked-actor")
    }

    @Test
    fun anActorWhoseClassDoesntLinkWithoutNewerLibrariesMayHaveAnOutdatedClass() = uiTest {
        showInspectorOf(UNLINKED, newerLibraries = emptyList())
        onNode(hasText(OUTDATED_CLASS, substring = true)).assertExists()
    }

    @Test
    fun anActorWhoseCodeThrewDoesntBlameTheNewerLibraries() = uiTest {
        showInspectorOf(THROWING, newerLibraries = listOf(COROUTINES))
        onNode(hasText(COROUTINES, substring = true)).assertDoesNotExist()
        onNode(hasText(OUTDATED_CLASS, substring = true)).assertExists()
    }

    @Test
    fun whatIsTypedStaysWhileItWaitsBehindAnAisChangeAndGoesOnceItIsRefused() = uiTest {
        val commands = WaitingCommands()
        showInspectorOf(PLACED, newerLibraries = emptyList(), onCommand = commands.executor::dispatch)
        onNode(hasSetTextAction() and hasText("7")).performTextReplacement("57")
        waitForIdle()
        onNode(hasSetTextAction() and hasText("57")).assertExists()
        commands.finish()
        waitForIdle()
        onNode(hasSetTextAction() and hasText("7")).assertExists()
    }

    private fun ComposeUiTest.showInspectorOf(typeId: String, newerLibraries: List<String>, onCommand: (Invocation<*>) -> Unit = {}) {
        runBlocking { view.load(listOf(SceneActorEntry(typeId, SceneDocument.blockBuiltState(0f, 0f, 10f, 10f), "a"))) }
        showing {
            SceneInspector(
                view = view,
                sceneName = "level",
                selectedIds = listOf("a"),
                actorTypes = emptyList(),
                managerTypes = emptyList(),
                cast = emptyList(),
                audioFiles = null,
                newerLibraries = newerLibraries,
                onOpenSceneSettings = {},
                onCommand = onCommand,
                onRemove = {},
                onDuplicate = {},
            )
        }
    }

    private class NeverCreated : Editable<NeverCreated> {
        override val body = PointBody()

        override fun save(): Serializable.State<NeverCreated> = error("Never created.")
    }

    private class Placed : Editable<Placed> {
        override val body = PointBody(SceneOffset(7f.sceneUnit, 3f.sceneUnit))

        override fun save() = PlacedState
    }

    private object PlacedState : Serializable.State<Placed> {
        override fun restore() = Placed()

        override fun serialize() = "{}"
    }

    private companion object {
        const val PLACED = "Placed"
        const val UNLINKED = "Spawner"
        const val THROWING = "Broken"
        const val COROUTINES = "org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm 1.12.0 (Creator: 1.11.0)"
        const val OUTDATED_CLASS = "its class out of date"
    }
}

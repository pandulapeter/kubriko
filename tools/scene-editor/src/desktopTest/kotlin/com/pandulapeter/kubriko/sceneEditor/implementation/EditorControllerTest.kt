/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.sceneEditor.implementation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.traits.Visible
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.keyboardInput.KeyboardInputManager
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.persistence.PersistenceManager
import com.pandulapeter.kubriko.sceneEditor.Editable
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import com.pandulapeter.kubriko.sceneEditor.SceneEditorMode
import com.pandulapeter.kubriko.serialization.Serializable
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

class EditorControllerTest {

    private val serializationManager = EditableMetadata.newSerializationManagerInstance(
        EditableMetadata<DataActor>(
            typeId = "data",
            deserializeState = { state -> state.split(',').let { (id, x) -> DataActor.State(id.toInt(), x.toFloat()) } },
            instantiate = { position -> DataActor.State(id = 0, x = position.x.raw) },
        ),
    )
    private val instance = newManualKubriko(
        ViewportManager.newInstance(),
        KeyboardInputManager.newInstance(),
        PersistenceManager.newInstance(fileName = "editorControllerTest"),
        serializationManager,
    )
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val controller = EditorController(
        scope = scope,
        kubriko = instance.kubriko,
        sceneEditorMode = SceneEditorMode.Connected(
            sceneJson = serializationManager.serializeActors(listOf(DataActor(id = 1, x = LEFT), DataActor(id = 2, x = RIGHT))),
            onSceneJsonChanged = {},
        ),
        defaultSceneFilename = null,
        defaultSceneFolderPath = "",
        isSettingsOpen = { false },
        onCloseRequest = {},
    )

    @AfterTest
    fun tearDown() {
        scope.cancel()
        instance.dispose()
    }

    @Test
    fun rightClickingAnActorThatEqualsTheSelectedOneRemovesTheClickedOne() {
        val (left, right) = showScene()
        controller.onLeftClick(onScreen(LEFT))
        right.id = left.id

        controller.onRightClick(onScreen(RIGHT))
        instance.actorManager.awaitProcessed()

        assertSame(left, controller.getSelectedActor())
        assertTrue(sceneActors().none { it === right })
    }

    @Test
    fun anActorCreatedAgainAfterAnEditIsTheOneListedAndClickedEvenIfItEqualsTheOneBefore() {
        val (left, right) = showScene()
        controller.onRightClick(onScreen(RIGHT))
        controller.onLeftClick(onScreen(LEFT))
        controller.notifySelectedActorUpdate()

        controller.onActorDragFinished()
        instance.actorManager.awaitProcessed()

        val rebuilt = sceneActors().single()
        assertNotSame(left, rebuilt)
        assertNotSame(right, rebuilt)
        instance.tickUntil { controller.filteredAllEditableActors.value.held.singleOrNull() === rebuilt }
        instance.tickUntil { controller.filteredVisibleActorsWithinViewport.value.held.singleOrNull() === rebuilt }
        assertSame(rebuilt, controller.getSelectedActor())
    }

    /** Returns the left and the right actor once both can be clicked. */
    private fun showScene(): List<DataActor> {
        instance.kubriko.get<ViewportManager>().setHeadlessSize(Size(VIEWPORT_SIZE, VIEWPORT_SIZE))
        instance.tickUntil { controller.filteredVisibleActorsWithinViewport.value.held.size == 2 }
        return sceneActors().sortedBy { it.body.position.x.raw }
    }

    private fun sceneActors() = instance.actorManager.allActors.value.filterIsInstance<DataActor>()

    private fun onScreen(x: Float) = Offset(VIEWPORT_SIZE / 2 + x, VIEWPORT_SIZE / 2)

    private data class DataActor(var id: Int) : Editable<DataActor>, Visible {
        override val body = BoxBody(initialSize = SceneSize(100f.sceneUnit, 100f.sceneUnit))

        constructor(id: Int, x: Float) : this(id) {
            body.position = SceneOffset(x.sceneUnit, 0f.sceneUnit)
        }

        override fun save() = State(id, body.position.x.raw)

        override fun DrawScope.draw() = Unit

        class State(private val id: Int, private val x: Float) : Serializable.State<DataActor> {
            override fun restore() = DataActor(id, x)

            override fun serialize() = "$id,$x"
        }
    }

    private companion object {
        const val VIEWPORT_SIZE = 1_000f
        const val LEFT = -200f
        const val RIGHT = 200f
    }
}

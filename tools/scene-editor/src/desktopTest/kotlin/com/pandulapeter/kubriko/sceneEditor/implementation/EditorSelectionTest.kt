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

import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.sceneEditor.Editable
import com.pandulapeter.kubriko.serialization.Serializable
import com.pandulapeter.kubriko.types.SceneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertSame

class EditorSelectionTest {

    private val scope = CoroutineScope(Job())
    private val selection = EditorSelection(
        scope = scope,
        cameraPosition = MutableStateFlow(SceneOffset.Zero),
        instantiatePreview = { null },
    )

    @AfterTest
    fun tearDown() = scope.cancel()

    @Test
    fun anActorCreatedAgainIsTheOneSelectedEvenIfItEqualsTheOneBefore() {
        val actor = DataActor(id = 1)
        val rebuiltActor = DataActor(id = 1)
        selection.toggleActor(actor)

        selection.setSelectedActor(rebuiltActor)

        assertSame(rebuiltActor, selection.selectedActor.value.held)
    }

    @Test
    fun togglingAnEqualActorSelectsThatOneAndTogglingItAgainNone() {
        val actor = DataActor(id = 1)
        selection.toggleActor(DataActor(id = 1))

        selection.toggleActor(actor)
        assertSame(actor, selection.selectedActor.value.held)

        selection.toggleActor(actor)
        assertNull(selection.selectedActor.value.held)
    }

    private data class DataActor(val id: Int) : Editable<DataActor> {
        override val body = BoxBody()

        override fun save(): Serializable.State<DataActor> = throw UnsupportedOperationException()
    }
}

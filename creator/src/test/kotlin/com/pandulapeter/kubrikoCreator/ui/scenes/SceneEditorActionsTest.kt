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

import androidx.compose.ui.geometry.Offset
import com.pandulapeter.kubriko.creator.CreatorEntryPoint
import com.pandulapeter.kubriko.sceneEditor.Editable
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import com.pandulapeter.kubriko.serialization.SerializationManager
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.scenes.PlaceActor
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneView
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class SceneEditorActionsTest {
    private val ball = SceneActorEntry("Ball", SceneDocument.blockBuiltState(1f, 2f, 3f, 4f), "ball")
    private val handWritten = SceneActorEntry("Spawner", """{"speed":2.0}""", "spawner")
    private val wall = SceneActorEntry("Wall", SceneDocument.blockBuiltState(10f, 20f, 3f, 4f), "wall")

    @Test
    fun placingWhereTheMenuWasOpenedLandsOnTheGridOrOnATenthWithoutOne() {
        val commands = mutableListOf<Invocation<*>>()
        val view = SceneView(
            object : CreatorEntryPoint {
                override fun createSerializationManager(): SerializationManager<EditableMetadata<*>, Editable<*>> = EditableMetadata.newSerializationManagerInstance()
            },
        )
        try {
            val selection = SceneSelection()
            val actions = SceneEditorActions("level", view, selection) { commands += it }
            actions.placeAt("Ball", Offset(37.26f, -5.04f), SceneGrid(16f, isSnappingByDefault = true))
            actions.placeAt("Ball", Offset(37.26f, -5.04f), grid = null)
            val placed = commands.map { it.input as PlaceActor.Input }
            assertEquals(listOf(32f to 0f, 37.3f to -5f), placed.map { it.x + 0f to it.y + 0f })
            assertEquals(placed.last().actorId, selection.selectedId)
        } finally {
            view.dispose()
        }
    }

    @Test
    fun theMenuIsForTheSelectionTheActorIsInOrForItAlone() {
        assertEquals(listOf("a", "b"), menuTargetOf(listOf("a", "b"), "b"))
        assertEquals(listOf("c"), menuTargetOf(listOf("a", "b"), "c"))
        assertEquals(emptyList(), menuTargetOf(listOf("a", "b"), actorId = null))
    }

    @Test
    fun copiesGoToTheEndInTheScenesOrderMovedWhenTheySaveAPosition() {
        val copies = duplicatesOf(listOf(ball, handWritten, wall), setOf("wall", "spawner"), offset = 16f)
        assertEquals(listOf<Int?>(null, null), copies.map { it.actorIndex })
        assertEquals(listOf("Spawner", "Wall"), copies.map { it.typeId })
        assertEquals(handWritten.state, copies[0].state)
        assertEquals(26f to 36f, SceneDocument.positionOf(copies[1].state))
        val ids = copies.map { it.actorId!! }
        assertEquals(2, ids.toSet().size)
        ids.forEach { assertNotEquals(true, it in setOf("ball", "spawner", "wall")) }
    }

    @Test
    fun theCopyOfAMemberOfTheCastIsAnOrdinaryActor() {
        val smith = SceneActorEntry("Villager", """{"body":{"position":{"x":1.0,"y":2.0}},"castMember":"Smith"}""", "smith")
        val copy = duplicatesOf(listOf(smith), setOf("smith"), offset = 16f).single()
        assertEquals(17f to 18f, SceneDocument.positionOf(copy.state))
        assertNull(SceneDocument.castMemberOf(copy.state))
    }
}

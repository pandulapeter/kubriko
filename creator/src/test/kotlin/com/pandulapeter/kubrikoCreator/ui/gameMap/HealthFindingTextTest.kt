/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.gameMap

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.KotlinBlockScopeChecks
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.LocalPlaceTypes
import com.pandulapeter.kubrikoCreator.ui.PlaceTypes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@OptIn(ExperimentalTestApi::class)
class HealthFindingTextTest {
    private val place = RelationPlace.Type("Game", 0, 1)

    /**
     * The kinds whose detail is the address the AI's tools take, which nobody reads in the editor.
     */
    private val kindsAtABlock = setOf(HealthFinding.Kind.REFERENCE_MISSING, HealthFinding.Kind.KOTLIN_BLOCK_SCOPE_CHANGED, HealthFinding.Kind.ACTOR_NAME_UNUSED, HealthFinding.Kind.MARKER_NAME_UNUSED, HealthFinding.Kind.NOTE_LEFT)

    @Test
    fun everySentenceStandsUnderItsOwnersNameAndSaysNoAddress() = uiTest {
        val texts = mutableMapOf<HealthFinding.Kind, String>()
        showing {
            HealthFinding.Kind.entries.forEach { kind ->
                texts[kind] = HealthFinding(kind, RelationSubject.Type("Game"), detail = if (kind in kindsAtABlock) "$place" else "Ghost", usage = "Brick", place = place).text()
            }
        }
        waitForIdle()
        assertEquals(HealthFinding.Kind.entries.toSet(), texts.keys)
        texts.forEach { (kind, text) ->
            assertFalse('#' in text, "$kind: $text")
            assertFalse('%' in text, "$kind: $text")
            assertFalse(text.startsWith("Game"), "$kind: $text")
            assertFalse(text.first().isLowerCase(), "$kind: $text")
        }
    }

    @Test
    fun aReturnInAKotlinBlockIsASentenceOfItsOwn() = uiTest {
        showing { Text(HealthFinding(HealthFinding.Kind.KOTLIN_BLOCK_SCOPE_CHANGED, RelationSubject.Type("Game"), detail = "$place", usage = KotlinBlockScopeChecks.RETURN, place = place).text()) }
        onNodeWithText("A Kotlin Block's return now ends only its Event, not the rest of the frame.").assertExists()
    }

    @Test
    fun aFindingIsAtTheEventAndBlockItsPlaceNamesAsLongAsTheyAreThere() = uiTest {
        val game = ActorTypeDefinition(
            name = "Game",
            events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.SetVelocity(), BlockDefinition.RemoveSelf))),
        )
        val types = PlaceTypes { listOf(game) }
        fun missing(place: RelationPlace?) = HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Type("Game"), usage = "Brick", place = place)
        showing {
            CompositionLocalProvider(LocalPlaceTypes provides types) {
                Column {
                    Text("Block at ${missing(place).placeText()}")
                    Text("Event at ${missing(RelationPlace.Type("Game", 0)).placeText()}")
                    Text("type at ${missing(RelationPlace.Type("Game")).placeText()}")
                    Text("gone at ${missing(RelationPlace.Type("Game", 3)).placeText()}")
                    Text("none at ${missing(null).placeText()}")
                }
            }
        }
        onNodeWithText("Block at When added to the Scene › Remove this Actor").assertExists()
        onNodeWithText("Event at When added to the Scene").assertExists()
        listOf("type", "gone", "none").forEach { onNodeWithText("$it at null").assertExists() }
    }
}

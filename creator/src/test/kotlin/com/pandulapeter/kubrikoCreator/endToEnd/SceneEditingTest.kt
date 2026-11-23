/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.endToEnd

import com.pandulapeter.kubrikoCreator.endToEnd.ImageChecks.boundsOf
import com.pandulapeter.kubrikoCreator.endToEnd.ImageChecks.countOf
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonPrimitive
import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * Kubriko Creator's Scene editor, opened by following the AI's changes, shows a changed Actor as the Scene has it: a
 * spawner's added Event, which adds a Spark in the game, adds nothing in the editor however often the spawner is
 * changed (and so created again), and an Actor placed after it stays drawn over it.
 */
class SceneEditingTest {

    @Test
    fun aChangedActorRunsNoAddedEventAndKeepsItsDrawingOrder() = EndToEnd.scenario("scene-editing") {
        step("A spawner and an Actor covering half of it are placed") {
            succeed("create_actor_type", shape("Spark", SPARK, size = 30))
            succeed("create_actor_type", shape("Spawner", SPAWNER, size = 60) + ("events" to listOf(addsASpark())))
            succeed("create_actor_type", shape("Cover", COVER, size = 60))
            succeed(
                "place_actors",
                mapOf(
                    "scene" to SCENE,
                    "actors" to listOf(
                        mapOf("actorType" to "Spawner", "x" to -100, "y" to 100, "actorId" to "spawner"),
                        mapOf("actorType" to "Cover", "x" to -70, "y" to 100, "actorId" to "cover"),
                    ),
                ),
            )
        }
        val placed = step("The Scene editor shows them, without a Spark") {
            awaitScreen("placed", timeout = 5.minutes, isReady = ::isSpawnerUnderTheCover).also { screen ->
                assertTrue(isSpawnerUnderTheCover(screen), "The Scene editor didn't show the spawner under the Actor placed after it.")
                assertEquals(0, screen.countOf(SPARK), "The spawner's added Event ran in the Scene editor.")
            }
        }
        step("The spawner changed three times adds no Spark and stays under the Actor placed after it") {
            val widthBefore = assertNotNull(placed.boundsOf(SPAWNER)).width
            listOf(70, 75, 80).forEach { width -> succeed("set_actors_values", mapOf("scene" to SCENE, "actors" to listOf(mapOf("actorId" to "spawner", "width" to width)))) }
            // The Actors the AI changed light up for a moment, tinting them, so the colors are judged once that faded.
            val changed = awaitScreen("changed") { screen -> (screen.boundsOf(SPAWNER)?.width ?: 0) > widthBefore && isSpawnerUnderTheCover(screen) }
            assertTrue((changed.boundsOf(SPAWNER)?.width ?: 0) > widthBefore, "The spawner never grew in the Scene editor.")
            assertEquals(0, changed.countOf(SPARK), "Changing the spawner ran its added Event in the Scene editor.")
            assertTrue(isSpawnerUnderTheCover(changed), "The changed spawner is drawn over the Actor placed after it.")
        }
        step("The played game runs the added Event") {
            val started = tools.call("start_game", mapOf("scene" to SCENE), timeout = 10.minutes)
            try {
                assertTrue(!started.isError && started["hasStarted"]?.jsonPrimitive?.boolean == true, started.text)
                val game = awaitGame("game") { it.countOf(SPARK) > 0 }
                assertTrue(game.countOf(SPARK) > 0, "The played game's spawner added no Spark.")
            } finally {
                runCatching { tools.call("stop_game") }
            }
        }
    }

    /**
     * Whether the spawner shows only left of the cover, which overlaps its right side, so the cover is drawn over it.
     */
    private fun isSpawnerUnderTheCover(screen: BufferedImage): Boolean {
        val spawner = screen.boundsOf(SPAWNER) ?: return false
        val cover = screen.boundsOf(COVER) ?: return false
        return spawner.x < cover.x && spawner.x + spawner.width <= cover.x + EDGE_TOLERANCE && cover.width >= cover.height - EDGE_TOLERANCE
    }

    private fun shape(name: String, color: Int, size: Int) = mapOf("name" to name, "shape" to "rectangle", "color" to "#%06X".format(color), "width" to size, "height" to size)

    private fun addsASpark() = mapOf("type" to "addedToScene", "blocks" to listOf(mapOf("type" to "addActor", "actorType" to "Spark", "x" to 100, "y" to 0)))

    private companion object {
        const val SCENE = BreakoutProject.FIRST_SCENE
        const val SPARK = 0xE03030
        const val SPAWNER = 0x30A030
        const val COVER = 0x3060E0
        const val EDGE_TOLERANCE = 2
    }
}

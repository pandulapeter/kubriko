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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.awt.image.BufferedImage
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * The Paddle template's game, its types built in the Breakout fixture from the template's own files (renamed, since
 * Breakout has a Ball, a Paddle, and a Game of its own), plays as the tutorial's does: the paddle and the score show, the
 * ball gets past a paddle moved out of its way, the game is over, and Enter plays again.
 */
class PaddleGameTest {

    @Test
    fun thePaddleTemplatesGameEndsWhenTheBallGetsPastThePaddleAndEnterPlaysAgain() = EndToEnd.scenario("paddle-game") {
        step("The Paddle template's types and Scene are made") {
            // Breakout plays the wall and hit sounds already; the Paddle game's lost sound only needs to be there.
            val sounds = File(project, "src/commonMain/composeResources/files/sounds")
            File(sounds, "hit.wav").copyTo(File(sounds, "lost.wav"))
            // In the order they name each other: the Ball's Events name the Game, the Paddle, and the Floor.
            succeed("create_manager_type", templateType("dot-kubriko/managers/Game.json"))
            listOf("Floor", "Paddle").forEach { name -> succeed("create_actor_type", templateType("dot-kubriko/actors/$name.json")) }
            awaitSuccess("create_actor_type", templateType("dot-kubriko/actors/Ball.json"))
            succeed("create_scene", mapOf("scene" to SCENE))
            succeed("set_scene_settings", mapOf("scene" to SCENE, "x" to 0, "y" to 0, "width" to 960, "height" to 600, "backgroundColor" to "#1E2030", "fitsView" to true))
            succeed("set_scene_values", mapOf("scene" to SCENE, "managerType" to GAME, "values" to listOf(mapOf("name" to "score", "number" to 0), mapOf("name" to "isGameOver", "toggle" to false))))
            succeed(
                "place_actors",
                mapOf(
                    "scene" to SCENE,
                    "actors" to listOf(
                        mapOf("actorType" to "Floor", "x" to 0, "y" to 294),
                        mapOf("actorType" to PADDLE, "x" to 0, "y" to 250),
                        mapOf("actorType" to BALL, "x" to 0, "y" to 120),
                    ),
                ),
            )
        }
        step("The game shows the paddle and the score, and no game over") {
            val started = tools.call("start_game", mapOf("scene" to SCENE), timeout = 10.minutes)
            assertTrue(!started.isError && started["hasStarted"]?.jsonPrimitive?.boolean == true, started.text)
            val first = awaitGame("started") { it.countOf(PADDLE_COLOR) > 0 && hasScore(it) }
            assertTrue(first.countOf(PADDLE_COLOR) > 0, "The paddle wasn't drawn.")
            assertTrue(hasScore(first), "The score wasn't drawn at the top left.")
            assertTrue(!isGameOver(first), "The game was over as it started.")
        }
        step("The ball gets past the paddle moved out of its way, and the game is over") {
            pressKeys("paddle-moved", listOf("LEFT") to 1_500)
            val over = awaitGame("over", timeout = 1.minutes, isReady = ::isGameOver)
            assertTrue(isGameOver(over), "The game wasn't over once the ball got past the paddle.")
        }
        step("Enter plays again") {
            pressKeys("enter", listOf("ENTER") to 100)
            val again = awaitGame("again", timeout = 20.seconds) { !isGameOver(it) && it.countOf(PADDLE_COLOR) > 0 }
            assertTrue(!isGameOver(again), "Enter didn't play again.")
            runCatching { tools.call("stop_game") }
        }
    }

    /**
     * Whether the score's text is drawn at the top left of [image]: a row of it spreads wider than the ball, which has
     * the same color, ever can.
     */
    private fun hasScore(image: BufferedImage) = widestTextRow(image, 0 until image.height / 4, image.width / 3) > image.width / 12

    /**
     * Whether the game over's text, a row much wider than the ball, is drawn across the middle of [image].
     */
    private fun isGameOver(image: BufferedImage) = widestTextRow(image, image.height / 3 until image.height * 2 / 3, image.width) > image.width / 3

    /**
     * How far apart the outermost text-colored pixels of any row in [rows] are, within the [width] pixels at the left.
     */
    private fun widestTextRow(image: BufferedImage, rows: IntRange, width: Int) = rows.maxOf { y ->
        val xs = (0 until width).filter { x -> ImageChecks.matches(image.getRGB(x, y), TEXT_COLOR) }
        if (xs.isEmpty()) 0 else xs.last() - xs.first()
    }

    /**
     * The type in the template's file at [path], renamed out of Breakout's way, as the tools take it.
     */
    private fun templateType(path: String): Map<String, Any?> {
        val text = checkNotNull(javaClass.getResource("/templates/paddle/$path.template")).readText()
            .replace("\"Ball\"", "\"$BALL\"").replace("\"Paddle\"", "\"$PADDLE\"").replace("\"Game\"", "\"$GAME\"")
        @Suppress("UNCHECKED_CAST")
        return valueOf(Json.parseToJsonElement(text)) as Map<String, Any?>
    }

    private fun valueOf(element: JsonElement): Any? = when (element) {
        is JsonObject -> element.mapValues { (_, value) -> valueOf(value) }
        is JsonArray -> element.map(::valueOf)
        is JsonNull -> null
        is JsonPrimitive -> if (element.isString) element.content else element.booleanOrNull ?: element.longOrNull ?: element.doubleOrNull
    }

    private companion object {
        const val SCENE = "paddle"
        const val BALL = "PaddleBall"
        const val PADDLE = "PaddlePaddle"
        const val GAME = "PaddleGame"
        const val PADDLE_COLOR = 0x8FB3FF
        const val TEXT_COLOR = 0xF2F2F7
    }
}

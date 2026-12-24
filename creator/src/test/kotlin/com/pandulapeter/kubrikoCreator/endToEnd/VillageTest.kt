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

import com.pandulapeter.kubrikoCreator.context.VillageFixture
import com.pandulapeter.kubrikoCreator.context.VillageProject
import com.pandulapeter.kubrikoCreator.endToEnd.ImageChecks.countOf
import com.pandulapeter.kubrikoCreator.git.JGitRepository
import com.pandulapeter.kubrikoCreator.settings.CreatorSettings
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonPrimitive
import java.awt.Rectangle
import java.awt.image.BufferedImage
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * The Village, whose characters `scene-runtime`'s `played` tests hold to what they do frame by frame, lives its days when
 * Kubriko Creator builds and plays it: every type is a color of its own, so a place in the Scene is a color.
 */
class VillageTest {

    @Test
    fun theVillageLivesItsDaysAndItsDoorOpensOnTheKey() = EndToEnd.scenario("village", creatorSettings = CreatorSettings(isShowingStates = true), createProject = { directory, configuration ->
        VillageProject.create(directory, configuration).also { JGitRepository.create(it, "The Village.") }
    }) {
        step("The villagers walk to work, and the door is closed") {
            val started = tools.call("start_game", mapOf("scene" to VillageFixture.SCENE), timeout = 10.minutes)
            assertTrue(!started.isError && started["hasStarted"]?.jsonPrimitive?.boolean == true, started.text)
            val day = awaitGame("day", isReady = ::areAtWork)
            assertTrue(areAtWork(day), "The villagers weren't at work by day.")
            assertTrue(day.isAt(DOOR, VillageFixture.CLOSED_COLOR), "The door wasn't closed.")
        }
        step("The states of the villagers and of the guard are shown above them") {
            assertTrue(areStatesShown(awaitGame("states", isReady = ::areStatesShown)), "The states weren't shown.")
        }
        step("They sleep at home by night, while the guard walks between its gates") {
            val night = awaitGame("night", timeout = 1.minutes, isReady = ::areAsleep)
            assertTrue(areAsleep(night), "The villagers weren't asleep at home by night.")
            assertTrue(night.isAt(PATROL, GUARD_COLOR), "The guard wasn't on its patrol.")
        }
        step("They are back at work the day after") {
            val nextDay = awaitGame("next-day", timeout = 1.minutes, isReady = ::areAtWork)
            assertTrue(areAtWork(nextDay), "The villagers weren't back at work the next day.")
            assertTrue(nextDay.isAt(PATROL, GUARD_COLOR), "The guard wasn't on its patrol.")
        }
        step("The door opens once the player walked up to it and pressed E") {
            pressKeys("door", listOf("UP") to 1_000, listOf("E") to 100)
            val open = awaitGame("door-open", timeout = 10.seconds) { it.isAt(DOOR, VillageFixture.OPEN_COLOR) }
            assertTrue(open.isAt(DOOR, VillageFixture.OPEN_COLOR), "The door didn't open.")
            assertTrue(!open.isAt(DOOR, VillageFixture.CLOSED_COLOR), "A part of the door stayed closed.")
            runCatching { tools.call("stop_game") }
        }
    }

    private fun areAtWork(image: BufferedImage) = WORKPLACES.all { image.isAt(it, VILLAGER_COLOR) }

    private fun areStatesShown(image: BufferedImage) = (WORKPLACES + PATROL).all { image.isAt(it, STATE_BACKGROUND_COLOR) }

    private fun areAsleep(image: BufferedImage) = HOMES.all { image.isAt(it, SLEEPING_COLOR) }

    /**
     * Whether anything in [place], in the Scene's units, is [color]: the view shows the whole Scene, in the middle of the
     * image.
     */
    private fun BufferedImage.isAt(place: Rectangle, color: Long): Boolean {
        val scale = minOf(width / VillageFixture.WIDTH, height / VillageFixture.HEIGHT)
        val region = Rectangle(
            (width / 2f + place.x * scale).roundToInt(),
            (height / 2f + place.y * scale).roundToInt(),
            (place.width * scale).roundToInt(),
            (place.height * scale).roundToInt(),
        )
        return countOf(color.toInt(), region) > 0
    }

    private companion object {
        /**
         * Around the two Markers the villagers work at, where they are placed, the guard's way between its gates, and the door.
         */
        val WORKPLACES = listOf(Rectangle(-310, -360, 120, 120), Rectangle(-310, -160, 120, 120))
        val HOMES = listOf(Rectangle(-670, -320, 40, 40), Rectangle(-670, -120, 40, 40))
        val PATROL = Rectangle(580, -320, 40, 440)
        val DOOR = Rectangle(-40, -10, 80, 20)

        val GUARD_COLOR = checkNotNull(VillageFixture.guard.color)
        val VILLAGER_COLOR = checkNotNull(VillageFixture.villager.color)

        /**
         * A villager's color at half its opacity over the Scene's background.
         */
        const val SLEEPING_COLOR = 0xFF887030

        /**
         * What a state's name is written on, over the Scene's background.
         */
        const val STATE_BACKGROUND_COLOR = 0xFF0A140F
    }
}

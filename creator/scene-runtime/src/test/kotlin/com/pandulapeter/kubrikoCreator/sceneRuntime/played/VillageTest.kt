/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.played

import androidx.compose.ui.input.key.Key
import com.example.village.generated.Cat
import com.example.village.generated.Door
import com.example.village.generated.GeneratedActorTypes
import com.example.village.generated.GeneratedConversations
import com.example.village.generated.GeneratedScenes
import com.example.village.generated.Guard
import com.example.village.generated.House
import com.example.village.generated.Player
import com.example.village.generated.SceneMarker
import com.example.village.generated.Sheep
import com.example.village.generated.Story
import com.example.village.generated.Village
import com.example.village.generated.Villager
import com.example.village.resources.Res
import com.example.village.resources.allStringResources
import com.pandulapeter.kubriko.actor.traits.Positionable
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.types.SceneOffset
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Plays the Village (`VillageFixture`, compiled by `:creator:fixture-village`), the game that uses states, rules, routines,
 * sensing, the moving Blocks, Markers, and interacting together.
 */
class VillageTest {

    @Test
    fun theVillagersSleepAtHomeByNightAndWorkByDay() = villageGameTest {
        val village = manager<Village>()
        val villagers = actors<Villager>()
        assertEquals(homes.keys, villagers.mapTo(HashSet()) { it.workplace })
        repeat(2) { day ->
            advanceUntil { village.hour == 18f }
            villagers.forEach { villager ->
                assertEquals(Villager.STATE_WORKING, villager.currentState, "Day $day")
                assertTrue(villager.distanceTo(marker(villager.workplace)) <= WORK_DISTANCE + 1f, "${villager.workplace} on day $day: ${villager.body.position}")
            }
            advanceUntil { village.hour == 2f }
            assertTrue(village.isNight)
            assertEquals(day + 1f, village.nights)
            villagers.forEach { villager ->
                assertEquals(Villager.STATE_SLEEPING, villager.currentState, "Night $day")
                assertEquals(homes[villager.workplace], villager.body.position, "Night $day")
                assertEquals(0.5f, villager.opacity)
            }
        }
        advanceUntil { village.hour == 7f }
        villagers.forEach { assertEquals(1f, it.opacity) }
    }

    @Test
    fun theVillagersWalkAroundTheHouses() = villageGameTest {
        val village = manager<Village>()
        val houses = actors<House>()
        val besideHouses = HashMap<Villager, Float>()
        advanceUntil {
            actors<Villager>().forEach { villager ->
                val house = houses.single { it.body.position.y == homes.getValue(villager.workplace).y }
                if (villager.body.position.x > house.body.position.x) besideHouses.getOrPut(villager) { abs((villager.body.position.y - house.body.position.y).raw) }
            }
            besideHouses.size == homes.size
        }
        besideHouses.values.forEach { assertTrue(it >= (HOUSE_HEIGHT + SIZE) / 2 - 0.1f, "It is $it from the middle of the house.") }
        while (village.hour != 7f) {
            advanceFrames()
            actors<Villager>().forEach { villager ->
                houses.forEach { house ->
                    val isInside = abs(villager.body.position.x.raw - house.body.position.x.raw) < HOUSE_WIDTH / 2 && abs(villager.body.position.y.raw - house.body.position.y.raw) < HOUSE_HEIGHT / 2
                    assertTrue(!isInside, "${villager.workplace} is in a house, at ${villager.body.position}.")
                }
            }
        }
    }

    @Test
    fun theGuardChasesThePlayerItSeesAndGoesBackToItsPatrolOnceItLostThem() = villageGameTest {
        val guard = actor<Guard>()
        val player = actor<Player>()
        val gates = listOf("northGate", "southGate").map { marker(it) }
        assertPatrols(guard, gates)
        player.moveTo(250f, -100f)
        assertPatrols(guard, gates)
        assertEquals(Guard.STATE_PATROLLING, guard.currentState, "The Wall is in between.")
        player.moveTo(450f, 300f)
        advanceUntil { guard.currentState == Guard.STATE_CHASING }
        advanceUntil { guard.distanceTo(player) <= SIZE + 1f }
        hold(Key.DirectionLeft, milliseconds = 500)
        assertEquals(Guard.STATE_CHASING, guard.currentState, "It keeps up.")
        assertTrue(guard.body.position.x.raw < player.body.position.x.raw + 100f)
        player.moveTo(-700f, 400f)
        advanceUntil { guard.currentState == Guard.STATE_PATROLLING }
        assertPatrols(guard, gates)
    }

    @Test
    fun theSheepEndsFartherFromThePlayerThanItStarted() = villageGameTest {
        val sheep = actor<Sheep>()
        val player = actor<Player>()
        advanceBy(1_000)
        assertEquals(Sheep.STATE_GRAZING, sheep.currentState)
        player.moveTo(sheep.body.position.x.raw + 100f, sheep.body.position.y.raw)
        val distance = sheep.distanceTo(player)
        advanceFrames(2)
        assertEquals(Sheep.STATE_FLEEING, sheep.currentState)
        advanceBy(900)
        assertTrue(sheep.distanceTo(player) >= SAFE_DISTANCE - 1f, "It fled from $distance to ${sheep.distanceTo(player)}.")
        advanceBy(200)
        assertEquals(Sheep.STATE_GRAZING, sheep.currentState)
    }

    @Test
    fun theSheepSleepsWhileTheCameraIsFarAwayAndIsPutBackFromWhatTheGameKeptOfIt() = villageGameTest {
        val sheep = actor<Sheep>()
        val home = sheep.body.position
        actor<Player>().moveTo(home.x.raw + 100f, home.y.raw)
        advanceUntil { sheep.currentState == Sheep.STATE_FLEEING }
        manager<ViewportManager>().setCameraPosition(SceneOffset(20_000f.sceneUnit, 0f.sceneUnit))
        advanceBy(500)
        val stopped = sheep.body.position
        advanceBy(2_000)
        assertEquals(Sheep.STATE_FLEEING to stopped, sheep.currentState to sheep.body.position)
        val kept = assertNotNull(GeneratedActorTypes.valuesOf(sheep))
        remove(sheep)
        manager<ViewportManager>().setCameraPosition(SceneOffset.Zero)
        val again = assertIs<Sheep>(GeneratedActorTypes.create("Sheep", kept)).also { add(it) }
        assertEquals(Sheep.STATE_FLEEING to stopped, again.currentState to again.body.position)
        advanceUntil { again.currentState == Sheep.STATE_GRAZING }
    }

    @Test
    fun theCatFollowsTheBakerAloneAndIsLostWithoutThem() = villageGameTest {
        val cat = actor<Cat>()
        val baker = actors<Villager>().single { it.castMember == "Baker" }
        val farmer = actors<Villager>().single { it.castMember != "Baker" }
        assertEquals("well" to "field", baker.workplace to farmer.workplace)
        advanceUntil { manager<Village>().hour == 18f }
        assertEquals(Cat.STATE_FOLLOWING, cat.currentState)
        assertTrue(cat.distanceTo(baker) <= SIZE + WORK_DISTANCE, "It is ${cat.distanceTo(baker)} from the baker.")
        remove(baker)
        advanceFrames(2)
        assertEquals(Cat.STATE_LOST, cat.currentState)
        val place = cat.body.position
        advanceFrames(30)
        assertEquals(place, cat.body.position)
    }

    @Test
    fun theBakerTalksWithThePlayerWhoGetsALoaf() = villageGameTest {
        val village = manager<Village>()
        val conversations = manager<GeneratedConversations>()
        val baker = actors<Villager>().single { it.castMember == "Baker" }
        fun goOn() = repeat(2) { hold(Key.Spacebar, milliseconds = 32) }
        advanceUntil { baker.distanceTo(marker("well")) <= WORK_DISTANCE }
        actor<Player>().body.position = baker.body.position + SceneOffset(60f.sceneUnit, 0f.sceneUnit)
        advanceFrames(2)
        assertEquals("Talk to the baker", village.prompt)
        hold(Key.E, milliseconds = 32)
        assertEquals("Bread", conversations.conversation)
        assertEquals("The baker" to "Fresh bread! You have 0 already.", conversations.line?.let { it.speaker?.name to it.text })
        conversations.line!!.let { line -> assertEquals(line.text, runBlocking { getString(Res.allStringResources.getValue(line.key!!), *line.values.toTypedArray()) }, "A translator is given what is said.") }
        advanceFrames(2)
        assertEquals("", village.prompt, "They are talking already.")
        goOn()
        hold(Key.Spacebar, milliseconds = 32)
        assertEquals("Would you like one?" to 1f, conversations.line?.text to conversations.saidPart)
        advanceFrames(2)
        assertEquals(listOf("Yes, please", "Not today"), conversations.choices.map { it.text })
        conversations.choose(0)
        advanceFrames(2)
        assertEquals("You" to 1f, conversations.line?.speaker?.name to village.loaves)
        goOn()
        assertEquals("The baker" to "I close at night.", conversations.line?.let { it.speaker?.name to it.text })
        advanceUntil { conversations.conversation.isEmpty() }
    }

    @Test
    fun theStoryAsksForBreadAndForBeingHomeByNight() = villageGameTest {
        val storyline = manager<Story>().storyline
        advanceFrames(2)
        assertTrue(storyline.isAt(Story.Beats.GetBread))
        assertEquals("Ask the baker for a loaf of bread.", storyline.journal.last().text)
        manager<Village>().loaves = 1f
        advanceFrames(3)
        assertTrue(storyline.isAt(Story.Beats.BeHomeByNight))
        assertEquals("It is 8 o'clock. Be home before the night.", storyline.journal.last().text)
        assertNoFrameAllocates()
        advanceUntil { manager<Village>().isNight }
        advanceFrames(2)
        assertTrue(storyline.isOver)
        assertEquals(2, storyline.journal.size)
    }

    @Test
    fun theGameGoesBackToWhereTheLastBeatWasOver() = villageGameTest {
        val village = manager<Village>()
        hold(Key.L, milliseconds = 32)
        village.loaves = 1f
        advanceFrames(3)
        village.loaves = 5f
        val changes = manager<GeneratedScenes>().sceneChanges
        hold(Key.L, milliseconds = 32)
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { manager<GeneratedScenes>().run { sceneChanges > changes && isSceneSettled } }
        advanceFrames(3)
        assertEquals(1f, village.loaves)
        assertTrue(manager<Story>().storyline.isAt(Story.Beats.BeHomeByNight))
        assertNoFrameAllocates()
    }

    @Test
    fun thePlayerGoesToTheBarnAndBackAsTheyAre() = villageGameTest {
        val player = actor<Player>()
        val guard = actor<Guard>()
        player.moveTo(-100f, 200f)
        listOf(Key.B to "barn", Key.V to "main").forEach { (key, scene) ->
            hold(key, milliseconds = 32)
            awaitVillageScene(scene)
            assertEquals(listOf(player), actors<Player>(), "In the $scene")
            assertEquals(SceneOffset((-100f).sceneUnit, 200f.sceneUnit), player.body.position)
        }
        assertTrue(actor<Guard>() !== guard)
        hold(Key.DirectionLeft, milliseconds = 500)
        assertTrue(player.body.position.x.raw < -200f, "The keys still move them.")
    }

    @Test
    fun theDoorOpensAndClosesOnTheKeyWithinReach() = villageGameTest {
        val village = manager<Village>()
        val door = actor<Door>()
        hold(Key.E, milliseconds = 32)
        assertEquals(Door.STATE_CLOSED, door.currentState, "It is too far.")
        assertEquals("", village.prompt)
        hold(Key.DirectionUp, milliseconds = 800)
        advanceFrames(2)
        assertEquals("Open the door", village.prompt)
        assertNoFrameAllocates()
        assertEquals("Open the door", village.prompt)
        val closedColor = door.color
        hold(Key.E, milliseconds = 32)
        assertEquals(Door.STATE_OPEN, door.currentState)
        assertEquals("Close the door", village.prompt)
        assertTrue(door.color != closedColor)
        hold(Key.E, milliseconds = 32)
        assertEquals(Door.STATE_CLOSED, door.currentState)
        assertEquals(closedColor, door.color)
        hold(Key.DirectionDown, milliseconds = 800)
        advanceFrames(2)
        assertEquals("", village.prompt)
    }

    @Test
    fun theWallStopsThePlayerAndTheGuardChasingThem() = villageGameTest {
        val player = actor<Player>()
        val guard = actor<Guard>()
        player.moveTo(300f, -100f)
        hold(Key.DirectionRight, milliseconds = 1_000)
        assertEquals(WALL_LEFT - SIZE / 2, player.body.position.x.raw, 0.1f)
        player.moveTo(450f, 100f)
        advanceUntil { guard.currentState == Guard.STATE_CHASING }
        advanceUntil { guard.distanceTo(player) <= SIZE + 1f }
        advanceFrames(30)
        assertTrue(guard.distanceTo(player) >= SIZE - 0.1f, "They don't walk into each other.")
        assertNoFrameAllocates()
        assertEquals(Guard.STATE_CHASING, guard.currentState)
    }

    @Test
    fun noFrameOfADayAllocates() = villageGameTest { assertNoFrameAllocates() }

    /**
     * Expects [guard] to reach each of [gates] in one round.
     */
    private fun GameTest.assertPatrols(guard: Guard, gates: List<SceneMarker>) = (gates + gates).forEach { gate -> advanceUntil { guard.distanceTo(gate) < 1f } }

    private fun GameTest.marker(name: String) = actors<SceneMarker>().single { it.actorName == name }

    private fun GameTest.awaitVillageScene(name: String) {
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { manager<GeneratedScenes>().run { shownScene == name && isSceneSettled } }
        advanceFrames(2)
    }

    private fun Player.moveTo(x: Float, y: Float) {
        body.position = SceneOffset(x.sceneUnit, y.sceneUnit)
    }

    private fun Positionable.distanceTo(other: Positionable) = (body.position - other.body.position).let { hypot(it.x.raw, it.y.raw) }

    private companion object {
        /**
         * Where each villager was placed, by its workplace.
         */
        val homes = mapOf("field" to SceneOffset((-650f).sceneUnit, (-300f).sceneUnit), "well" to SceneOffset((-650f).sceneUnit, (-100f).sceneUnit))
        const val SIZE = 40f
        const val HOUSE_WIDTH = 120f
        const val HOUSE_HEIGHT = 100f
        const val WALL_LEFT = 380f
        const val WORK_DISTANCE = 40f
        const val SAFE_DISTANCE = 250f
    }
}

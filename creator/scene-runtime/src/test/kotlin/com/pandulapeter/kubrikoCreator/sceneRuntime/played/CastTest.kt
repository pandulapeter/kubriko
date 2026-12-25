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

import com.example.playable.generated.GeneratedActorTypes
import com.example.playable.generated.GeneratedCast
import com.example.playable.generated.GeneratedScenes
import com.example.playable.generated.Gossip
import com.example.playable.generated.Sage
import com.example.playable.generated.TownCrier
import com.example.playable.generated.Villager
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.logger.Logger
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Plays the cast of `CastTypes`: finding a member by its name, and what becomes of one.
 */
class CastTest {

    @Test
    fun whatNamesAMemberReachesItAloneAmongItsTypesActors() = playableGameTest {
        goToScene(HAMLET)
        val crier = actor<TownCrier>()
        advanceFrames(2)
        assertEquals(listOf(100f, 0f, 1f, 1f, 0f, 1f), listOf(crier.distance, crier.direction, crier.sees, crier.isNear, crier.works, crier.rests))
        order(1)
        order(2)
        assertEquals(1f to 0f, villager("Farrier").visits to villager("Baker").visits)
        assertEquals(1f to 0f, villager("Farrier").cheers to villager("Baker").cheers)
        assertEquals(1f to 0f, villager("Farrier").isFarrier to villager("Baker").isFarrier)
        order(7)
        assertEquals(2f to 0f, villager("Farrier").visits to villager("Baker").visits, "Baker is the other Actor left out.")
        villager("Farrier").order = 1f
        advanceFrames(20)
        assertEquals(1f to 0f, crier.works to crier.rests)
        assertEquals(0.3f, crier.time, 0.05f)
        assertNoFrameAllocates()
    }

    @Test
    fun aMemberIsWalkedToAndMovedTowards() = playableGameTest {
        goToScene(HAMLET)
        val crier = actor<TownCrier>()
        order(5)
        advanceFrames(70)
        assertEquals(100f, crier.body.position.x.raw, 0.1f)
        villager("Farrier").body.position = SceneOffset(300f.sceneUnit, 0f.sceneUnit)
        order(6)
        advanceFrames(20)
        assertTrue(crier.body.position.x.raw > 120f)
        villager("Farrier").body.position = SceneOffset(0f.sceneUnit, 0f.sceneUnit)
        order(9)
        advanceFrames(60)
        assertTrue(crier.body.position.x.raw < 100f)
    }

    @Test
    fun aMembersOwnValuesWinOverTheScenes() = playableGameTest {
        goToScene(HAMLET)
        assertEquals(5f to 1f, villager("Farrier").hp to villager("Baker").hp)
        add(assertIs<Sage>(GeneratedActorTypes.create("Merlin")))
        advanceFrames(2)
        assertEquals(9f to 300f, actor<Sage>().wisdom to actor<Sage>().age)
        assertEquals(300f, manager<Gossip>().sageAge)
    }

    @Test
    fun nothingHappensToAMemberThatIsNotHere() = playableGameTest {
        val gossip = manager<Gossip>()
        val crier = place(TownCrier.metadata)
        val villager = place(Villager.metadata, x = 10f)
        advanceFrames(2)
        (1..9).filter { it != 3 && it != 8 }.forEach { order(it) }
        assertEquals(listOf(Float.MAX_VALUE, 0f, 0f, 0f, 0f, 0f, 0f), listOf(crier.distance, crier.direction, crier.time, crier.sees, crier.isNear, crier.works, crier.rests))
        assertEquals(listOf(0f, 0f, 0f), listOf(gossip.farrierIsHere, gossip.farrierIsGone, gossip.bakerIsHere))
        assertEquals(1f to 0f, villager.visits to villager.cheers, "Only as a Villager that isn't Baker.")
        assertEquals(0f to 0f, crier.body.position.x.raw to crier.body.position.y.raw)
        assertNoFrameAllocates()
    }

    @Test
    fun aMemberABlockRemovedIsGoneFromEverySceneUntilTheSceneItHappenedInIsRestarted() = playableGameTest {
        val gossip = manager<Gossip>()
        goToScene(HAMLET)
        advanceFrames()
        assertEquals(1f to 0f, gossip.farrierIsHere to gossip.farrierIsGone)
        val farrier = villager("Farrier")
        farrier.order = 9f
        advanceFrames(2)
        assertEquals(0f to 1f, gossip.farrierIsHere to gossip.farrierIsGone)
        assertEquals(1f, farrier.wasGone, "Its removed Event already finds it gone.")
        restartScene()
        assertEquals(1f to 0f, gossip.farrierIsHere to gossip.farrierIsGone)
        order(4)
        assertEquals(0f to 1f, gossip.farrierIsHere to gossip.farrierIsGone)
        goToScene(PORT)
        assertTrue(actors<Villager>().isEmpty(), "Farrier is the only one there.")
        restartScene()
        assertTrue(actors<Villager>().isEmpty(), "He was gone when this Scene started.")
        goToScene(HAMLET)
        assertEquals(listOf("Baker"), actors<Villager>().map { it.castMember })
    }

    @Test
    fun aMemberIsNotGoneByLeavingWithItsSceneOrByTheGamesOwnCode() = playableGameTest {
        val gossip = manager<Gossip>()
        goToScene(HAMLET)
        goToScene(PORT)
        advanceFrames()
        assertEquals(200f, villager("Farrier").body.position.x.raw)
        assertEquals(1f to 0f, gossip.farrierIsHere to gossip.farrierIsGone)
        remove(villager("Farrier"))
        advanceFrames()
        assertEquals(0f to 0f, gossip.farrierIsHere to gossip.farrierIsGone)
        goToScene(HAMLET)
        advanceFrames()
        assertEquals(1f, gossip.farrierIsHere)
    }

    @Test
    fun aBlockAddsAMemberOnlyWhileItIsNotHereAndBringsOneBackThatWasGone() = playableGameTest {
        val gossip = manager<Gossip>()
        goToScene(HAMLET)
        val first = villager("Farrier")
        order(3)
        order(8)
        assertSame(first, villager("Farrier"))
        order(4)
        assertEquals(1f, gossip.farrierIsGone)
        order(3)
        val second = villager("Farrier")
        assertNotSame(first, second)
        assertEquals(listOf(50f, 7f, 5f), listOf(second.body.position.x.raw, second.cheers, second.hp))
        assertEquals(1f to 0f, gossip.farrierIsHere to gossip.farrierIsGone)
        order(4)
        order(8)
        assertEquals(50f to 0f, villager("Farrier").body.position.x.raw to villager("Farrier").cheers)
        goToScene(PORT)
        assertEquals(200f, villager("Farrier").body.position.x.raw)
    }

    @Test
    fun aManagerTypeNeverMissesAMemberThatIsInEverySceneWhileTheyChange() = playableGameTest(firstScene = HAMLET) {
        val gossip = manager<Gossip>()
        gossip.watches = 1f
        awaitScene(HAMLET)
        advanceFrames(2)
        goToScene(PORT)
        advanceFrames(2)
        restartScene()
        assertEquals(0f, gossip.missed)
        goToScene(ARENA)
        advanceFrames(3)
        assertTrue(gossip.missed > 0f, "Nobody is there.")
    }

    @Test
    fun aMemberAManagerTypeAddsOnEveryFrameIsThereOnceInEveryScene() = playableGameTest(firstScene = HAMLET) {
        manager<Gossip>().keeps = 1f
        awaitScene(HAMLET)
        advanceFrames(2)
        assertEquals("Farrier", villager("Farrier").castMember)
        goToScene(PORT)
        advanceFrames(2)
        assertEquals(200f, villager("Farrier").body.position.x.raw, "The Scene's own.")
        restartScene()
        assertEquals(200f, villager("Farrier").body.position.x.raw)
        goToScene(ARENA)
        advanceFrames(3)
        assertEquals(50f, villager("Farrier").body.position.x.raw, "The one Gossip added.")
    }

    @Test
    fun aSecondActorForAMemberIsNotTheMemberAndIsReportedOnce() = playableGameTest {
        val gossip = manager<Gossip>()
        goToScene(HAMLET)
        val farrier = villager("Farrier")
        val impostors = List(2) { assertIs<Villager>(GeneratedActorTypes.create("Farrier")).also { add(it) } }
        advanceFrames(3)
        assertEquals(1, Logger.logs.value.count { "is Farrier while the first one" in it.message })
        order(1)
        assertEquals(listOf(1f, 0f, 0f), (listOf(farrier) + impostors).map { it.visits })
        assertEquals(listOf(1f, 0f, 0f), (listOf(farrier) + impostors).map { it.isFarrier })
        impostors.first().order = 9f
        advanceFrames(2)
        assertEquals(1f to 0f, gossip.farrierIsHere to gossip.farrierIsGone)
    }

    @Test
    fun aGameThatKeepsItsOwnActorsSaysWhoIsWhoAndWhoIsGone() = playableGameTest {
        val gossip = manager<Gossip>()
        val farrier = assertIs<Villager>(GeneratedActorTypes.create("Farrier", mapOf("hp" to 2)))
        add(farrier)
        advanceFrames()
        assertEquals("Farrier", GeneratedActorTypes.nameOf(farrier))
        assertEquals("Villager", GeneratedActorTypes.nameOf(place(Villager.metadata)))
        assertEquals(2f, farrier.hp, "What the game kept of it is what it has now.")
        assertEquals(1f, gossip.farrierIsHere)
        remove(farrier)
        val cast = GeneratedCast.of(kubriko)
        cast.setGone("Farrier", isGone = true)
        advanceFrames()
        assertEquals(0f to 1f, gossip.farrierIsHere to gossip.farrierIsGone)
        goToScene(PORT)
        restartScene()
        assertTrue(actors<Villager>().isEmpty())
        cast.setGone("Farrier", isGone = false)
        restartScene()
        assertEquals(200f, villager("Farrier").body.position.x.raw)
        assertNull(GeneratedActorTypes.create("Nobody"))
    }

    private fun GameTest.villager(name: String) = actors<Villager>().single { it.castMember == name }

    /**
     * Has the TownCrier do what its Blocks do for [number], and what that added or removed happen.
     */
    private fun GameTest.order(number: Int) {
        actor<TownCrier>().order = number.toFloat()
        advanceFrames(2)
    }

    private fun GameTest.restartScene() {
        val scenes = manager<GeneratedScenes>()
        val changes = scenes.sceneChanges
        scenes.restart()
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { scenes.sceneChanges > changes && scenes.isSceneSettled }
        advanceFrames(2)
    }

    private companion object {
        const val HAMLET = "Hamlet"
        const val PORT = "Port"

        /**
         * Has nobody of the cast.
         */
        const val ARENA = "Arena"
    }
}

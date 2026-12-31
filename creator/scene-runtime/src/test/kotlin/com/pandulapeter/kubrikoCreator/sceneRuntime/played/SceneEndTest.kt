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
import com.example.playable.generated.Acrobat
import com.example.playable.generated.Circus
import com.example.playable.generated.GeneratedProgress
import com.example.playable.generated.GeneratedScenes
import com.example.playable.generated.GeneratedStarts
import com.example.playable.generated.KubrikoWiring
import com.example.playable.generated.Lemming
import com.example.playable.generated.Wall
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.collision.CollisionManager
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.gameTesting.gameTest
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import java.util.concurrent.CountDownLatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.TimeSource

/**
 * Plays the end of the Scenes of `SceneEndTypes`: what their Actors still do once another was asked for, while a test keeps its file from
 * being read ([WallReading]), and what they do if it can't be.
 */
class SceneEndTest {

    @Test
    fun anyWayIntoAnEventCostsOneLifeHoweverLongTheSceneTakes() = heldGameTest { reading ->
        val circus = manager<Circus>()
        press(Key.Spacebar)
        val costs = (1..WAY_COUNT).map { way ->
            goToScene(CLIFF)
            awaitCollisions()
            val lives = circus.lives
            val lemming = actors<Lemming>().first()
            val frames = lemming.frames
            reading.isWaiting = true
            lemming.goal = TO_VALLEY
            lemming.way = way.toFloat()
            advanceFrames(FRAMES_HELD)
            assertEquals(frames + 1f, lemming.frames, "It isn't updated after the frame it asked on.")
            reading.isWaiting = false
            awaitScene(VALLEY)
            lives - circus.lives
        }
        assertEquals(List(WAY_COUNT) { 1f }, costs)
    }

    @Test
    fun twoActorsAskingOnOneFrameEachCostALife() = heldGameTest { reading ->
        val scenes = manager<GeneratedScenes>()
        goToScene(CLIFF)
        awaitCollisions()
        val sceneChanges = scenes.sceneChanges
        reading.isWaiting = true
        val (first, second) = actors<Lemming>()
        first.way = WAY_EVERY_FRAME
        second.way = WAY_WALL
        advanceFrames(FRAMES_HELD)
        reading.isWaiting = false
        awaitChange(sceneChanges)
        assertEquals(-2f, manager<Circus>().lives)
        assertEquals(sceneChanges + 1, scenes.sceneChanges)
    }

    @Test
    fun thoseThatLeapOnTheFirstFrameOfEachSceneRestartItOnceEachTime() = heldGameTest { reading ->
        val circus = manager<Circus>()
        val scenes = manager<GeneratedScenes>()
        scenes.goTo(PIT)
        repeat(10) { round ->
            reading.isWaiting = false
            while (scenes.sceneChanges == round) Thread.onSpinWait()
            reading.isWaiting = true
            advanceFrames(FRAMES_HELD)
            assertEquals(-2f * (round + 1), circus.lives)
            assertEquals(round + 1, scenes.sceneChanges)
        }
    }

    @Test
    fun aSceneRestartedTwiceOnOneFrameIsReadOnceHoweverQuickly() = playableGameTest {
        val scenes = manager<GeneratedScenes>()
        goToScene(CLIFF)
        val sceneChanges = scenes.sceneChanges
        scenes.restart()
        while (scenes.sceneChanges == sceneChanges) Thread.onSpinWait()
        scenes.restart()
        advanceFrames(FRAMES_HELD)
        awaitChange(sceneChanges)
        assertEquals(sceneChanges + 1, scenes.sceneChanges)
        scenes.restart()
        awaitChange(sceneChanges + 1)
    }

    /**
     * Kubriko tells the Actors that they left after it added those of the next Scene, which here start before.
     */
    @Test
    fun thoseWhoLeftDoNothingMoreEvenIfTheyArentToldYet() = heldGameTest { reading ->
        val circus = manager<Circus>()
        goToScene(HEATH)
        val walls = mutableListOf<Wall>()
        val leaving = mutableListOf<Lemming>()
        val isTelling = CountDownLatch(1)
        // Before the others, so that those are told only once it returns.
        add(object : Actor {
            override fun onRemoved() {
                val frames = circus.frames
                isTelling.countDown()
                while (circus.frames == frames) Thread.sleep(1)
                assertTrue(leaving.none { it.isRemoved } && walls.none { it.isRemoved })
                leaving.forEach { it.onCollisionDetected(walls) }
            }
        })
        walls += place(Wall.metadata)
        repeat(2) { leaving += place(Lemming.metadata) }
        reading.isWaiting = true
        leaving.forEach {
            it.goal = TO_VALLEY
            it.way = WAY_EVERY_FRAME
        }
        advanceFrames()
        leaving.forEach { it.way = WAY_WALL }
        // Has Kubriko do all of the Scene's change at once.
        val isEverythingQueued = CountDownLatch(1)
        kubriko.get<ActorManager>().add(object : Actor {
            override fun onAdded(kubriko: Kubriko) = isEverythingQueued.await()
        })
        reading.isWaiting = false
        val loadedScene = GeneratedScenes::class.java.getDeclaredField("loadedScene").apply { isAccessible = true }
        while (loadedScene.get(manager<GeneratedScenes>()) != VALLEY) Thread.sleep(1)
        isEverythingQueued.countDown()
        isTelling.await()
        advanceFrames()
        assertEquals(listOf(1f, 1f), actors<Lemming>().map { it.starts }, "The next Scene started.")
        assertEquals(listOf(true, true), leaving.map { it.isRemoved })
        assertEquals(-2f, circus.lives)
    }

    @Test
    fun oneThatStaysGoesOnButIsntHitAgainByWhatLeaves() = heldGameTest { reading ->
        val circus = manager<Circus>()
        val scenes = manager<GeneratedScenes>()
        goToScene(HEATH)
        val sceneChanges = scenes.sceneChanges
        val acrobat = place(Acrobat.metadata)
        awaitCollisions()
        reading.isWaiting = true
        acrobat.reckless = 1f
        val frames = acrobat.frames
        advanceFrames(FRAMES_HELD)
        assertEquals(-1f, circus.lives)
        assertEquals(frames + FRAMES_HELD, acrobat.frames)
        acrobat.reckless = 0f
        reading.isWaiting = false
        awaitChange(sceneChanges)
        awaitCollisions()
        acrobat.reckless = 1f
        advanceFrames()
        assertEquals(-2f, circus.lives, "The next Scene's hits it.")
    }

    @Test
    fun whatIsNoUpdateIsHeardByTheActorsThatLeave() = heldGameTest { reading ->
        goToScene(CLIFF)
        press(Key.Spacebar)
        val circus = manager<Circus>()
        val (lemming, other) = actors<Lemming>()
        reading.isWaiting = true
        manager<GeneratedScenes>().goTo(VALLEY)
        advanceFrames()
        val drums = lemming.drums
        val frames = circus.frames
        advanceFrames(FRAMES_HELD)
        assertEquals(frames + FRAMES_HELD, circus.frames)
        assertEquals(drums + FRAMES_HELD, lemming.drums)
        release(Key.Spacebar)
        assertEquals(1f, lemming.releases)
        other.isRemoved = true
        assertEquals(1f, other.farewells)
        reading.isWaiting = false
        awaitScene(VALLEY)
        assertEquals(0f, lemming.farewells)
    }

    @Test
    fun nothingAllocatesWhileTheNextSceneIsOnItsWay() = heldGameTest { reading ->
        goToScene(CLIFF)
        reading.isWaiting = true
        manager<GeneratedScenes>().goTo(VALLEY)
        assertNoFrameAllocates()
        reading.isWaiting = false
        awaitScene(VALLEY)
        assertNoFrameAllocates()
    }

    @Test
    fun aSceneArrivingWhileTheGameIsPausedPlaysOnceItGoesOn() = heldGameTest { reading ->
        val state = manager<StateManager>()
        goToScene(CLIFF)
        reading.isWaiting = true
        actors<Lemming>().first().run {
            goal = TO_VALLEY
            way = WAY_EVERY_FRAME
        }
        advanceFrames(2)
        state.updateIsRunning(false)
        advanceFrames(2)
        reading.isWaiting = false
        awaitScene(VALLEY)
        state.updateIsRunning(true)
        val frames = actors<Lemming>().map { it.frames }
        advanceFrames(3)
        assertEquals(frames.map { it + 3f }, actors<Lemming>().map { it.frames })
        assertEquals(-1f, manager<Circus>().lives)
    }

    @Test
    fun everybodyGoesOnTogetherWhereTheNextSceneCantBeRead() = playableGameTest {
        val scenes = manager<GeneratedScenes>()
        goToScene(CLIFF)
        val (lemming, other) = actors<Lemming>()
        lemming.way = WAY_ASTRAY
        advanceFrames()
        assertEquals(1f, lemming.losses, "What follows in the Event that asked for the Scene.")
        goOnTogether(lemming, other)
        assertEquals(CLIFF, scenes.currentScene)
        assertEquals(1f, lemming.losses)
        lemming.isRemoved = true
        assertEquals(1f, lemming.farewells)
    }

    @Test
    fun aSceneWhoseFileBreaksOffHoldsNobodyAfterwards() = heldGameTest { reading ->
        val scenes = manager<GeneratedScenes>()
        goToScene(CLIFF)
        val (lemming, other) = actors<Lemming>()
        reading.isBroken = true
        scenes.goTo(VALLEY)
        goOnTogether(lemming, other)
        reading.isBroken = false
        val sceneChanges = scenes.sceneChanges
        scenes.restart()
        awaitChange(sceneChanges)
        assertEquals(CLIFF, scenes.shownScene)
    }

    @Test
    fun aSceneKnownToBeMissingHoldsNobodyWhenItIsLookedForAgain() = playableGameTest {
        goToScene(CLIFF)
        val (asking, other) = actors<Lemming>()
        asking.goal = TO_BEYOND
        asking.way = WAY_EVERY_FRAME
        advanceFrames()
        goOnTogether(asking, other)
        val startedAt = TimeSource.Monotonic.markNow()
        var frames = other.frames
        // Long enough for the Scene to be looked for again.
        while (startedAt.elapsedNow().inWholeMilliseconds < 1_500) {
            advanceFrames()
            assertEquals(++frames, other.frames)
            Thread.sleep(1)
        }
    }

    @Test
    fun aSceneThatTakesTooLongHoldsNobodyAnyMore() = heldGameTest { reading ->
        val scenes = manager<GeneratedScenes>()
        goToScene(CLIFF)
        val (lemming, other) = actors<Lemming>()
        reading.isWaiting = true
        scenes.goTo(VALLEY)
        advanceFrames(FRAMES_HELD)
        val frames = lemming.frames
        // As though it had been asked for ten seconds earlier.
        GeneratedScenes::class.java.getDeclaredField("_heldSince").run {
            isAccessible = true
            setLong(scenes, getLong(scenes) - 10_000_000_000L)
        }
        advanceFrames(4)
        assertEquals(listOf(frames + 3f, frames + 3f), listOf(lemming.frames, other.frames))
        reading.isWaiting = false
        awaitScene(VALLEY)
    }

    @Test
    fun aSavedGameHoldsThoseWhoStayToo() = heldGameTest { reading ->
        val progress = manager<GeneratedProgress>()
        goToScene(CLIFF)
        progress.save()
        advanceFrames(2)
        goToScene(VALLEY)
        val acrobat = place(Acrobat.metadata)
        reading.isWaiting = true
        progress.load()
        advanceFrames(2)
        val frames = acrobat.frames
        advanceFrames(FRAMES_HELD)
        assertEquals(frames, acrobat.frames)
        reading.isBroken = true
        reading.isWaiting = false
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { acrobat.frames >= frames + 3f }
        goOnTogether(actors<Lemming>().first(), actors<Lemming>().last())
    }

    @Test
    fun aSceneThatKotlinEmptiesAsItArrivesHoldsNobody() = playableGameTest {
        val scenes = manager<GeneratedScenes>()
        goToScene(CLIFF)
        val last = actors<Lemming>()
        scenes.goTo(VALLEY)
        while (actors<Lemming>().none { it !in last }) Thread.onSpinWait()
        kubriko.get<ActorManager>().removeAll()
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { scenes.shownScene == VALLEY && scenes.isSceneSettled }
        val added = place(Lemming.metadata)
        advanceFrames(3)
        assertEquals(3f, added.frames)
    }

    @Test
    fun aGameWiredByHandWithoutWhatStartsActorsHoldsThemToo() {
        val managers = KubrikoWiring.createManagers().filter { it !is GeneratedStarts }
        managers.filterIsInstance<GeneratedProgress>().single().startWithoutStorage()
        val reading = WallReading()
        gameTest(EditableMetadata.newSerializationManagerInstance(*reading.metadata.toTypedArray()), *managers.toTypedArray()) {
            goToScene(CLIFF)
            reading.isWaiting = true
            actors<Lemming>().first().run {
                goal = TO_VALLEY
                way = WAY_EVERY_FRAME
            }
            advanceFrames(FRAMES_HELD)
            reading.isWaiting = false
            awaitScene(VALLEY)
            advanceFrames(3)
            assertEquals(-1f, manager<Circus>().lives)
            assertTrue(actors<Lemming>().all { it.starts == 1f && it.frames > 0f })
        }
    }

    /**
     * Plays until a Scene after the one [sceneChanges] counts is settled, which may be the same again.
     */
    private fun GameTest.awaitChange(sceneChanges: Int) {
        val scenes = manager<GeneratedScenes>()
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { scenes.sceneChanges > sceneChanges && scenes.isSceneSettled }
    }

    /**
     * Plays until [first] and [second] are updated again, which happens to both on the same frame, and holds three frames later still.
     */
    private fun GameTest.goOnTogether(first: Lemming, second: Lemming) {
        val difference = first.frames - second.frames
        val frames = first.frames
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) {
            assertEquals(difference, first.frames - second.frames)
            first.frames > frames
        }
        val framesNow = first.frames
        advanceFrames(3)
        assertEquals(framesNow + 3f, first.frames)
        assertEquals(difference, first.frames - second.frames)
    }

    private fun heldGameTest(block: GameTest.(WallReading) -> Unit) {
        val reading = WallReading()
        try {
            playableGameTest(metadata = reading.metadata) { block(reading) }
        } finally {
            reading.isWaiting = false
        }
    }

    private companion object {
        const val CLIFF = "Cliff"
        const val VALLEY = "Valley"
        const val PIT = "Pit"
        const val HEATH = "Heath"
        const val TO_VALLEY = 2f
        const val TO_BEYOND = 3f
        const val WAY_COUNT = 8
        const val WAY_EVERY_FRAME = 1f
        const val WAY_WALL = 4f
        const val WAY_ASTRAY = 9f
        const val FRAMES_HELD = 20
    }
}

/**
 * Plays until the collision plugin knows the Actors that touch a Wall, and the Walls, which it lists on threads of its own.
 */
internal fun GameTest.awaitCollisions() = advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) {
    val collisions = manager<CollisionManager>()
    val touching = collisions.collisionDetectors.value.filter { it is Lemming || it is Acrobat }
    touching.toSet() == allActors().filter { it is Lemming || it is Acrobat }.toSet() &&
        collisions.collidables.value.filterIsInstance<Wall>().toSet() == actors<Wall>().toSet()
}

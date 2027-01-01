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
import com.example.playable.generated.Booth
import com.example.playable.generated.Cairn
import com.example.playable.generated.CairnBase
import com.example.playable.generated.Circus
import com.example.playable.generated.Fledgling
import com.example.playable.generated.GeneratedProgress
import com.example.playable.generated.GeneratedScenes
import com.example.playable.generated.Hatchling
import com.example.playable.generated.Lantern
import com.example.playable.generated.Lemming
import com.example.playable.generated.Marble
import com.example.playable.generated.Menhir
import com.example.playable.generated.Otter
import com.example.playable.generated.Swallow
import com.example.playable.generated.Visitor
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.manager.StateManager
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Plays random games of Lemmings (`SceneEndTypes`), some of whom, and maybe the Acrobat that stays, go to Scenes on one frame, each in any
 * way, which then take any time to be read, and may break off, while a Marble that stays flies between walls that leave, against a naive model of what the codegen package's `CLAUDE.md` says of a
 * Scene that ends: each who asks costs one life, and nobody who leaves does anything more until the Scene is there or all go on together.
 */
class SceneEndModelTest {

    @Test
    fun randomGamesGoAsTheModelSays() {
        check(marblePlaces.isNotEmpty())
        repeat(SEED_COUNT) { seed ->
            val reading = WallReading()
            try {
                playableGameTest(metadata = reading.metadata) { Play(this, reading, Random(seed)).run { repeat(STEP_COUNT) { step() } } }
            } catch (failure: Throwable) {
                throw AssertionError("Seed $seed: ${failure.message}", failure)
            } finally {
                reading.isWaiting = false
            }
        }
    }

    private class Play(private val game: GameTest, private val reading: WallReading, private val random: Random) {
        private val circus = game.manager<Circus>()
        private val scenes = game.manager<GeneratedScenes>()
        private val progress = game.manager<GeneratedProgress>()
        private lateinit var acrobat: Acrobat
        private lateinit var marble: Marble
        private lateinit var lantern: Lantern
        private lateinit var cairns: List<CairnBase>
        private val missing = mutableSetOf<String>()
        private val leftWalking = mutableSetOf<Lemming>()
        private var savedScene: String? = null
        private var lives = 0f

        init {
            game.goToScene(SCENES.first())
            reading.loadCount = { scenes.loadCount }
            game.press(Key.Spacebar)
            placeStaying()
            game.awaitCollisions()
        }

        private fun placeStaying() {
            acrobat = unplaced(Acrobat.metadata)
            marble = unplaced(Marble.metadata, y = MARBLE_Y)
            lantern = unplaced(Lantern.metadata)
            cairns = listOf<CairnBase>(unplaced(Cairn.metadata), unplaced(Menhir.metadata))
            game.placeTogether(acrobat, marble, lantern, *cairns.toTypedArray())
        }

        fun step() {
            if (game.actors<Booth>().isEmpty() && isOneIn(3)) {
                game.placeTogether(unplaced(Booth.metadata), unplaced(Visitor.metadata))
                repeat(2) { advance() }
            }
            game.awaitCollisions()
            if (isOneIn(8)) {
                progress.save()
                repeat(2) { advance() }
                savedScene = scenes.shownScene
            }
            val saved = savedScene
            if (saved != null && isOneIn(8)) load(saved) else ask()
            assertEquals(lives, circus.lives, "The lives after it.")
        }

        private fun ask() {
            val shown = scenes.shownScene!!
            val lemmings = game.actors<Lemming>()
            val target = SCENES.random(random)
            val isMissing = target in missing
            val isFoundAgain = isMissing && random.nextBoolean()
            val areTargetsMixed = missing.isEmpty() && isOneIn(3)
            val targets = lemmings.filter { random.nextInt(3) > 0 }.associateWith { if (areTargetsMixed) SCENES.random(random) else target }
            val isAcrobatAsking = (areTargetsMixed || target == shown) && isOneIn(3)
            targets.forEach { (lemming, scene) ->
                lemming.goal = if (scene == shown) 0f else GOALS.getValue(scene)
                lemming.way = waysOf(lemming).random(random).toFloat()
            }
            if (isAcrobatAsking) acrobat.reckless = 1f
            if (isFoundAgain) scenes.moveFailuresBack()
            reading.isBroken = if (isMissing) !isFoundAgain else isOneIn(3)
            reading.isWaiting = true
            val framesBefore = framesOf(lemmings)
            val askingCount = targets.size + if (isAcrobatAsking) 1 else 0
            advance()
            lives -= askingCount
            assertEquals(lives, circus.lives, "The lives as it was asked for.")
            assertEquals(framesBefore.map { it + 1f }, framesOf(lemmings))
            if (askingCount > 0 && (!isMissing || isFoundAgain)) assertContains(targets.values + shown, scenes.currentScene!!)
            // Those who go on would ask again on each frame.
            val hold = Hold(lemmings, isOn = askingCount > 0 && !isMissing).also { if (!it.isOn) stopAsking(lemmings) }
            repeat(random.nextInt(MOST_FRAMES_HELD)) { hold.advance() }
            assertEquals(lives, circus.lives, "The lives while the next Scene was read.")
            stopAsking(lemmings)
            game.actors<Booth>().forEach { it.open = 1f }
            if (isOneIn(4)) pause()
            val next = scenes.currentScene!!
            val isArriving = askingCount > 0 && !reading.isBroken
            reading.isWaiting = false
            if (isArriving) {
                arrive(next, lemmings, isHeld = hold.isOn)
            } else {
                if (askingCount > 0 && !isMissing) missing += next
                goOnTogether(lemmings)
                assertEquals(shown, scenes.shownScene)
                assertEquals(lemmings, game.actors<Lemming>())
            }
        }

        /**
         * The frames until the next Scene is there, on which [lemmings] stand still while [isOn], and somebody may go to another yet, or
         * lose patience.
         */
        private inner class Hold(private val lemmings: List<Lemming>, var isOn: Boolean) {
            private val isAsked = isOn
            private val newcomers = mutableListOf<() -> Float>()
            private val booth = game.actors<Booth>().singleOrNull()
            private val visitor = game.actors<Visitor>().singleOrNull()
            private val reached = booth?.let { it.arrivals to it.departures }

            private fun frames() = framesOf(lemmings) + newcomers.map { it() }

            fun advance() {
                if (isOn) standStill()
                if (isAsked && isOneIn(8)) goElsewhere()
                val isOver = isOn && isOneIn(16)
                if (isOver) {
                    stopAsking(lemmings)
                    booth?.open = 1f
                    scenes.hasBeenHeldForTenSeconds()
                }
                val frames = frames()
                val newcomer = if (isOneIn(8)) comeIn() else null
                this@Play.advance()
                assertEquals(frames.map { if (isOn) it else it + 1f }, frames())
                if (newcomer != null) {
                    if (isOn) assertEquals(0f, newcomer(), "It only starts on its first frame.")
                    newcomers += newcomer
                }
                if (isOver) isOn = false
            }

            /**
             * What might get somebody going who stands still: a frame that takes no time, time spent in another app, a press, and an
             * offer that changes.
             */
            private fun standStill() {
                if (isOneIn(4)) {
                    val frames = frames()
                    game.advanceByNothing()
                    assertEquals(frames, frames(), "On a frame that takes no time.")
                }
                if (isOneIn(4)) scenes.moveLastHeldFrameBack(by = 60_000_000_000L)
                if (isOneIn(4)) {
                    game.release(Key.Spacebar)
                    game.press(Key.Spacebar)
                    assertEquals(0f to 0f, marble.presses to marble.releases, "It hears no press.")
                }
                if (booth != null && visitor != null) {
                    booth.open = random.nextInt(2).toFloat()
                    assertEquals(true, booth._offer(visitor))
                    assertEquals(reached, booth.arrivals to booth.departures)
                }
            }

            /**
             * One whose hand-written parent calls all it overrides as it is constructed, or hears the space bar held, or that sleeps, and what tells its frames.
             */
            private fun comeIn(): () -> Float = when (random.nextInt(4)) {
                0 -> unplaced(Hatchling.metadata).also { game.add(it) }.let { { it.frames } }
                1 -> unplaced(Fledgling.metadata).also { game.add(it) }.let { { it.frames } }
                2 -> unplaced(Otter.metadata).also { game.add(it) }.let { { it.strokes().toFloat() } }
                else -> unplaced(Swallow.metadata, x = FAR_AWAY).also { game.add(it) }.let { { it.frames } }
            }

            private fun goElsewhere() {
                val scene = SCENES.filter { it !in missing }.random(random)
                if (scene != scenes.currentScene) isOn = true
                scenes.goTo(scene)
                assertEquals(scene, scenes.currentScene)
            }
        }

        /**
         * Loads the game saved in [scene], in which nobody stays, and which is always there.
         */
        private fun load(scene: String) {
            val lemmings = game.actors<Lemming>()
            val isHeld = scene !in missing
            reading.isBroken = false
            reading.isWaiting = true
            progress.load()
            advance()
            repeat(random.nextInt(MOST_FRAMES_HELD)) {
                val frames = framesOf(lemmings) + lantern.frames
                game.advanceFrames()
                assertEquals(frames.map { if (isHeld) it else it + 1f }, framesOf(lemmings) + lantern.frames)
                assertMarbleInPlace()
            }
            reading.isWaiting = false
            arrive(scene, lemmings, isHeld) {
                assertEquals(listOf(0, 0, 0, 0), listOf(game.actors<Acrobat>().size, game.actors<Marble>().size, game.actors<Lantern>().size, game.actors<CairnBase>().size))
                placeStaying()
            }
        }

        private fun arrive(scene: String, last: List<Lemming>, isHeld: Boolean, onArrived: () -> Unit = {}) {
            missing.clear()
            val frames = last.map { it.frames }
            game.advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { game.actors<Lemming>().none { it in last } && scenes.isSceneSettled }
            assertEquals(scene, scenes.shownScene)
            if (isHeld) assertEquals(frames, last.map { it.frames }, "Those who left did nothing more.")
            onArrived()
            if (!isHeld && marble.frames > 0f) {
                // What it touched left at any moment of a frame, so it may have turned one later.
                assertTrue(abs(marble.body.position.x.raw) < MARBLE_ROOM && marble.body.position.y.raw < MARBLE_Y + MARBLE_ROOM, "It is within its walls.")
                game.remove(acrobat, marble, lantern, *cairns.toTypedArray())
                game.advanceFrames()
                placeStaying()
            }
            game.awaitCollisions()
            goOnTogether(game.actors<Lemming>())
        }

        private fun stopAsking(lemmings: List<Lemming>) {
            lemmings.forEach { it.way = 0f }
            acrobat.reckless = 0f
        }

        private fun isOneIn(count: Int) = random.nextInt(count) == 0

        /**
         * The ways [lemming] can go in on the next frame: those of a state it isn't in are gone, as is one it is in already.
         */
        private fun waysOf(lemming: Lemming) = if (lemming in leftWalking) listOf(1, 2, 3, 4, 8) else (1..8).toList()

        /**
         * The frames of [lemmings] and of those that stay but collide, or whose family does, who stand still with them.
         */
        private fun framesOf(lemmings: List<Lemming>) = lemmings.map { it.frames } + acrobat.frames + marble.frames + cairns.map { it.frames }

        private fun assertMarbleInPlace() = assertEquals(marblePlaces[marble.frames.toInt()], marble.body.position, "The Marble after ${marble.frames} frames.")

        /**
         * Plays a frame, on which the Manager type and the Actor that stays and touches nobody do as on any other.
         */
        private fun advance() {
            game.actors<Lemming>().forEach { if (it.way == 6f || it.way == 7f) leftWalking += it }
            val (circusFrames, lanternFrames) = circus.frames to lantern.frames
            game.advanceFrames()
            assertEquals(listOf(circusFrames + 1f, lanternFrames + 1f), listOf(circus.frames, lantern.frames))
            assertMarbleInPlace()
        }

        private fun pause() {
            val state = game.manager<StateManager>()
            state.updateIsRunning(false)
            val frames = game.actors<Lemming>().map { it.frames }
            game.advanceFrames(random.nextInt(5))
            assertEquals(frames, game.actors<Lemming>().map { it.frames })
            state.updateIsRunning(true)
        }

        /**
         * Plays until no Scene is read any more and [lemmings] are updated, all from the same frame on, and never miss one again.
         */
        private fun goOnTogether(lemmings: List<Lemming>) {
            val before = lemmings.map { it.frames }
            game.advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) {
                val passed = lemmings.mapIndexed { index, lemming -> lemming.frames - before[index] }.toSet()
                assertEquals(1, passed.size, "They go on together.")
                passed.single() > 0f && !scenes.isReading
            }
            val now = lemmings.map { it.frames }
            repeat(2) { advance() }
            assertEquals(now.map { it + 2f }, lemmings.map { it.frames })
        }
    }

    private companion object {
        const val SEED_COUNT = 60
        const val STEP_COUNT = 25
        const val MOST_FRAMES_HELD = 12
        const val FAR_AWAY = 50_000f
        const val MARBLE_ROOM = 300f

        /**
         * The Scenes with what a Lemming's `goal` calls them.
         */
        val GOALS = mapOf("Cliff" to 1f, "Valley" to 2f, "Ridge" to 4f)
        val SCENES = GOALS.keys.toList()
    }
}
